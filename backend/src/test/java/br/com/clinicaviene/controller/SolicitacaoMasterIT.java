package br.com.clinicaviene.controller;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.startsWith;

import br.com.clinicaviene.CpfsFicticios;
import br.com.clinicaviene.TestcontainersConfiguration;
import br.com.clinicaviene.dto.NovoUsuarioDto;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.repository.UsuarioRepository;
import br.com.clinicaviene.service.SessaoService;
import br.com.clinicaviene.util.CpfHasher;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import java.time.Instant;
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

/** Só o DEV cria MASTER; o MASTER solicita ao DEV, que atende ou recusa (D-114). */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class SolicitacaoMasterIT {

    private static final String API = "/api/v1/solicitacoes-master";
    private static final String SENHA = "Senha#Provisoria1";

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

    @ParameterizedTest(name = "{0} cria MASTER direto → {1}")
    @CsvSource({"DEV, 201", "MASTER, 403", "ADMIN, 403", "PROFISSIONAL, 403"})
    void soDevCriaMaster(Perfil perfil, int status) {
        como(usuario(perfil))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "nomeCompleto",
                        "Novo Master",
                        "cpf",
                        CpfsFicticios.gerar(),
                        "email",
                        "nm." + UUID.randomUUID() + "@exemplo.com",
                        "perfil",
                        "MASTER",
                        "senhaProvisoria",
                        SENHA))
                .post("/api/v1/usuarios")
                .then()
                .statusCode(status);
    }

    @ParameterizedTest(name = "{0} solicita novo MASTER → {1}")
    @CsvSource({"MASTER, 201", "DEV, 403", "ADMIN, 403", "PROFISSIONAL, 403"})
    void soMasterSolicita(Perfil perfil, int status) {
        como(usuario(perfil))
                .contentType(ContentType.JSON)
                .body(pedido(CpfsFicticios.gerar()))
                .post(API)
                .then()
                .statusCode(status);
    }

    @Test
    void devAtendeEOMasterNovoExisteComSenhaProvisoria() {
        Usuario master = usuario(Perfil.MASTER);
        Usuario dev = usuario(Perfil.DEV);
        String cpf = CpfsFicticios.gerar();
        String id = como(master)
                .contentType(ContentType.JSON)
                .body(pedido(cpf))
                .post(API)
                .then()
                .statusCode(201)
                .body("situacao", equalTo("PENDENTE"))
                .body("cpfMascarado", startsWith("***."))
                .body("solicitadoPor", equalTo(master.getNomeCompleto()))
                .extract()
                .path("id");
        // CPF guardado cifrado
        assertThat(jdbc.queryForObject("select cpf from solicitacao_master where id = ?::uuid", String.class, id))
                .doesNotContain(cpf);
        // mesmo CPF pendente de novo → 422; ADMIN não vê a lista
        como(usuario(Perfil.MASTER))
                .contentType(ContentType.JSON)
                .body(pedido(cpf))
                .post(API)
                .then()
                .statusCode(422);
        como(usuario(Perfil.ADMIN)).get(API).then().statusCode(403);
        // o DEV vê; o outro MASTER não vê a solicitação deste
        como(dev).get(API).then().statusCode(200).body("id", hasItem(id));
        como(usuario(Perfil.MASTER)).get(API).then().statusCode(200).body("id", not(hasItem(id)));

        // senha fraca → 422 e nada muda
        como(dev)
                .contentType(ContentType.JSON)
                .body(Map.of("senhaProvisoria", "fraca"))
                .post(API + "/" + id + "/atender")
                .then()
                .statusCode(422);
        como(usuario(Perfil.MASTER))
                .contentType(ContentType.JSON)
                .body(Map.of("senhaProvisoria", SENHA))
                .post(API + "/" + id + "/atender")
                .then()
                .statusCode(403);
        como(dev)
                .contentType(ContentType.JSON)
                .body(Map.of("senhaProvisoria", SENHA))
                .post(API + "/" + id + "/atender")
                .then()
                .statusCode(200)
                .body("situacao", equalTo("ATENDIDA"))
                .body("usuarioCriadoId", notNullValue());

        Usuario criado =
                usuarioRepository.findByCpfHash(cpfHasher.calcular(cpf)).orElseThrow();
        assertThat(criado.getPerfil()).isEqualTo(Perfil.MASTER);
        assertThat(criado.isTrocarSenha()).isTrue();
        // já atendida: não atende nem cancela de novo
        como(dev)
                .contentType(ContentType.JSON)
                .body(Map.of("senhaProvisoria", SENHA))
                .post(API + "/" + id + "/atender")
                .then()
                .statusCode(422);
        como(master).post(API + "/" + id + "/cancelar").then().statusCode(422);
        assertThat(jdbc.queryForObject(
                        "select count(*) from audit_log where acao = 'SOLICITACAO_MASTER_ATENDIDA' and entidade_id = ?",
                        Integer.class,
                        id))
                .isEqualTo(1);
    }

    @Test
    void devRecusaEMasterCancelaOProprio() {
        Usuario master = usuario(Perfil.MASTER);
        String recusada = como(master)
                .contentType(ContentType.JSON)
                .body(pedido(CpfsFicticios.gerar()))
                .post(API)
                .then()
                .statusCode(201)
                .extract()
                .path("id");
        como(usuario(Perfil.DEV))
                .contentType(ContentType.JSON)
                .body(Map.of("motivo", "Já há MASTER suficiente"))
                .post(API + "/" + recusada + "/recusar")
                .then()
                .statusCode(200)
                .body("situacao", equalTo("RECUSADA"))
                .body("respostaMotivo", equalTo("Já há MASTER suficiente"));

        String cancelada = como(master)
                .contentType(ContentType.JSON)
                .body(pedido(CpfsFicticios.gerar()))
                .post(API)
                .then()
                .statusCode(201)
                .extract()
                .path("id");
        como(usuario(Perfil.MASTER))
                .post(API + "/" + cancelada + "/cancelar")
                .then()
                .statusCode(403);
        como(master)
                .post(API + "/" + cancelada + "/cancelar")
                .then()
                .statusCode(200)
                .body("situacao", equalTo("CANCELADA"));
    }

    @Test
    void naoSolicitaCpfDeUsuarioExistenteNemInvalido() {
        Usuario existente = usuario(Perfil.ADMIN);
        como(usuario(Perfil.MASTER))
                .contentType(ContentType.JSON)
                .body(pedido(existente.getCpf()))
                .post(API)
                .then()
                .statusCode(422)
                .body("detail", equalTo("Já existe um usuário com este CPF."));
        como(usuario(Perfil.MASTER))
                .contentType(ContentType.JSON)
                .body(pedido("111.111.111-11"))
                .post(API)
                .then()
                .statusCode(422);
    }

    @Test
    void naoSolicitaEmailDeUsuarioExistente() {
        Usuario existente = usuario(Perfil.ADMIN);
        Map<String, Object> corpo = new java.util.HashMap<>(pedido(CpfsFicticios.gerar()));
        corpo.put("email", existente.getEmail().toUpperCase());
        como(usuario(Perfil.MASTER))
                .contentType(ContentType.JSON)
                .body(corpo)
                .post(API)
                .then()
                .statusCode(422)
                .body("detail", equalTo("Já existe um usuário com este e-mail."));
    }

    @Test
    void masterPedePromocaoDeAdminEDevAprova() {
        Usuario master = usuario(Perfil.MASTER);
        Usuario dev = usuario(Perfil.DEV);
        Usuario admin = usuario(Perfil.ADMIN);
        String promocao = API + "/promocao";

        // só ADMIN ativo é promovido; só o MASTER pede
        como(master)
                .contentType(ContentType.JSON)
                .body(promocao(usuario(Perfil.PROFISSIONAL)))
                .post(promocao)
                .then()
                .statusCode(422);
        como(master)
                .contentType(ContentType.JSON)
                .body(promocao(usuario(Perfil.MASTER)))
                .post(promocao)
                .then()
                .statusCode(422);
        como(usuario(Perfil.ADMIN))
                .contentType(ContentType.JSON)
                .body(promocao(admin))
                .post(promocao)
                .then()
                .statusCode(403);

        String id = como(master)
                .contentType(ContentType.JSON)
                .body(promocao(admin))
                .post(promocao)
                .then()
                .statusCode(201)
                .body("tipo", equalTo("PROMOCAO"))
                .body("usuarioAlvoId", equalTo(admin.getId().toString()))
                .body("nomeCompleto", equalTo(admin.getNomeCompleto()))
                .body("cpfMascarado", startsWith("***."))
                .extract()
                .path("id");
        // mesma pessoa já com pedido pendente (de qualquer tipo)
        como(usuario(Perfil.MASTER))
                .contentType(ContentType.JSON)
                .body(promocao(admin))
                .post(promocao)
                .then()
                .statusCode(422)
                .body("detail", equalTo("Já existe uma solicitação pendente para esta pessoa."));

        // o DEV aprova sem senha: o ADMIN vira MASTER (não cria usuário novo)
        como(dev)
                .contentType(ContentType.JSON)
                .body(Map.of())
                .post(API + "/" + id + "/atender")
                .then()
                .statusCode(200)
                .body("situacao", equalTo("ATENDIDA"))
                .body("usuarioCriadoId", equalTo(null));
        assertThat(usuarioRepository.findById(admin.getId()).orElseThrow().getPerfil())
                .isEqualTo(Perfil.MASTER);
        assertThat(jdbc.queryForObject(
                        "select count(*) from audit_log where acao = 'USUARIO_PERFIL_ALTERADO' and entidade_id = ?",
                        Integer.class,
                        admin.getId().toString()))
                .isEqualTo(1);
    }

    @Test
    void promocaoDeAdminDesativadoEnquantoEsperavaERecusada() {
        Usuario master = usuario(Perfil.MASTER);
        Usuario admin = usuario(Perfil.ADMIN);
        String id = como(master)
                .contentType(ContentType.JSON)
                .body(promocao(admin))
                .post(API + "/promocao")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of("status", "INATIVO"))
                .patch("/api/v1/usuarios/" + admin.getId() + "/status")
                .then()
                .statusCode(200);
        como(usuario(Perfil.DEV))
                .contentType(ContentType.JSON)
                .body(Map.of())
                .post(API + "/" + id + "/atender")
                .then()
                .statusCode(422)
                .body("detail", equalTo("Só um usuário ADMIN ativo pode ser promovido a MASTER."));
    }

    @Test
    void novoMasterSemSenhaProvisoriaNaoEAtendido() {
        String id = como(usuario(Perfil.MASTER))
                .contentType(ContentType.JSON)
                .body(pedido(CpfsFicticios.gerar()))
                .post(API)
                .then()
                .statusCode(201)
                .extract()
                .path("id");
        como(usuario(Perfil.DEV))
                .contentType(ContentType.JSON)
                .body(Map.of())
                .post(API + "/" + id + "/atender")
                .then()
                .statusCode(422)
                .body("detail", equalTo("Defina a senha provisória do novo MASTER."));
    }

    // --- apoio ---

    private static Map<String, Object> promocao(Usuario alvo) {
        return Map.of("usuarioId", alvo.getId().toString(), "justificativa", "Vai dividir a gestão da clínica");
    }

    private static Map<String, Object> pedido(String cpf) {
        return Map.of(
                "nomeCompleto",
                "Sócia Fictícia",
                "cpf",
                cpf,
                "email",
                "socia." + UUID.randomUUID() + "@exemplo.com",
                "justificativa",
                "Nova sócia da clínica");
    }

    private Usuario usuario(Perfil perfil) {
        boolean profissional = perfil == Perfil.PROFISSIONAL;
        NovoUsuarioDto dados = new NovoUsuarioDto(
                "Pessoa " + perfil + " " + UUID.randomUUID(),
                CpfsFicticios.gerar(),
                "sm." + UUID.randomUUID() + "@exemplo.com",
                null,
                perfil,
                profissional ? br.com.clinicaviene.enums.AreaAtuacao.ODONTOLOGIA : null,
                profissional ? br.com.clinicaviene.enums.ConselhoProfissional.CRO : null,
                profissional ? String.valueOf(System.nanoTime() % 1_000_000_000L) : null,
                profissional ? "BA" : null,
                SENHA);
        Instant agora = Instant.now();
        Usuario u = new Usuario(dados, cpfHasher.calcular(dados.cpf()), passwordEncoder.encode(SENHA), null, agora);
        u.definirSenha(passwordEncoder.encode(SENHA), false, agora);
        return usuarioRepository.saveAndFlush(u);
    }

    private RequestSpecification como(Usuario usuario) {
        return given().port(porta).auth().oauth2(sessaoService.iniciar(usuario).tokenAcesso());
    }
}
