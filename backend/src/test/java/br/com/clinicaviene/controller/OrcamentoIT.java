package br.com.clinicaviene.controller;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;

import br.com.clinicaviene.CpfsFicticios;
import br.com.clinicaviene.TestcontainersConfiguration;
import br.com.clinicaviene.dto.NovoUsuarioDto;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.enums.ConselhoProfissional;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.repository.UsuarioRepository;
import br.com.clinicaviene.service.SessaoService;
import br.com.clinicaviene.util.CpfHasher;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

/** Orçamento e desconto (D-128): itens, limite de desconto, aprovação do MASTER, fechar e cancelar. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class OrcamentoIT {

    private static final ZoneId BAHIA = ZoneId.of("America/Bahia");

    @Value("${local.server.port}")
    private int porta;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private SessaoService sessaoService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private CpfHasher cpfHasher;

    private Usuario recepcao;
    private Usuario master;
    private Usuario profissional;
    private String categoria;
    private String paciente;

    @BeforeEach
    void preparar() {
        recepcao = usuario(Perfil.ADMIN, null);
        master = usuario(Perfil.MASTER, null);
        profissional = usuario(Perfil.PROFISSIONAL, AreaAtuacao.ODONTOLOGIA);
        // limite de 10% (o banco é compartilhado: outro teste pode ter mudado)
        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "limiteDescontoPercentual",
                        "10",
                        "modoCalculo",
                        "GARANTIR_LIQUIDO",
                        "momentoRepasseCarne",
                        "CONFORME_PAGAMENTO",
                        "jurosCarneMensal",
                        "0"))
                .put("/api/v1/financeiro/configuracao/geral")
                .then()
                .statusCode(200);
        categoria = categoria(AreaAtuacao.ODONTOLOGIA, "60");
        paciente = como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "nomeCompleto",
                        "Paciente Orçamento " + UUID.randomUUID(),
                        "cpf",
                        CpfsFicticios.gerar(),
                        "dataNascimento",
                        "1990-05-20",
                        "telefone",
                        "77999990000"))
                .post("/api/v1/pacientes")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
    }

    @ParameterizedTest(name = "{0} cria orçamento → {1}")
    @CsvSource({"ADMIN, 201", "MASTER, 201", "PROFISSIONAL, 403", "DEV, 403"})
    void quemCuidaDoOrcamento(Perfil perfil, int status) {
        como(usuario(perfil, perfil == Perfil.PROFISSIONAL ? AreaAtuacao.ODONTOLOGIA : null))
                .contentType(ContentType.JSON)
                .body(Map.of("pacienteId", paciente))
                .post("/api/v1/orcamentos")
                .then()
                .statusCode(status);
    }

    @Test
    void itensDentroDoLimiteETotaisEDepoisDeFechadoNaoMuda() {
        String id = novoOrcamento();
        item(recepcao, id, "1000", null, null, null)
                .statusCode(201)
                .body("itens[0].descontoSituacao", equalTo("SEM_DESCONTO"));
        item(recepcao, id, "500", "PERCENTUAL", "10", "Paciente antigo")
                .statusCode(201)
                .body("itens[1].descontoSituacao", equalTo("DENTRO_DO_LIMITE"))
                .body("itens[1].valorDesconto", equalTo(50.0f))
                .body("itens[1].valorFinal", equalTo(450.0f))
                .body("totalFinal", equalTo(1450.0f))
                // a recepção não vê a divisão do repasse (configuração do MASTER)
                .body("itens[1].parteProfissional", nullValue());
        item(recepcao, id, "500", "PERCENTUAL", "5", null)
                .statusCode(422)
                .body("detail", equalTo("Informe o motivo do desconto."));
        String outraArea = categoria(AreaAtuacao.PSICOLOGIA, null);
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(corpo(outraArea, "100", null, null, null))
                .post("/api/v1/orcamentos/" + id + "/itens")
                .then()
                .statusCode(422)
                .body("detail", startsWith("A categoria"));

        como(recepcao)
                .post("/api/v1/orcamentos/" + id + "/fechar")
                .then()
                .statusCode(200)
                .body("situacao", equalTo("FECHADO"));
        item(recepcao, id, "100", null, null, null).statusCode(422);
        como(recepcao)
                .get("/api/v1/pacientes/" + paciente + "/orcamentos")
                .then()
                .statusCode(200)
                .body("id", hasItem(id));
    }

    @Test
    void acimaDoLimiteEsperaOMasterQueRecusaEDepoisAprova() {
        String id = novoOrcamento();
        String itemId = item(recepcao, id, "1000", "VALOR", "150", "Fidelidade")
                .statusCode(201)
                .body("itens[0].descontoSituacao", equalTo("AGUARDANDO_APROVACAO"))
                .body("aguardandoAprovacao", equalTo(true))
                .extract()
                .path("itens[0].id");
        como(recepcao).post("/api/v1/orcamentos/" + id + "/fechar").then().statusCode(422);
        como(master)
                .get("/api/v1/orcamentos/descontos-aguardando")
                .then()
                .statusCode(200)
                .body("id", hasItem(id));
        como(recepcao).get("/api/v1/orcamentos/descontos-aguardando").then().statusCode(403);
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of())
                .post(itemUrl(id, itemId) + "/desconto/aprovar")
                .then()
                .statusCode(403);

        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of("resposta", "Máximo 12%"))
                .post(itemUrl(id, itemId) + "/desconto/recusar")
                .then()
                .statusCode(200)
                .body("itens[0].descontoSituacao", equalTo("RECUSADO"))
                .body("itens[0].descontoResposta", equalTo("Máximo 12%"));
        como(recepcao).post("/api/v1/orcamentos/" + id + "/fechar").then().statusCode(422);

        // a recepção ajusta para 12%: volta a esperar; o MASTER aprova; aí fecha
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(corpo(categoria, "1000", "PERCENTUAL", "12", "Fidelidade"))
                .put(itemUrl(id, itemId))
                .then()
                .statusCode(200)
                .body("itens[0].descontoSituacao", equalTo("AGUARDANDO_APROVACAO"));
        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of())
                .post(itemUrl(id, itemId) + "/desconto/aprovar")
                .then()
                .statusCode(200)
                .body("itens[0].descontoSituacao", equalTo("APROVADO"))
                .body("itens[0].parteProfissional", equalTo(600.0f))
                .body("itens[0].parteClinica", equalTo(280.0f));
        como(recepcao).post("/api/v1/orcamentos/" + id + "/fechar").then().statusCode(200);
    }

    @Test
    void descontoDadoPeloMasterJaNasceAprovadoEPrejuizoDaClinicaPedeAprovacao() {
        String id = novoOrcamento();
        item(master, id, "1000", "PERCENTUAL", "30", "Cortesia da dona")
                .statusCode(201)
                .body("itens[0].descontoSituacao", equalTo("APROVADO"));
        String carissima = categoria(AreaAtuacao.ODONTOLOGIA, "95");
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(corpo(carissima, "1000", "PERCENTUAL", "8", "Promoção"))
                .post("/api/v1/orcamentos/" + id + "/itens")
                .then()
                .statusCode(201)
                .body("itens[1].descontoSituacao", equalTo("AGUARDANDO_APROVACAO"));
    }

    @Test
    void removerItemECancelarComMotivo() {
        String id = novoOrcamento();
        String itemId = item(recepcao, id, "300", null, null, null)
                .statusCode(201)
                .extract()
                .path("itens[0].id");
        como(recepcao).delete(itemUrl(id, itemId)).then().statusCode(200).body("itens", hasSize(0));
        como(recepcao).post("/api/v1/orcamentos/" + id + "/fechar").then().statusCode(422);
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("motivo", "Paciente desistiu"))
                .post("/api/v1/orcamentos/" + id + "/cancelar")
                .then()
                .statusCode(200)
                .body("situacao", equalTo("CANCELADO"));
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("motivo", "De novo"))
                .post("/api/v1/orcamentos/" + id + "/cancelar")
                .then()
                .statusCode(422);
    }

    // --- apoio ---

    private String novoOrcamento() {
        return como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("pacienteId", paciente))
                .post("/api/v1/orcamentos")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
    }

    private static String itemUrl(String orcamento, String item) {
        return "/api/v1/orcamentos/" + orcamento + "/itens/" + item;
    }

    private ValidatableResponse item(
            Usuario quem, String orcamento, String valor, String tipo, String desconto, String motivo) {
        return como(quem)
                .contentType(ContentType.JSON)
                .body(corpo(categoria, valor, tipo, desconto, motivo))
                .post("/api/v1/orcamentos/" + orcamento + "/itens")
                .then();
    }

    private Map<String, Object> corpo(String cat, String valor, String tipo, String desconto, String motivo) {
        Map<String, Object> c = new HashMap<>();
        c.put("categoriaId", cat);
        c.put("profissionalId", profissional.getId().toString());
        c.put("valorProcedimento", valor);
        if (tipo != null) {
            c.put("descontoTipo", tipo);
            c.put("desconto", desconto);
        }
        if (motivo != null) {
            c.put("descontoMotivo", motivo);
        }
        return c;
    }

    /** Categoria nova (código único) e, se informado, o % de repasse vigente hoje. */
    private String categoria(AreaAtuacao area, String percentualProfissional) {
        String sufixo = String.valueOf(System.nanoTime());
        String id = como(master)
                .contentType(ContentType.JSON)
                .body(Map.of("areaAtuacao", area.name(), "codigo", "ORC_" + sufixo, "nome", "Orç " + sufixo))
                .post("/api/v1/categorias-procedimento")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
        if (percentualProfissional != null) {
            como(master)
                    .contentType(ContentType.JSON)
                    .body(Map.of(
                            "categoriaId",
                            id,
                            "percentualProfissional",
                            percentualProfissional,
                            "vigenciaInicio",
                            LocalDate.now(BAHIA).toString()))
                    .post("/api/v1/financeiro/configuracao/repasses")
                    .then()
                    .statusCode(201);
        }
        return id;
    }

    private Usuario usuario(Perfil perfil, AreaAtuacao area) {
        boolean prof = perfil == Perfil.PROFISSIONAL;
        NovoUsuarioDto dados = new NovoUsuarioDto(
                "Pessoa " + perfil + " " + UUID.randomUUID(),
                CpfsFicticios.gerar(),
                "orc." + UUID.randomUUID() + "@exemplo.com",
                null,
                perfil,
                prof ? area : null,
                prof ? ConselhoProfissional.CRO : null,
                prof ? String.valueOf(System.nanoTime() % 1_000_000_000L) : null,
                prof ? "BA" : null,
                "Senha#Provisoria1");
        Instant agora = Instant.now();
        Usuario u = new Usuario(dados, cpfHasher.calcular(dados.cpf()), passwordEncoder.encode("x"), null, agora);
        u.definirSenha(passwordEncoder.encode("Senha#Provisoria1"), false, agora);
        return usuarioRepository.saveAndFlush(u);
    }

    private RequestSpecification como(Usuario usuario) {
        return given().port(porta).auth().oauth2(sessaoService.iniciar(usuario).tokenAcesso());
    }
}
