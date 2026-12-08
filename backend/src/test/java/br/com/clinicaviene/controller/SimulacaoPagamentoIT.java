package br.com.clinicaviene.controller;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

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

/** Simulação de pagamento (D-129): exemplos do CONTEXTO §8.3, modos de cálculo, carnê e simulação do orçamento. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class SimulacaoPagamentoIT {

    private static final ZoneId BAHIA = ZoneId.of("America/Bahia");
    private static final String CREDITO_3X = "opcoes.find { it.forma == 'CREDITO' && it.numeroParcelas == 3 }";
    private static final String CARNE_3X = "opcoes.find { it.carne && it.numeroParcelas == 3 }";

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

    @BeforeEach
    void preparar() {
        recepcao = usuario(Perfil.ADMIN);
        master = usuario(Perfil.MASTER);
        // taxas de hoje (as gravadas por último valem: o banco é compartilhado com outros testes)
        taxa("PIX", 1, "0", "0");
        taxa("CREDITO", 3, "6.12", "0");
        taxa("CREDITO", 12, "12.40", "0");
        taxa("BOLETO", 1, "5", "0");
        geral("GARANTIR_LIQUIDO", "0");
    }

    @ParameterizedTest(name = "{0} simula → {1}")
    @CsvSource({"ADMIN, 200", "MASTER, 200", "PROFISSIONAL, 403", "DEV, 403"})
    void quemSimula(Perfil perfil, int status) {
        como(usuario(perfil))
                .get("/api/v1/financeiro/simulacao?valor=100")
                .then()
                .statusCode(status);
    }

    @Test
    void exemplosDoContextoNoModoGarantirLiquido() {
        simular("1000")
                .body("base", equalTo(1000.0f))
                .body("modoCalculo", equalTo("GARANTIR_LIQUIDO"))
                .body("orcamentoId", nullValue())
                .body("opcoes[0].forma", equalTo("PIX"))
                .body("opcoes.find { it.forma == 'PIX' }.valorCobrado", equalTo(1000.0f))
                .body(CREDITO_3X + ".valorCobrado", equalTo(1065.19f))
                .body(CREDITO_3X + ".valorTaxa", equalTo(65.19f))
                .body(CREDITO_3X + ".valoresParcelas", contains(355.07f, 355.06f, 355.06f))
                .body(
                        "opcoes.find { it.forma == 'CREDITO' && it.numeroParcelas == 12 }.valorCobrado",
                        equalTo(1141.55f))
                .body(CARNE_3X + ".forma", equalTo("BOLETO"))
                .body(CARNE_3X + ".valorCobrado", equalTo(1052.63f))
                .body(CARNE_3X + ".valoresParcelas", contains(350.88f, 350.88f, 350.87f))
                .body("opcoes.findAll { it.carne }.size()", equalTo(11));
        simular("900").body(CREDITO_3X + ".valoresParcelas", contains(319.56f, 319.56f, 319.55f));
    }

    @Test
    void acrescimoSimplesECarneComJuros() {
        geral("ACRESCIMO_SIMPLES", "0");
        simular("1000").body(CREDITO_3X + ".valorCobrado", equalTo(1061.2f));
        geral("GARANTIR_LIQUIDO", "2");
        simular("1000")
                .body("jurosCarneMensal", equalTo(2.0f))
                .body(CARNE_3X + ".valoresParcelas", contains(365.0f, 365.0f, 365.0f))
                .body(CARNE_3X + ".valorJuros", equalTo(42.37f));
        geral("GARANTIR_LIQUIDO", "0");
    }

    @Test
    void valorInvalido() {
        como(recepcao).get("/api/v1/financeiro/simulacao?valor=0").then().statusCode(422);
        como(recepcao).get("/api/v1/financeiro/simulacao?valor=10.001").then().statusCode(422);
        como(recepcao).get("/api/v1/financeiro/simulacao?valor=abc").then().statusCode(400);
    }

    @Test
    void simulaOTotalDoOrcamento() {
        Usuario profissional = usuario(Perfil.PROFISSIONAL);
        String categoria = como(master)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "areaAtuacao",
                        "ODONTOLOGIA",
                        "codigo",
                        "SIM_" + System.nanoTime(),
                        "nome",
                        "Sim " + System.nanoTime()))
                .post("/api/v1/categorias-procedimento")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
        String paciente = como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "nomeCompleto",
                        "Paciente Simulação " + UUID.randomUUID(),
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
        String orcamento = como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("pacienteId", paciente))
                .post("/api/v1/orcamentos")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
        como(recepcao)
                .get("/api/v1/orcamentos/" + orcamento + "/simulacao")
                .then()
                .statusCode(422);

        // implante de R$ 1.000 com 10% de desconto (dentro do limite) → base R$ 900
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "categoriaId",
                        categoria,
                        "profissionalId",
                        profissional.getId().toString(),
                        "valorProcedimento",
                        "1000",
                        "descontoTipo",
                        "PERCENTUAL",
                        "desconto",
                        "10",
                        "descontoMotivo",
                        "Paciente antigo"))
                .post("/api/v1/orcamentos/" + orcamento + "/itens")
                .then()
                .statusCode(201);
        como(recepcao)
                .get("/api/v1/orcamentos/" + orcamento + "/simulacao")
                .then()
                .statusCode(200)
                .body("orcamentoId", equalTo(orcamento))
                .body("base", equalTo(900.0f))
                .body("aguardandoAprovacao", equalTo(false))
                .body(CREDITO_3X + ".valorCobrado", equalTo(958.67f))
                .body(CREDITO_3X + ".valorTaxa", equalTo(58.67f));
        como(usuario(Perfil.PROFISSIONAL))
                .get("/api/v1/orcamentos/" + orcamento + "/simulacao")
                .then()
                .statusCode(403);

        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("motivo", "Desistiu"))
                .post("/api/v1/orcamentos/" + orcamento + "/cancelar")
                .then()
                .statusCode(200);
        como(recepcao)
                .get("/api/v1/orcamentos/" + orcamento + "/simulacao")
                .then()
                .statusCode(422);
    }

    // --- apoio ---

    private ValidatableResponse simular(String valor) {
        return como(recepcao)
                .get("/api/v1/financeiro/simulacao?valor=" + valor)
                .then()
                .statusCode(200);
    }

    private void taxa(String forma, int parcelas, String percentual, String fixo) {
        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "forma",
                        forma,
                        "parcelas",
                        parcelas,
                        "percentual",
                        percentual,
                        "valorFixo",
                        fixo,
                        "vigenciaInicio",
                        LocalDate.now(BAHIA).toString()))
                .post("/api/v1/financeiro/configuracao/taxas")
                .then()
                .statusCode(201);
    }

    private void geral(String modo, String juros) {
        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "limiteDescontoPercentual",
                        "10",
                        "modoCalculo",
                        modo,
                        "momentoRepasseCarne",
                        "CONFORME_PAGAMENTO",
                        "jurosCarneMensal",
                        juros))
                .put("/api/v1/financeiro/configuracao/geral")
                .then()
                .statusCode(200);
    }

    private Usuario usuario(Perfil perfil) {
        boolean prof = perfil == Perfil.PROFISSIONAL;
        NovoUsuarioDto dados = new NovoUsuarioDto(
                "Pessoa " + perfil + " " + UUID.randomUUID(),
                CpfsFicticios.gerar(),
                "sim." + UUID.randomUUID() + "@exemplo.com",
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
