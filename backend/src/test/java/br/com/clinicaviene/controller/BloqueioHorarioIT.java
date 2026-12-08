package br.com.clinicaviene.controller;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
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
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

/**
 * Bloqueio de horário (D-113): o próprio profissional bloqueia direto; o MASTER também, e o profissional é avisado; a
 * recepção pede e o profissional aprova ou recusa. Consultas marcadas impedem o bloqueio. Tudo auditado.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class BloqueioHorarioIT {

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

    /** Terça-feira da semana que vem (sempre no futuro); o profissional atende das 8h às 18h. */
    private LocalDate dia;

    private Usuario recepcao;
    private Usuario master;
    private Usuario profissional;
    private String sala;
    private String categoria;
    private String paciente;

    @BeforeEach
    void preparar() {
        dia = LocalDate.now(BAHIA).plusWeeks(1).with(TemporalAdjusters.nextOrSame(DayOfWeek.TUESDAY));
        recepcao = novoUsuario(Perfil.ADMIN);
        master = novoUsuario(Perfil.MASTER);
        profissional = novoUsuario(Perfil.PROFISSIONAL);
        sala = criar(master, "/api/v1/consultorios", Map.of("nome", "Sala " + UUID.randomUUID()));
        categoria = criar(
                master,
                "/api/v1/categorias-procedimento",
                Map.of(
                        "areaAtuacao",
                        "ODONTOLOGIA",
                        "codigo",
                        "BLOQ_" + System.nanoTime(),
                        "nome",
                        "Bloq " + System.nanoTime()));
        criar(
                recepcao,
                base() + "/horarios-fixos",
                Map.of(
                        "consultorioId",
                        sala,
                        "diaSemana",
                        dia.getDayOfWeek().name(),
                        "horaInicio",
                        "08:00",
                        "horaFim",
                        "18:00",
                        "vigenciaInicio",
                        LocalDate.now(BAHIA).toString()));
        paciente = criar(
                recepcao,
                "/api/v1/pacientes",
                Map.of(
                        "nomeCompleto",
                        "Paciente Bloqueio " + UUID.randomUUID(),
                        "cpf",
                        CpfsFicticios.gerar(),
                        "dataNascimento",
                        "1990-05-20",
                        "telefone",
                        "77999990000"));
    }

    @Test
    void profissionalBloqueiaOProprioHorarioComJustificativa() {
        // sem justificativa não bloqueia
        ausencia(profissional, 10, 11, null)
                .statusCode(422)
                .body("detail", equalTo("Informe a justificativa do bloqueio."));
        // a recepção não bloqueia direto; outro profissional não mexe
        ausencia(recepcao, 10, 11, "Pedido")
                .statusCode(422)
                .body("detail", startsWith("A recepção não bloqueia direto"));
        ausencia(novoUsuario(Perfil.PROFISSIONAL), 10, 11, "Outro").statusCode(403);

        String bloqueio = ausencia(profissional, 10, 11, "Exame de rotina")
                .statusCode(201)
                .body("feitaPeloProfissional", equalTo(true))
                .body("motivo", equalTo("Exame de rotina"))
                .extract()
                .path("id");
        disponibilidade().body("", hasSize(2)).body("[0].fim", equalTo(hora(10).toString()));
        // não se marca no horário bloqueado
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(consulta(10))
                .post("/api/v1/agendamentos")
                .then()
                .statusCode(422);

        como(profissional)
                .post(base() + "/excecoes/" + bloqueio + "/cancelar")
                .then()
                .statusCode(204);
        disponibilidade().body("", hasSize(1));
        assertThat(auditorias("EXCECAO_AGENDA_CRIADA", profissional.getId().toString()))
                .isEqualTo(1);
        assertThat(auditorias("EXCECAO_AGENDA_CANCELADA", profissional.getId().toString()))
                .isEqualTo(1);

        // consulta marcada no período: recusa e diz o horário
        marcar(14);
        ausencia(profissional, 13, 15, "Reunião")
                .statusCode(422)
                .body("detail", startsWith("Há 1 consulta(s) marcada(s) nesse período"))
                .body("detail", containsString("14:00"));
    }

    @Test
    void masterBloqueiaDiretoEOProfissionalEAvisado() throws Exception {
        BlockingQueue<String> avisos = new LinkedBlockingQueue<>();
        StompSession sessao = conectar(profissional);
        assinar(sessao, "/user/queue/avisos", avisos);
        Thread.sleep(300);

        String bloqueio = ausencia(master, 15, 16, "Manutenção do equipamento")
                .statusCode(201)
                .body("feitaPeloProfissional", equalTo(false))
                .extract()
                .path("id");
        assertThat(avisos.poll(5, TimeUnit.SECONDS))
                .contains("\"tipo\":\"HORARIO_BLOQUEADO\"")
                .contains("bloqueou seu horário de")
                .contains("15:00–16:00")
                .contains("Manutenção do equipamento");

        // o bloqueio do MASTER não é desfeito pelo profissional
        como(profissional)
                .post(base() + "/excecoes/" + bloqueio + "/cancelar")
                .then()
                .statusCode(403);
        como(master).post(base() + "/excecoes/" + bloqueio + "/cancelar").then().statusCode(204);
        assertThat(avisos.poll(5, TimeUnit.SECONDS)).contains("\"tipo\":\"BLOQUEIO_DESFEITO\"");
        sessao.disconnect();
    }

    @Test
    void pedidoDaRecepcaoEsperaOProfissionalAprovarOuRecusar() throws Exception {
        BlockingQueue<String> avisosProfissional = new LinkedBlockingQueue<>();
        BlockingQueue<String> avisosRecepcao = new LinkedBlockingQueue<>();
        StompSession sessaoProfissional = conectar(profissional);
        StompSession sessaoRecepcao = conectar(recepcao);
        assinar(sessaoProfissional, "/user/queue/avisos", avisosProfissional);
        assinar(sessaoRecepcao, "/user/queue/avisos", avisosRecepcao);
        Thread.sleep(300);

        // justificativa obrigatória
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("inicio", hora(9).toString(), "fim", hora(10).toString()))
                .post(base() + "/pedidos-bloqueio")
                .then()
                .statusCode(400);
        String pedido = pedir(9, 10, "Paciente particular pediu o horário")
                .statusCode(201)
                .body("situacao", equalTo("PENDENTE"))
                .body("pedidoPorNome", equalTo(recepcao.getNomeCompleto()))
                .extract()
                .path("id");
        assertThat(avisosProfissional.poll(5, TimeUnit.SECONDS))
                .contains("\"tipo\":\"PEDIDO_BLOQUEIO\"")
                .contains("pediu para bloquear seu horário de")
                .contains("09:00–10:00");
        // pendente: o horário continua disponível
        disponibilidade().body("", hasSize(1));

        // só o profissional do pedido responde
        como(recepcao)
                .post("/api/v1/pedidos-bloqueio/" + pedido + "/aprovar")
                .then()
                .statusCode(403);
        como(novoUsuario(Perfil.PROFISSIONAL))
                .post("/api/v1/pedidos-bloqueio/" + pedido + "/aprovar")
                .then()
                .statusCode(403);
        como(profissional)
                .get(base() + "/pedidos-bloqueio")
                .then()
                .statusCode(200)
                .body("id", hasItem(pedido));
        como(novoUsuario(Perfil.PROFISSIONAL))
                .get(base() + "/pedidos-bloqueio")
                .then()
                .statusCode(403);

        como(profissional)
                .post("/api/v1/pedidos-bloqueio/" + pedido + "/aprovar")
                .then()
                .statusCode(200)
                .body("situacao", equalTo("APROVADO"))
                .body("respondidoPorNome", equalTo(profissional.getNomeCompleto()));
        assertThat(avisosRecepcao.poll(5, TimeUnit.SECONDS))
                .contains("\"tipo\":\"PEDIDO_BLOQUEIO_RESPONDIDO\"")
                .contains("aprovou");
        // 8h–18h menos 9h–10h: sobram 8h–9h e 10h–18h
        disponibilidade()
                .body("", hasSize(2))
                .body("[0].fim", equalTo(hora(9).toString()))
                .body("[1].inicio", equalTo(hora(10).toString()));
        // aprovado vira bloqueio do próprio profissional (ele pode desfazer)
        como(profissional).get(base() + "/horarios").then().body("excecoes[0].feitaPeloProfissional", equalTo(true));
        como(profissional)
                .post("/api/v1/pedidos-bloqueio/" + pedido + "/aprovar")
                .then()
                .statusCode(422);

        // cancelado por quem pediu: o profissional é avisado e não responde mais
        String cancelado = pedir(16, 17, "Engano").statusCode(201).extract().path("id");
        avisosProfissional.poll(5, TimeUnit.SECONDS);
        como(recepcao)
                .post("/api/v1/pedidos-bloqueio/" + cancelado + "/cancelar")
                .then()
                .statusCode(200)
                .body("situacao", equalTo("CANCELADO"));
        assertThat(avisosProfissional.poll(5, TimeUnit.SECONDS)).contains("\"tipo\":\"PEDIDO_BLOQUEIO_CANCELADO\"");
        como(profissional)
                .contentType(ContentType.JSON)
                .body(Map.of())
                .post("/api/v1/pedidos-bloqueio/" + cancelado + "/recusar")
                .then()
                .statusCode(422);

        // consulta marcada enquanto o pedido esperava: a aprovação é recusada; o profissional recusa com motivo
        String atrasado = pedir(11, 12, "Curso").statusCode(201).extract().path("id");
        marcar(11);
        como(profissional)
                .post("/api/v1/pedidos-bloqueio/" + atrasado + "/aprovar")
                .then()
                .statusCode(422)
                .body("detail", containsString("11:00"));
        como(profissional)
                .contentType(ContentType.JSON)
                .body(Map.of("motivo", "Tenho paciente"))
                .post("/api/v1/pedidos-bloqueio/" + atrasado + "/recusar")
                .then()
                .statusCode(200)
                .body("situacao", equalTo("RECUSADO"))
                .body("respostaMotivo", equalTo("Tenho paciente"));
        // e já com consulta no período, nem dá para pedir
        pedir(11, 12, "De novo").statusCode(422);
        // fora dos horários do profissional (atende das 8h às 18h) não há o que bloquear nem pedir (D-113)
        pedir(19, 20, "Fora do horário")
                .statusCode(422)
                .body("detail", startsWith("O profissional não atende nesse período"));
        ausencia(profissional, 6, 7, "Cedo demais").statusCode(422);

        assertThat(auditorias("PEDIDO_BLOQUEIO_CRIADO", pedido)).isEqualTo(1);
        assertThat(auditorias("PEDIDO_BLOQUEIO_APROVADO", pedido)).isEqualTo(1);
        assertThat(auditorias("PEDIDO_BLOQUEIO_CANCELADO", cancelado)).isEqualTo(1);
        assertThat(auditorias("PEDIDO_BLOQUEIO_RECUSADO", atrasado)).isEqualTo(1);
        sessaoProfissional.disconnect();
        sessaoRecepcao.disconnect();
    }

    @Test
    void consultorioBloqueadoSaiDaDisponibilidadeDeTodos() {
        String api = "/api/v1/bloqueios-consultorio";
        Map<String, Object> corpo =
                new HashMap<>(Map.of("consultorioId", sala, "inicio", hora(13).toString(), "fim", hora(14).toString()));
        // motivo obrigatório; profissional e DEV não bloqueiam consultório
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(corpo)
                .post(api)
                .then()
                .statusCode(400);
        corpo.put("motivo", "Manutenção da cadeira");
        como(profissional)
                .contentType(ContentType.JSON)
                .body(corpo)
                .post(api)
                .then()
                .statusCode(403);
        como(novoUsuario(Perfil.DEV))
                .contentType(ContentType.JSON)
                .body(corpo)
                .post(api)
                .then()
                .statusCode(403);

        String bloqueio = como(recepcao)
                .contentType(ContentType.JSON)
                .body(corpo)
                .post(api)
                .then()
                .statusCode(201)
                .body("criadoPorNome", equalTo(recepcao.getNomeCompleto()))
                .extract()
                .path("id");
        // 8h–18h menos 13h–14h, e não se marca nesse horário
        disponibilidade().body("", hasSize(2)).body("[0].fim", equalTo(hora(13).toString()));
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(consulta(13))
                .post("/api/v1/agendamentos")
                .then()
                .statusCode(422);
        // o profissional vê o bloqueio no calendário
        como(profissional)
                .get(api + "?de=" + dia + "&ate=" + dia)
                .then()
                .statusCode(200)
                .body("id", hasItem(bloqueio));

        // consulta marcada impede bloquear o consultório
        marcar(15);
        corpo.put("inicio", hora(14).toString());
        corpo.put("fim", hora(16).toString());
        como(master)
                .contentType(ContentType.JSON)
                .body(corpo)
                .post(api)
                .then()
                .statusCode(422)
                .body("detail", containsString("15:00"));

        como(profissional).post(api + "/" + bloqueio + "/cancelar").then().statusCode(403);
        como(master).post(api + "/" + bloqueio + "/cancelar").then().statusCode(204);
        disponibilidade().body("", hasSize(1));
        assertThat(auditorias("BLOQUEIO_CONSULTORIO_CRIADO", bloqueio)).isEqualTo(1);
        assertThat(auditorias("BLOQUEIO_CONSULTORIO_CANCELADO", bloqueio)).isEqualTo(1);
    }

    // --- apoio ---

    private String base() {
        return "/api/v1/profissionais/" + profissional.getId();
    }

    private Instant hora(int h) {
        return dia.atTime(LocalTime.of(h, 0)).atZone(BAHIA).toInstant();
    }

    private ValidatableResponse ausencia(Usuario quem, int de, int ate, String motivo) {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("tipo", "AUSENCIA");
        corpo.put("inicio", hora(de).toString());
        corpo.put("fim", hora(ate).toString());
        if (motivo != null) {
            corpo.put("motivo", motivo);
        }
        return como(quem)
                .contentType(ContentType.JSON)
                .body(corpo)
                .post(base() + "/excecoes")
                .then();
    }

    private ValidatableResponse pedir(int de, int ate, String motivo) {
        return como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("inicio", hora(de).toString(), "fim", hora(ate).toString(), "motivo", motivo))
                .post(base() + "/pedidos-bloqueio")
                .then();
    }

    private ValidatableResponse disponibilidade() {
        return como(profissional)
                .get(base() + "/disponibilidade?de=" + dia + "&ate=" + dia)
                .then()
                .statusCode(200);
    }

    private Map<String, Object> consulta(int h) {
        return Map.of(
                "pacienteId",
                paciente,
                "profissionalId",
                profissional.getId().toString(),
                "consultorioId",
                sala,
                "inicio",
                hora(h).toString(),
                "itens",
                List.of(Map.of("categoriaId", categoria)));
    }

    private void marcar(int h) {
        criar(recepcao, "/api/v1/agendamentos", consulta(h));
    }

    private int auditorias(String acao, String entidadeId) {
        Integer total = jdbc.queryForObject(
                "SELECT count(*) FROM audit_log WHERE acao = ? AND entidade_id = ?", Integer.class, acao, entidadeId);
        return total == null ? 0 : total;
    }

    private StompSession conectar(Usuario usuario) throws Exception {
        WebSocketStompClient cliente = new WebSocketStompClient(new StandardWebSocketClient());
        StompHeaders cabecalhos = new StompHeaders();
        cabecalhos.add(
                "Authorization", "Bearer " + sessaoService.iniciar(usuario).tokenAcesso());
        return cliente.connectAsync(
                        "ws://localhost:" + porta + "/api/v1/ws",
                        new WebSocketHttpHeaders(),
                        cabecalhos,
                        new StompSessionHandlerAdapter() {})
                .get(5, TimeUnit.SECONDS);
    }

    private static void assinar(StompSession sessao, String destino, BlockingQueue<String> fila) {
        sessao.subscribe(destino, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders cabecalhos) {
                return byte[].class;
            }

            @Override
            public void handleFrame(StompHeaders cabecalhos, Object corpo) {
                fila.add(new String((byte[]) corpo, StandardCharsets.UTF_8));
            }
        });
    }

    private String criar(Usuario quem, String caminho, Map<String, Object> corpo) {
        return como(quem)
                .contentType(ContentType.JSON)
                .body(corpo)
                .post(caminho)
                .then()
                .statusCode(201)
                .extract()
                .path("id");
    }

    private RequestSpecification como(Usuario usuario) {
        return given().port(porta).auth().oauth2(sessaoService.iniciar(usuario).tokenAcesso());
    }

    private Usuario novoUsuario(Perfil perfil) {
        boolean prof = perfil == Perfil.PROFISSIONAL;
        NovoUsuarioDto dados = new NovoUsuarioDto(
                "Pessoa " + perfil + " " + UUID.randomUUID(),
                CpfsFicticios.gerar(),
                "bloq." + UUID.randomUUID() + "@exemplo.com",
                null,
                perfil,
                prof ? AreaAtuacao.ODONTOLOGIA : null,
                prof ? ConselhoProfissional.CRO : null,
                prof ? String.valueOf(System.nanoTime() % 1_000_000_000L) : null,
                prof ? "BA" : null,
                "Senha#Provisoria1");
        Instant agora = Instant.now();
        Usuario usuario = new Usuario(dados, cpfHasher.calcular(dados.cpf()), passwordEncoder.encode("x"), null, agora);
        usuario.definirSenha(passwordEncoder.encode("Senha#Provisoria1"), false, agora);
        return usuarioRepository.saveAndFlush(usuario);
    }
}
