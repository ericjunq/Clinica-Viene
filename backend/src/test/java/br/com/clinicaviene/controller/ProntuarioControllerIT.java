package br.com.clinicaviene.controller;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

import br.com.clinicaviene.CpfsFicticios;
import br.com.clinicaviene.TestcontainersConfiguration;
import br.com.clinicaviene.dto.NovoPacienteRequest;
import br.com.clinicaviene.dto.NovoUsuarioDto;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.enums.ConselhoProfissional;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.repository.UsuarioRepository;
import br.com.clinicaviene.service.PacienteService;
import br.com.clinicaviene.service.SessaoService;
import br.com.clinicaviene.service.VinculoService;
import br.com.clinicaviene.util.CpfHasher;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

/** Prontuário pela API (D-121): só o profissional vinculado; registro e adendo. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ProntuarioControllerIT {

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
    private PacienteService pacienteService;

    @Autowired
    private VinculoService vinculoService;

    @Test
    void profissionalVinculadoRegistraEAdicionaAdendo() {
        Usuario recepcao = novoUsuario(Perfil.ADMIN);
        UsuarioAutenticado recepcaoAutenticada = new UsuarioAutenticado(recepcao.getId(), Perfil.ADMIN);
        UUID paciente = pacienteService
                .preCadastrar(
                        new NovoPacienteRequest(
                                "Paciente API " + UUID.randomUUID(),
                                CpfsFicticios.gerar(),
                                LocalDate.of(1980, 1, 2),
                                null,
                                "77999990002",
                                null,
                                null,
                                null,
                                false),
                        recepcaoAutenticada)
                .getId();
        Usuario profissional = novoUsuario(Perfil.PROFISSIONAL);
        String prontuario = "/api/v1/pacientes/" + paciente + "/prontuario";

        como(profissional).get(prontuario).then().statusCode(403);
        vinculoService.criarManual(paciente, profissional.getId(), "Início", recepcaoAutenticada);
        como(recepcao).get(prontuario).then().statusCode(403);
        como(novoUsuario(Perfil.MASTER)).get(prontuario).then().statusCode(403);

        String registro = como(profissional)
                .contentType(ContentType.JSON)
                .body(Map.of("evolucao", "Avaliação inicial"))
                .post(prontuario + "/registros")
                .then()
                .statusCode(201)
                .body("conteudo.evolucao", equalTo("Avaliação inicial"))
                .body("integro", equalTo(true))
                .extract()
                .path("id");
        // campo vazio de adendo → 400; adendo do autor → 201
        como(profissional)
                .contentType(ContentType.JSON)
                .body(Map.of("texto", " "))
                .post("/api/v1/registros-atendimento/" + registro + "/adendos")
                .then()
                .statusCode(400);
        como(profissional)
                .contentType(ContentType.JSON)
                .body(Map.of("texto", "Complemento"))
                .post("/api/v1/registros-atendimento/" + registro + "/adendos")
                .then()
                .statusCode(201)
                .body("texto", equalTo("Complemento"));
        como(profissional)
                .get(prontuario)
                .then()
                .statusCode(200)
                .body("registros", hasSize(1))
                .body("registros[0].adendos", hasSize(1))
                .body("alertaFicha", equalTo("SEM_FICHA"));
    }

    @Test
    void acessoDeEmergenciaPelaApi() {
        Usuario recepcao = novoUsuario(Perfil.ADMIN);
        UUID paciente = pacienteService
                .preCadastrar(
                        new NovoPacienteRequest(
                                "Paciente API " + UUID.randomUUID(),
                                CpfsFicticios.gerar(),
                                LocalDate.of(1981, 1, 2),
                                null,
                                "77999990004",
                                null,
                                null,
                                null,
                                false),
                        new UsuarioAutenticado(recepcao.getId(), Perfil.ADMIN))
                .getId();
        Usuario profissional = novoUsuario(Perfil.PROFISSIONAL);
        String base = "/api/v1/pacientes/" + paciente;

        como(profissional).get(base + "/acesso-clinico").then().statusCode(200).body("vinculado", equalTo(false));
        como(recepcao).get(base + "/acesso-clinico").then().statusCode(403);
        como(profissional)
                .contentType(ContentType.JSON)
                .body(Map.of("justificativa", "curta"))
                .post(base + "/acesso-emergencia")
                .then()
                .statusCode(400);
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("justificativa", "Recepção tentando abrir acesso de emergência"))
                .post(base + "/acesso-emergencia")
                .then()
                .statusCode(403);
        Usuario master = novoUsuario(Perfil.MASTER);
        como(master).get("/api/v1/acessos-emergencia").then().statusCode(200);
        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of("situacao", "CONFERIDO"))
                .post("/api/v1/acessos-emergencia/" + UUID.randomUUID() + "/conferencia")
                .then()
                .statusCode(404);
        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of("situacao", "TALVEZ"))
                .post("/api/v1/acessos-emergencia/" + UUID.randomUUID() + "/conferencia")
                .then()
                .statusCode(400);
        como(recepcao).get("/api/v1/acessos-emergencia").then().statusCode(403);
    }

    @Test
    void linkDeAssinaturaPelaApi() {
        // página pública: link inválido → 404; sem CPF → 400
        given().port(porta)
                .contentType(ContentType.JSON)
                .header("X-Assinatura-Procedimento", "token-que-nao-existe")
                .body(Map.of("cpf", "529.982.247-25"))
                .post("/api/v1/publico/assinaturas-procedimento/resumo")
                .then()
                .statusCode(404);
        given().port(porta)
                .contentType(ContentType.JSON)
                .body(Map.of())
                .post("/api/v1/publico/assinaturas-procedimento/assinar")
                .then()
                .statusCode(400);
        // gerar o link é do profissional autor
        como(novoUsuario(Perfil.ADMIN))
                .contentType(ContentType.JSON)
                .body(Map.of("enviarEmail", false))
                .post("/api/v1/registros-atendimento/" + UUID.randomUUID() + "/link-assinatura")
                .then()
                .statusCode(403);
    }

    private Usuario novoUsuario(Perfil perfil) {
        boolean profissional = perfil == Perfil.PROFISSIONAL;
        NovoUsuarioDto dados = new NovoUsuarioDto(
                "Pessoa " + perfil,
                CpfsFicticios.gerar(),
                "pc." + UUID.randomUUID() + "@exemplo.com",
                null,
                perfil,
                profissional ? AreaAtuacao.ODONTOLOGIA : null,
                profissional ? ConselhoProfissional.CRO : null,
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
