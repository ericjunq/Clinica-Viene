package br.com.clinicaviene.controller;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

import br.com.clinicaviene.CpfsFicticios;
import br.com.clinicaviene.TestcontainersConfiguration;
import br.com.clinicaviene.dto.NovoUsuarioDto;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.enums.ConselhoProfissional;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.repository.UsuarioRepository;
import br.com.clinicaviene.service.SessaoService;
import br.com.clinicaviene.service.VinculoService;
import br.com.clinicaviene.util.CpfHasher;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

/** Pedido de orçamento do profissional à recepção (D-140): envio, aviso, conversão em orçamento e permissões. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class PedidoOrcamentoIT {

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
    private VinculoService vinculoService;

    private Usuario recepcao;
    private Usuario master;
    private Usuario dentista;
    private String categoria;
    private String paciente;

    @BeforeEach
    void preparar() {
        recepcao = usuario(Perfil.ADMIN);
        master = usuario(Perfil.MASTER);
        dentista = usuario(Perfil.PROFISSIONAL);
        // o banco é compartilhado: cada teste grava a configuração de que depende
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
        Map<String, Object> campos = new HashMap<>(Map.of(
                "queixa",
                true,
                "evolucao",
                true,
                "conduta",
                true,
                "procedimentos",
                true,
                "denteRegiao",
                true,
                "encaminhamento",
                false,
                "sigiloReforcado",
                false,
                "emergenciaPermitida",
                true));
        como(master)
                .contentType(ContentType.JSON)
                .body(campos)
                .put("/api/v1/configuracoes-prontuario/ODONTOLOGIA")
                .then()
                .statusCode(200);
        String sufixo = String.valueOf(System.nanoTime());
        categoria = como(master)
                .contentType(ContentType.JSON)
                .body(Map.of("areaAtuacao", "ODONTOLOGIA", "codigo", "PED_" + sufixo, "nome", "Pedido " + sufixo))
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
                        "50",
                        "vigenciaInicio",
                        LocalDate.now(BAHIA).toString()))
                .post("/api/v1/financeiro/configuracao/repasses")
                .then()
                .statusCode(201);
        paciente = como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "nomeCompleto",
                        "Paciente Pedido " + UUID.randomUUID(),
                        "cpf",
                        CpfsFicticios.gerar(),
                        "dataNascimento",
                        "1985-02-03",
                        "telefone",
                        "77999990000"))
                .post("/api/v1/pacientes")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
        vinculoService.criarManual(
                UUID.fromString(paciente),
                dentista.getId(),
                "Início do tratamento",
                new UsuarioAutenticado(recepcao.getId(), Perfil.ADMIN));
    }

    @Test
    void profissionalEnviaERecepcaoCriaOOrcamento() {
        String registro = registro(List.of(
                Map.of("categoriaId", categoria, "descricao", "Restauração", "denteRegiao", "36"),
                Map.of("categoriaId", categoria, "descricao", "Profilaxia")));
        String pedido = "/api/v1/registros-atendimento/" + registro + "/pedido-orcamento";

        // só o profissional autor envia
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of())
                .post(pedido)
                .then()
                .statusCode(403);
        // valor opcional: só o primeiro procedimento tem valor sugerido
        como(dentista)
                .contentType(ContentType.JSON)
                .body(Map.of("valores", List.of("150.00")))
                .post(pedido)
                .then()
                .statusCode(201)
                .body("itens", hasSize(2))
                .body("itens[0].descricao", equalTo("Restauração"))
                .body("itens[0].valorSugerido", equalTo(150.00f))
                .body("itens[1].valorSugerido", equalTo(null));
        como(dentista)
                .contentType(ContentType.JSON)
                .body(Map.of())
                .post(pedido)
                .then()
                .statusCode(409);
        como(dentista)
                .get("/api/v1/pacientes/" + paciente + "/prontuario")
                .then()
                .statusCode(200)
                .body("registros[0].enviadoARecepcao", equalTo(true));

        // a recepção vê o pedido (o profissional não lista os pedidos da recepção)
        String pendentes = "/api/v1/pacientes/" + paciente + "/pedidos-orcamento";
        como(dentista).get(pendentes).then().statusCode(403);
        String pedidoId = como(recepcao)
                .get(pendentes)
                .then()
                .statusCode(200)
                .body("", hasSize(1))
                .body("[0].itens", hasSize(2))
                .extract()
                .path("[0].id");

        String atender = "/api/v1/pedidos-orcamento/" + pedidoId + "/orcamento";
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("valores", List.of("150.00")))
                .post(atender)
                .then()
                .statusCode(422);
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("valores", List.of("180.00", "90.00")))
                .post(atender)
                .then()
                .statusCode(201)
                .body("situacao", equalTo("ABERTO"))
                .body("itens", hasSize(2))
                .body("itens[0].valorProcedimento", equalTo(180.00f))
                .body("itens[0].profissionalId", equalTo(dentista.getId().toString()));
        como(recepcao).get(pendentes).then().statusCode(200).body("", hasSize(0));
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("valores", List.of("180.00", "90.00")))
                .post(atender)
                .then()
                .statusCode(409);
    }

    @Test
    void registroSemProcedimentoNaoGeraPedido() {
        String registro = como(dentista)
                .contentType(ContentType.JSON)
                .body(Map.of("evolucao", "Orientação de higiene"))
                .post("/api/v1/pacientes/" + paciente + "/prontuario/registros")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
        como(dentista)
                .contentType(ContentType.JSON)
                .body(Map.of())
                .post("/api/v1/registros-atendimento/" + registro + "/pedido-orcamento")
                .then()
                .statusCode(422);
    }

    private String registro(List<Map<String, String>> procedimentos) {
        return como(dentista)
                .contentType(ContentType.JSON)
                .body(Map.of("evolucao", "Atendimento", "procedimentos", procedimentos))
                .post("/api/v1/pacientes/" + paciente + "/prontuario/registros")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
    }

    private Usuario usuario(Perfil perfil) {
        boolean prof = perfil == Perfil.PROFISSIONAL;
        NovoUsuarioDto dados = new NovoUsuarioDto(
                "Pessoa " + perfil + " " + UUID.randomUUID(),
                CpfsFicticios.gerar(),
                "ped." + UUID.randomUUID() + "@exemplo.com",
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
