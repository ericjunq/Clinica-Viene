package br.com.clinicaviene.controller;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.equalTo;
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
import io.restassured.path.json.JsonPath;
import io.restassured.specification.RequestSpecification;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

/** Configurações do financeiro (D-126): permissões, vigência sem retroagir, exemplo e somente inclusão. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ConfiguracaoFinanceiraIT {

    private static final String API = "/api/v1/financeiro/configuracao";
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

    @Autowired
    private JdbcTemplate jdbc;

    @ParameterizedTest(name = "{0} cria taxa → {1}")
    @CsvSource({"MASTER, 201", "DEV, 201", "ADMIN, 403", "PROFISSIONAL, 403"})
    void soMasterEDevConfiguram(Perfil perfil, int status) {
        como(perfil)
                .contentType(ContentType.JSON)
                .body(taxa("DINHEIRO", 1, "0", LocalDate.now(BAHIA).plusDays(30)))
                .post(API + "/taxas")
                .then()
                .statusCode(status);
    }

    @ParameterizedTest(name = "{0} lê taxas {1}, repasses {2}, geral {3}")
    @CsvSource({"ADMIN, 200, 403, 200", "MASTER, 200, 200, 200", "DEV, 200, 200, 200", "PROFISSIONAL, 403, 403, 403"})
    void leitura(Perfil perfil, int taxas, int repasses, int geral) {
        RequestSpecification quem = como(perfil);
        quem.get(API + "/taxas").then().statusCode(taxas);
        como(perfil).get(API + "/repasses").then().statusCode(repasses);
        como(perfil).get(API + "/geral").then().statusCode(geral);
    }

    @Test
    void vigenciaNaoRetroageCorrecaoNoMesmoDiaEAgendamento() {
        LocalDate hoje = LocalDate.now(BAHIA);
        String primeira = criarTaxa("DEBITO", 1, "1.5", hoje);
        String correcao = criarTaxa("DEBITO", 1, "1.37", hoje);
        String futura = criarTaxa("DEBITO", 1, "1.9", hoje.plusDays(10));

        JsonPath taxas = como(Perfil.MASTER)
                .get(API + "/taxas")
                .then()
                .statusCode(200)
                .extract()
                .jsonPath();
        assertThat(situacao(taxas, primeira)).isEqualTo("SUBSTITUIDA");
        assertThat(situacao(taxas, correcao)).isEqualTo("VIGENTE");
        assertThat(situacao(taxas, futura)).isEqualTo("AGENDADA");

        como(Perfil.MASTER)
                .contentType(ContentType.JSON)
                .body(taxa("DEBITO", 1, "1", hoje.minusDays(1)))
                .post(API + "/taxas")
                .then()
                .statusCode(422)
                .body("detail", startsWith("A vigência começa hoje"));
        como(Perfil.MASTER)
                .contentType(ContentType.JSON)
                .body(taxa("CREDITO", 13, "15", hoje))
                .post(API + "/taxas")
                .then()
                .statusCode(422);
        como(Perfil.MASTER)
                .contentType(ContentType.JSON)
                .body(taxa("PIX", 2, "0", hoje))
                .post(API + "/taxas")
                .then()
                .statusCode(422);
        como(Perfil.MASTER)
                .contentType(ContentType.JSON)
                .body(taxa("CREDITO", 1, "100", hoje))
                .post(API + "/taxas")
                .then()
                .statusCode(400);

        // somente inclusão: o banco recusa alterar uma taxa gravada
        assertThatThrownBy(
                        () -> jdbc.update("update configuracao_taxa set percentual = 0 where id = ?::uuid", primeira))
                .isInstanceOf(Exception.class);
    }

    @Test
    void repassePorCategoriaPodeMudarDepoisComNovaVigencia() {
        String categoria = como(Perfil.MASTER)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "areaAtuacao",
                        "PSICOLOGIA",
                        "codigo",
                        "FIN_" + System.nanoTime(),
                        "nome",
                        "Sessão " + System.nanoTime()))
                .post("/api/v1/categorias-procedimento")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
        LocalDate hoje = LocalDate.now(BAHIA);
        String atual = como(Perfil.DEV)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "categoriaId", categoria, "percentualProfissional", "40", "vigenciaInicio", hoje.toString()))
                .post(API + "/repasses")
                .then()
                .statusCode(201)
                .body("percentualClinica", equalTo(60.0f))
                .body("areaAtuacao", equalTo("PSICOLOGIA"))
                .extract()
                .path("id");
        String depois = como(Perfil.MASTER)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "categoriaId",
                        categoria,
                        "percentualProfissional",
                        "45",
                        "vigenciaInicio",
                        hoje.plusMonths(1).toString()))
                .post(API + "/repasses")
                .then()
                .statusCode(201)
                .extract()
                .path("id");

        JsonPath repasses =
                como(Perfil.MASTER).get(API + "/repasses").then().extract().jsonPath();
        assertThat(situacao(repasses, atual)).isEqualTo("VIGENTE");
        assertThat(situacao(repasses, depois)).isEqualTo("AGENDADA");
        como(Perfil.MASTER)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "categoriaId", categoria, "percentualProfissional", "101", "vigenciaInicio", hoje.toString()))
                .post(API + "/repasses")
                .then()
                .statusCode(400);
    }

    @Test
    void exemploCarregaSoOQueFaltaEConfiguracaoGeral() {
        como(Perfil.MASTER)
                .post("/api/v1/categorias-procedimento/exemplos/odontologia")
                .then()
                .statusCode(200);
        int taxasCriadas = como(Perfil.MASTER)
                .post(API + "/exemplos")
                .then()
                .statusCode(200)
                .extract()
                .path("taxas");
        // de novo: nada a criar
        como(Perfil.DEV)
                .post(API + "/exemplos")
                .then()
                .statusCode(200)
                .body("taxas", equalTo(0))
                .body("repasses", equalTo(0))
                .body("configuracaoGeral", equalTo(false));
        como(Perfil.ADMIN).post(API + "/exemplos").then().statusCode(403);

        // as taxas de referência só entram se ainda não havia nenhuma (outro teste desta classe pode ter criado antes)
        assertThat(taxasCriadas).isIn(0, 16);
        if (taxasCriadas == 16) {
            JsonPath taxas =
                    como(Perfil.ADMIN).get(API + "/taxas").then().extract().jsonPath();
            assertThat(taxas.getList("findAll { it.forma == 'CREDITO' && it.parcelas == 12 }"))
                    .isNotEmpty();
        }
        JsonPath repasses =
                como(Perfil.MASTER).get(API + "/repasses").then().extract().jsonPath();
        assertThat(repasses.getList("findAll { it.categoriaNome == 'Ortodontia' }.percentualProfissional", Float.class))
                .isNotEmpty();
        como(Perfil.ADMIN).get(API + "/geral").then().statusCode(200).body("configurada", equalTo(true));
    }

    @Test
    void configuracaoGeralSoMasterEDev() {
        Map<String, Object> corpo = Map.of(
                "limiteDescontoPercentual",
                "15",
                "modoCalculo",
                "GARANTIR_LIQUIDO",
                "momentoRepasseCarne",
                "NA_CONTRATACAO",
                "jurosCarneMensal",
                "0");
        como(Perfil.ADMIN)
                .contentType(ContentType.JSON)
                .body(corpo)
                .put(API + "/geral")
                .then()
                .statusCode(403);
        como(Perfil.MASTER)
                .contentType(ContentType.JSON)
                .body(corpo)
                .put(API + "/geral")
                .then()
                .statusCode(200)
                .body("limiteDescontoPercentual", equalTo(15.0f))
                .body("momentoRepasseCarne", equalTo("NA_CONTRATACAO"))
                .body("configurada", equalTo(true));
        assertThat(jdbc.queryForObject(
                        "select count(*) from audit_log where acao = 'CONFIGURACAO_FINANCEIRA_ALTERADA'",
                        Integer.class))
                .isGreaterThanOrEqualTo(1);
    }

    // --- apoio ---

    private static String situacao(JsonPath lista, String id) {
        List<Map<String, Object>> linhas = lista.getList("");
        return linhas.stream()
                .filter(l -> id.equals(l.get("id")))
                .findFirst()
                .orElseThrow()
                .get("situacao")
                .toString();
    }

    private static Map<String, Object> taxa(String forma, int parcelas, String percentual, LocalDate vigencia) {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("forma", forma);
        corpo.put("parcelas", parcelas);
        corpo.put("percentual", percentual);
        corpo.put("vigenciaInicio", vigencia.toString());
        return corpo;
    }

    private String criarTaxa(String forma, int parcelas, String percentual, LocalDate vigencia) {
        return como(Perfil.MASTER)
                .contentType(ContentType.JSON)
                .body(taxa(forma, parcelas, percentual, vigencia))
                .post(API + "/taxas")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
    }

    private RequestSpecification como(Perfil perfil) {
        boolean profissional = perfil == Perfil.PROFISSIONAL;
        NovoUsuarioDto dados = new NovoUsuarioDto(
                "Pessoa " + perfil,
                CpfsFicticios.gerar(),
                "fin." + UUID.randomUUID() + "@exemplo.com",
                null,
                perfil,
                profissional ? AreaAtuacao.ODONTOLOGIA : null,
                profissional ? ConselhoProfissional.CRO : null,
                profissional ? String.valueOf(System.nanoTime() % 1_000_000_000L) : null,
                profissional ? "BA" : null,
                "Senha#Provisoria1");
        Instant agora = Instant.now();
        Usuario u = new Usuario(dados, cpfHasher.calcular(dados.cpf()), passwordEncoder.encode("x"), null, agora);
        u.definirSenha(passwordEncoder.encode("Senha#Provisoria1"), false, agora);
        usuarioRepository.saveAndFlush(u);
        return given().port(porta).auth().oauth2(sessaoService.iniciar(u).tokenAcesso());
    }
}
