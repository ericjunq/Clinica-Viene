package br.com.clinicaviene.controller;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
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
import io.restassured.specification.RequestSpecification;
import java.time.Instant;
import java.util.HashMap;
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

/** Configuração do prontuário por área (D-120): permissões, versões, regras e exemplos. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ConfiguracaoProntuarioIT {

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

    @ParameterizedTest(name = "{0} lista as configurações → {1}")
    @CsvSource({"MASTER, 200", "ADMIN, 403", "PROFISSIONAL, 403", "DEV, 403"})
    void listar(Perfil perfil, int status) {
        como(novoUsuario(perfil, AreaAtuacao.ODONTOLOGIA)).get(BASE).then().statusCode(status);
    }

    @ParameterizedTest(name = "{0} salva configuração → {1}")
    @CsvSource({"MASTER, 200", "ADMIN, 403", "PROFISSIONAL, 403", "DEV, 403"})
    void salvar(Perfil perfil, int status) {
        como(novoUsuario(perfil, AreaAtuacao.ODONTOLOGIA))
                .contentType(ContentType.JSON)
                .body(campos(Map.of("evolucao", true)))
                .put(BASE + "/FISIOTERAPIA")
                .then()
                .statusCode(status);
    }

    @Test
    void profissionalVeSoADaPropriaArea() {
        Usuario psicologo = novoUsuario(Perfil.PROFISSIONAL, AreaAtuacao.PSICOLOGIA);
        como(psicologo).get(BASE + "/PSICOLOGIA").then().statusCode(200).body("area", equalTo("PSICOLOGIA"));
        como(psicologo).get(BASE + "/ODONTOLOGIA").then().statusCode(403);
        como(novoUsuario(Perfil.ADMIN, null)).get(BASE + "/PSICOLOGIA").then().statusCode(403);
        como(novoUsuario(Perfil.DEV, null)).get(BASE + "/PSICOLOGIA").then().statusCode(403);
    }

    @Test
    void areaNaoConfiguradaUsaOPadraoECadaAlteracaoViraNovaVersao() {
        Usuario master = novoUsuario(Perfil.MASTER, null);
        // ENFERMAGEM só é configurada neste teste
        como(master)
                .get(BASE + "/ENFERMAGEM")
                .then()
                .statusCode(200)
                .body("configurada", equalTo(false))
                .body("id", nullValue())
                .body("campos.evolucao", equalTo(true))
                .body("campos.queixa", equalTo(false))
                .body("campos.emergenciaPermitida", equalTo(false))
                .body("textoSigilo", notNullValue());

        String primeira = como(master)
                .contentType(ContentType.JSON)
                .body(campos(Map.of("queixa", true, "evolucao", true, "sigiloReforcado", true)))
                .put(BASE + "/ENFERMAGEM")
                .then()
                .statusCode(200)
                .body("configurada", equalTo(true))
                .body("campos.queixa", equalTo(true))
                .body("campos.sigiloReforcado", equalTo(true))
                .extract()
                .path("id");
        // igual à vigente: não cria outra versão
        como(master)
                .contentType(ContentType.JSON)
                .body(campos(Map.of("queixa", true, "evolucao", true, "sigiloReforcado", true)))
                .put(BASE + "/ENFERMAGEM")
                .then()
                .statusCode(200)
                .body("id", equalTo(primeira));
        String segunda = como(master)
                .contentType(ContentType.JSON)
                .body(campos(Map.of("evolucao", true, "conduta", true)))
                .put(BASE + "/ENFERMAGEM")
                .then()
                .statusCode(200)
                .extract()
                .path("id");
        assertThat(segunda).isNotEqualTo(primeira);
        como(master)
                .get(BASE + "/ENFERMAGEM")
                .then()
                .body("id", equalTo(segunda))
                .body("campos.queixa", equalTo(false));
        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM configuracao_prontuario WHERE area_atuacao = 'ENFERMAGEM'",
                        Integer.class))
                .isEqualTo(2);
        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM audit_log WHERE acao = 'CONFIGURACAO_PRONTUARIO_ALTERADA' AND entidade_id IN (?, ?)",
                        Integer.class,
                        primeira,
                        segunda))
                .isEqualTo(2);

        // somente inclusão
        assertThatThrownBy(() -> jdbc.update(
                        "UPDATE configuracao_prontuario SET campo_queixa = true WHERE id = ?::uuid", segunda))
                .hasMessageContaining("somente");
        como(master).get(BASE).then().statusCode(200).body("", hasSize(AreaAtuacao.values().length));
    }

    @Test
    void regrasDosCampos() {
        Usuario master = novoUsuario(Perfil.MASTER, null);
        como(master)
                .contentType(ContentType.JSON)
                .body(campos(Map.of("sigiloReforcado", true, "emergenciaPermitida", true)))
                .put(BASE + "/NUTRICAO")
                .then()
                .statusCode(422);
        como(master)
                .contentType(ContentType.JSON)
                .body(campos(Map.of("evolucao", true, "denteRegiao", true)))
                .put(BASE + "/NUTRICAO")
                .then()
                .statusCode(422);
        // faltando um item → 400
        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of("evolucao", true))
                .put(BASE + "/NUTRICAO")
                .then()
                .statusCode(400);
    }

    @Test
    void exemplosDeOdontologiaEPsicologia() {
        como(novoUsuario(Perfil.MASTER, null))
                .get(BASE + "/exemplos")
                .then()
                .statusCode(200)
                .body("ODONTOLOGIA.procedimentos", equalTo(true))
                .body("ODONTOLOGIA.denteRegiao", equalTo(true))
                .body("ODONTOLOGIA.emergenciaPermitida", equalTo(true))
                .body("PSICOLOGIA.procedimentos", equalTo(false))
                .body("PSICOLOGIA.sigiloReforcado", equalTo(true))
                .body("PSICOLOGIA.emergenciaPermitida", equalTo(false));
        como(novoUsuario(Perfil.ADMIN, null)).get(BASE + "/exemplos").then().statusCode(403);
    }

    private static final String BASE = "/api/v1/configuracoes-prontuario";

    /** Todos os itens desligados, exceto os informados. */
    private static Map<String, Object> campos(Map<String, Boolean> ligados) {
        Map<String, Object> corpo = new HashMap<>();
        for (String c : new String[] {
            "queixa",
            "evolucao",
            "conduta",
            "procedimentos",
            "denteRegiao",
            "encaminhamento",
            "sigiloReforcado",
            "emergenciaPermitida"
        }) {
            corpo.put(c, ligados.getOrDefault(c, false));
        }
        return corpo;
    }

    private Usuario novoUsuario(Perfil perfil, AreaAtuacao area) {
        boolean profissional = perfil == Perfil.PROFISSIONAL;
        NovoUsuarioDto dados = new NovoUsuarioDto(
                "Pessoa " + perfil,
                CpfsFicticios.gerar(),
                "cp." + UUID.randomUUID() + "@exemplo.com",
                null,
                perfil,
                profissional ? area : null,
                profissional ? ConselhoProfissional.OUTRO : null,
                profissional ? String.valueOf(System.nanoTime() % 1_000_000_000L) : null,
                profissional ? "BA" : null,
                "Senha#Provisoria1");
        Instant agora = Instant.now();
        Usuario usuario = new Usuario(dados, cpfHasher.calcular(dados.cpf()), passwordEncoder.encode("x"), null, agora);
        usuario.definirSenha(passwordEncoder.encode("Senha#Provisoria1"), false, agora);
        return usuarioRepository.saveAndFlush(usuario);
    }

    private RequestSpecification como(Usuario usuario) {
        return given().port(porta).auth().oauth2(sessaoService.iniciar(usuario).tokenAcesso());
    }
}
