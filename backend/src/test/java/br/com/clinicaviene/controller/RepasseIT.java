package br.com.clinicaviene.controller;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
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
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

/** Repasses, acerto, permissão de estorno da recepção e relatório (D-131); meus repasses, recibo e planilha (D-142). */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class RepasseIT {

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
        recepcao = usuario(Perfil.ADMIN);
        master = usuario(Perfil.MASTER);
        profissional = usuario(Perfil.PROFISSIONAL);
        taxa("PIX", "0");
        taxa("BOLETO", "0");
        geral("CONFORME_PAGAMENTO", false);
        categoria = como(master)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "areaAtuacao",
                        "ODONTOLOGIA",
                        "codigo",
                        "REP_" + System.nanoTime(),
                        "nome",
                        "Rep " + System.nanoTime()))
                .post("/api/v1/categorias-procedimento")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "categoriaId",
                        categoria,
                        "percentualProfissional",
                        "60",
                        "vigenciaInicio",
                        LocalDate.now(BAHIA).toString()))
                .post("/api/v1/financeiro/configuracao/repasses")
                .then()
                .statusCode(201);
        paciente = como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "nomeCompleto",
                        "Paciente Repasse " + UUID.randomUUID(),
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

    @AfterEach
    void restaurar() {
        geral("CONFORME_PAGAMENTO", false);
    }

    @Test
    void repasseSobreOValorCheioLiberadoConformeOPacientePagaEAcerto() {
        // procedimento de 1000 com 10% de desconto → orçamento de 900; profissional 60% sobre o valor cheio
        String orcamento = orcamentoFechado("10");
        String pix = pagar(orcamento, "PIX", 1, "400", null)
                .statusCode(201)
                .extract()
                .path("pagamentos[0].id");
        String carne = pagar(
                        orcamento,
                        "BOLETO",
                        2,
                        "500",
                        LocalDate.now(BAHIA).plusDays(5).toString())
                .statusCode(201)
                .extract()
                .path("pagamentos[1].id");

        String url = "/api/v1/financeiro/repasses/" + profissional.getId();
        como(master)
                .get(url)
                .then()
                .statusCode(200)
                .body("resumo.devido", equalTo(600.0f))
                .body("resumo.liberado", equalTo(266.67f))
                .body("resumo.aguardando", equalTo(333.33f))
                .body("repasses", hasSize(2))
                .body("repasses.momento", contains("IMEDIATO", "CONFORME_PAGAMENTO"))
                .body("repasses[0].percentualProfissional", equalTo(60.0f))
                .body("repasses[0].pacienteNome", notNullValue());
        como(recepcao).get(url).then().statusCode(403);
        como(recepcao).get("/api/v1/financeiro/repasses").then().statusCode(403);
        como(master)
                .get("/api/v1/financeiro/repasses")
                .then()
                .statusCode(200)
                .body("profissionalId", hasItem(profissional.getId().toString()));

        // metade do carnê recebida → libera metade da parte desse pagamento
        receber(carne, "250");
        como(master).get(url).then().body("resumo.liberado", equalTo(433.33f)).body("resumo.aPagar", equalTo(433.33f));

        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of("observacao", "PIX para o profissional"))
                .post(url + "/acertos")
                .then()
                .statusCode(200)
                .body("resumo.pago", equalTo(433.33f))
                .body("resumo.aPagar", equalTo(0.0f))
                .body("acertos[0].valor", equalTo(433.33f));
        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of())
                .post(url + "/acertos")
                .then()
                .statusCode(422);

        // estorno do PIX depois do acerto: a clínica fica com crédito (descontado no próximo acerto)
        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of("motivo", "Devolvido ao paciente"))
                .post("/api/v1/pagamentos/" + pix + "/cancelar")
                .then()
                .statusCode(200);
        receber(carne, "250");
        como(master)
                .get(url)
                .then()
                .body("resumo.devido", equalTo(333.33f))
                .body("resumo.aPagar", equalTo(-100.0f))
                .body("repasses[0].situacao", equalTo("CANCELADO"));
        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of())
                .post(url + "/acertos")
                .then()
                .statusCode(422);
    }

    @Test
    void naContratacaoLiberaOCarneInteiro() {
        geral("NA_CONTRATACAO", false);
        String orcamento = orcamentoFechado(null);
        pagar(orcamento, "BOLETO", 3, "1000", LocalDate.now(BAHIA).toString()).statusCode(201);
        como(master)
                .get("/api/v1/financeiro/repasses/" + profissional.getId())
                .then()
                .body("repasses[0].momento", equalTo("NA_CONTRATACAO"))
                .body("resumo.liberado", equalTo(600.0f));
    }

    @Test
    void recepcaoEstornaSoComAPermissaoLigada() {
        String orcamento = orcamentoFechado(null);
        String pix = pagar(orcamento, "PIX", 1, "1000", null)
                .statusCode(201)
                .extract()
                .path("pagamentos[0].id");
        String cancelar = "/api/v1/pagamentos/" + pix + "/cancelar";
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("motivo", "Erro"))
                .post(cancelar)
                .then()
                .statusCode(403);

        geral("CONFORME_PAGAMENTO", true);
        como(recepcao).get("/api/v1/financeiro/configuracao/geral").then().body("adminPodeEstornar", equalTo(true));
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("motivo", "Lançado em duplicidade"))
                .post(cancelar)
                .then()
                .statusCode(200)
                .body("pagamentos[0].situacao", equalTo("ESTORNADO"));
    }

    @Test
    void relatorioDoPeriodo() {
        String orcamento = orcamentoFechado(null);
        pagar(orcamento, "PIX", 1, "1000", null).statusCode(201);
        String hoje = LocalDate.now(BAHIA).toString();
        String url = "/api/v1/financeiro/relatorio?inicio=" + hoje + "&fim=" + hoje;
        como(master)
                .get(url)
                .then()
                .statusCode(200)
                .body("porForma.forma", hasItem("PIX"))
                .body("repasses.profissionalId", hasItem(profissional.getId().toString()))
                .body("recebido", notNullValue())
                .body("emAberto", notNullValue());
        como(recepcao).get(url).then().statusCode(403);
        como(master)
                .get("/api/v1/financeiro/relatorio?inicio=" + hoje + "&fim="
                        + LocalDate.now(BAHIA).minusDays(1))
                .then()
                .statusCode(422);
    }

    @Test
    void profissionalVeOsPropriosRepassesEBaixaOReciboDoAcerto() {
        String orcamento = orcamentoFechado(null);
        pagar(orcamento, "PIX", 1, "1000", null).statusCode(201);
        String acerto = como(master)
                .contentType(ContentType.JSON)
                .body(Map.of("observacao", "Transferência"))
                .post("/api/v1/financeiro/repasses/" + profissional.getId() + "/acertos")
                .then()
                .statusCode(200)
                .extract()
                .path("acertos[0].id");

        como(profissional)
                .get("/api/v1/financeiro/meus-repasses")
                .then()
                .statusCode(200)
                .body("resumo.profissionalId", equalTo(profissional.getId().toString()))
                .body("resumo.pago", equalTo(600.0f))
                .body("resumo.aPagar", equalTo(0.0f))
                .body("repasses", hasSize(1))
                .body("acertos[0].id", equalTo(acerto));
        // outro profissional não vê nada deste (a lista dele é a dele, vazia)
        Usuario outro = usuario(Perfil.PROFISSIONAL);
        como(outro)
                .get("/api/v1/financeiro/meus-repasses")
                .then()
                .statusCode(200)
                .body("repasses", hasSize(0))
                .body("acertos", hasSize(0));
        como(master).get("/api/v1/financeiro/meus-repasses").then().statusCode(403);
        como(profissional).get("/api/v1/financeiro/repasses").then().statusCode(403);

        String recibo = "/api/v1/financeiro/acertos/" + acerto + "/recibo";
        byte[] pdf = como(profissional)
                .get(recibo)
                .then()
                .statusCode(200)
                .contentType("application/pdf")
                .extract()
                .asByteArray();
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        como(master).get(recibo).then().statusCode(200).contentType("application/pdf");
        como(outro).get(recibo).then().statusCode(403);
        como(recepcao).get(recibo).then().statusCode(403);
        como(master)
                .get("/api/v1/financeiro/acertos/" + UUID.randomUUID() + "/recibo")
                .then()
                .statusCode(404);
    }

    @Test
    void planilhaDoRelatorio() {
        String orcamento = orcamentoFechado(null);
        pagar(orcamento, "PIX", 1, "1000", null).statusCode(201);
        String hoje = LocalDate.now(BAHIA).toString();
        String url = "/api/v1/financeiro/relatorio/planilha?inicio=" + hoje + "&fim=" + hoje;
        byte[] corpo = como(master)
                .get(url)
                .then()
                .statusCode(200)
                .contentType(startsWith("text/csv"))
                .header("Content-Disposition", containsString(".csv"))
                .extract()
                .asByteArray();
        String csv = new String(corpo, StandardCharsets.UTF_8);
        assertThat(csv).startsWith("\uFEFFRelatório financeiro;");
        assertThat(csv).contains("Lançamentos do período").contains(";Recebimento;PIX;1000,00");
        assertThat(csv).contains("Repasses por profissional").contains(profissional.getNomeCompleto());
        // sem nome de paciente na planilha
        assertThat(csv).doesNotContain("Paciente Repasse");
        como(recepcao).get(url).then().statusCode(403);
        como(profissional).get(url).then().statusCode(403);
    }

    // --- apoio ---

    private String orcamentoFechado(String descontoPercentual) {
        String id = como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("pacienteId", paciente))
                .post("/api/v1/orcamentos")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
        Map<String, Object> item = new HashMap<>();
        item.put("categoriaId", categoria);
        item.put("profissionalId", profissional.getId().toString());
        item.put("valorProcedimento", "1000");
        if (descontoPercentual != null) {
            item.put("descontoTipo", "PERCENTUAL");
            item.put("desconto", descontoPercentual);
            item.put("descontoMotivo", "Paciente antigo");
        }
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(item)
                .post("/api/v1/orcamentos/" + id + "/itens")
                .then()
                .statusCode(201);
        como(recepcao).post("/api/v1/orcamentos/" + id + "/fechar").then().statusCode(200);
        return id;
    }

    private ValidatableResponse pagar(String orcamento, String forma, int parcelas, String valor, String vencimento) {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("forma", forma);
        corpo.put("numeroParcelas", parcelas);
        corpo.put("valor", valor);
        if (vencimento != null) {
            corpo.put("primeiroVencimento", vencimento);
        }
        return como(recepcao)
                .contentType(ContentType.JSON)
                .body(corpo)
                .post("/api/v1/orcamentos/" + orcamento + "/pagamentos")
                .then();
    }

    private void receber(String pagamento, String valor) {
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("valor", valor))
                .post("/api/v1/pagamentos/" + pagamento + "/recebimentos")
                .then()
                .statusCode(200);
    }

    private void taxa(String forma, String percentual) {
        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "forma",
                        forma,
                        "parcelas",
                        1,
                        "percentual",
                        percentual,
                        "valorFixo",
                        "0",
                        "vigenciaInicio",
                        LocalDate.now(BAHIA).toString()))
                .post("/api/v1/financeiro/configuracao/taxas")
                .then()
                .statusCode(201);
    }

    private void geral(String momentoCarne, boolean adminPodeEstornar) {
        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "limiteDescontoPercentual",
                        "10",
                        "modoCalculo",
                        "GARANTIR_LIQUIDO",
                        "momentoRepasseCarne",
                        momentoCarne,
                        "jurosCarneMensal",
                        "0",
                        "adminPodeEstornar",
                        adminPodeEstornar))
                .put("/api/v1/financeiro/configuracao/geral")
                .then()
                .statusCode(200);
    }

    private Usuario usuario(Perfil perfil) {
        boolean prof = perfil == Perfil.PROFISSIONAL;
        NovoUsuarioDto dados = new NovoUsuarioDto(
                "Pessoa " + perfil + " " + UUID.randomUUID(),
                CpfsFicticios.gerar(),
                "rep." + UUID.randomUUID() + "@exemplo.com",
                null,
                perfil,
                prof ? AreaAtuacao.ODONTOLOGIA : null,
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
