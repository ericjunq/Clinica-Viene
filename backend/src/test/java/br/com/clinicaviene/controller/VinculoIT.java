package br.com.clinicaviene.controller;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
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
import br.com.clinicaviene.service.VinculoService;
import br.com.clinicaviene.util.CpfHasher;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

/**
 * Vínculo profissional↔paciente (D-118): nasce no check-in, recepção/MASTER criam/encerram/transferem com motivo,
 * encerra sozinho por inatividade (sem consulta futura). Só metadados; tudo auditado.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class VinculoIT {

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

    @Autowired
    private VinculoService vinculoService;

    /** Quinta-feira da semana que vem; os dois profissionais atendem das 8h às 18h, em salas diferentes. */
    private LocalDate dia;

    private Usuario recepcao;
    private Usuario profissional;
    private Usuario outroProfissional;
    private String sala;
    private String outraSala;
    private String categoria;

    @BeforeEach
    void preparar() {
        dia = LocalDate.now(BAHIA).plusWeeks(1).with(TemporalAdjusters.nextOrSame(DayOfWeek.THURSDAY));
        recepcao = novoUsuario(Perfil.ADMIN);
        profissional = novoUsuario(Perfil.PROFISSIONAL);
        outroProfissional = novoUsuario(Perfil.PROFISSIONAL);
        Usuario master = novoUsuario(Perfil.MASTER);
        sala = criar(master, "/api/v1/consultorios", Map.of("nome", "Sala " + UUID.randomUUID()));
        outraSala = criar(master, "/api/v1/consultorios", Map.of("nome", "Sala " + UUID.randomUUID()));
        categoria = criar(
                master,
                "/api/v1/categorias-procedimento",
                Map.of(
                        "areaAtuacao",
                        "ODONTOLOGIA",
                        "codigo",
                        "VINC_" + System.nanoTime(),
                        "nome",
                        "Vinc " + System.nanoTime()));
        horarioFixo(profissional, sala);
        horarioFixo(outroProfissional, outraSala);
    }

    @Test
    void checkInAbreOVinculoUmaVezEFaltaNaoAbre() {
        String paciente = paciente();
        String primeira = marcar(paciente, profissional, sala, 9);
        String segunda = marcar(paciente, profissional, sala, 10);
        String comOutro = marcar(paciente, outroProfissional, outraSala, 9);

        // antes da chegada não há vínculo (marcar não dá acesso)
        como(recepcao).get(vinculos(paciente)).then().statusCode(200).body("", hasSize(0));
        status(primeira, "PACIENTE_CHEGOU");
        status(segunda, "PACIENTE_CHEGOU");
        // falta não abre vínculo
        status(comOutro, "FALTOU");

        como(recepcao)
                .get(vinculos(paciente))
                .then()
                .statusCode(200)
                .body("", hasSize(1))
                .body("[0].profissionalId", equalTo(profissional.getId().toString()))
                .body("[0].origem", equalTo("CHECKIN"))
                .body("[0].ativo", equalTo(true))
                .body("[0].criadoPorNome", equalTo(recepcao.getNomeCompleto()));
        // o profissional vê só o próprio; outro profissional não vê nada; DEV não acessa
        como(profissional).get(vinculos(paciente)).then().statusCode(200).body("", hasSize(1));
        como(outroProfissional).get(vinculos(paciente)).then().statusCode(200).body("", hasSize(0));
        como(novoUsuario(Perfil.DEV)).get(vinculos(paciente)).then().statusCode(403);
        assertThat(auditorias("VINCULOS_CONSULTADOS", paciente)).isGreaterThanOrEqualTo(3);
    }

    @Test
    void recepcaoCriaTransfereEEncerraComMotivo() {
        String paciente = paciente();
        Map<String, Object> corpo =
                Map.of("profissionalId", profissional.getId().toString(), "motivo", "Início do tratamento");
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("profissionalId", profissional.getId().toString()))
                .post(vinculos(paciente))
                .then()
                .statusCode(400);
        como(profissional)
                .contentType(ContentType.JSON)
                .body(corpo)
                .post(vinculos(paciente))
                .then()
                .statusCode(403);

        String vinculo = como(recepcao)
                .contentType(ContentType.JSON)
                .body(corpo)
                .post(vinculos(paciente))
                .then()
                .statusCode(201)
                .body("origem", equalTo("MANUAL"))
                .body("motivo", equalTo("Início do tratamento"))
                .extract()
                .path("id");
        // um ativo por par
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(corpo)
                .post(vinculos(paciente))
                .then()
                .statusCode(422)
                .body("detail", equalTo("O paciente já tem vínculo ativo com este profissional."));

        // transferir para o mesmo → 422; para outro → encerra este e abre o novo ligado a ele
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(corpo)
                .post("/api/v1/vinculos/" + vinculo + "/transferir")
                .then()
                .statusCode(422);
        String novo = como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("profissionalId", outroProfissional.getId().toString(), "motivo", "Férias da dentista"))
                .post("/api/v1/vinculos/" + vinculo + "/transferir")
                .then()
                .statusCode(201)
                .body("origem", equalTo("TRANSFERENCIA"))
                .body("vinculoAnteriorId", equalTo(vinculo))
                .extract()
                .path("id");
        como(recepcao)
                .get(vinculos(paciente))
                .then()
                .body("find { it.id == '" + vinculo + "' }.ativo", equalTo(false))
                .body(
                        "find { it.id == '" + vinculo + "' }.motivoEncerramento",
                        equalTo("Transferido: Férias da dentista"));

        como(profissional)
                .contentType(ContentType.JSON)
                .body(Map.of("motivo", "x"))
                .post("/api/v1/vinculos/" + novo + "/encerrar")
                .then()
                .statusCode(403);
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("motivo", "Tratamento concluído"))
                .post("/api/v1/vinculos/" + novo + "/encerrar")
                .then()
                .statusCode(200)
                .body("ativo", equalTo(false))
                .body("encerradoPorNome", equalTo(recepcao.getNomeCompleto()));
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("motivo", "De novo"))
                .post("/api/v1/vinculos/" + novo + "/encerrar")
                .then()
                .statusCode(422);

        assertThat(auditorias("VINCULO_CRIADO", vinculo)).isEqualTo(1);
        assertThat(auditorias("VINCULO_TRANSFERIDO", vinculo)).isEqualTo(1);
        assertThat(auditorias("VINCULO_ENCERRADO", novo)).isEqualTo(1);
    }

    @Test
    void encerraSozinhoPorInatividadeSoSemConsultaFutura() {
        // A: vínculo antigo, sem nenhuma consulta → encerra
        String a = vinculoManual(paciente());
        // B: vínculo antigo, mas com consulta marcada (agendada) → fica
        String pacienteB = paciente();
        String b = vinculoManual(pacienteB);
        marcar(pacienteB, profissional, sala, 11);
        // C: vínculo antigo, mas com atendimento recente → fica
        String pacienteC = paciente();
        status(marcar(pacienteC, profissional, sala, 12), "PACIENTE_CHEGOU");
        String c = vinculoAtivo(pacienteC);
        // D: o último atendimento foi há 2 anos e não há nada marcado → encerra
        String pacienteD = paciente();
        String consultaD = marcar(pacienteD, profissional, sala, 13);
        status(consultaD, "PACIENTE_CHEGOU");
        String d = vinculoAtivo(pacienteD);
        jdbc.update(
                "update agendamento set inicio = inicio - interval '2 years', fim = fim - interval '2 years' where id = ?::uuid",
                consultaD);

        for (String v : List.of(a, b, c, d)) {
            jdbc.update(
                    "update vinculo_profissional_paciente set inicio = now() - interval '19 months' where id = ?::uuid",
                    v);
        }
        vinculoService.encerrarInativos(Instant.now());

        assertThat(ativo(a)).isFalse();
        assertThat(ativo(b)).isTrue();
        assertThat(ativo(c)).isTrue();
        assertThat(ativo(d)).isFalse();
        como(recepcao)
                .get(vinculos(pacienteD))
                .then()
                .body("[0].motivoEncerramento", startsWith("Encerrado automaticamente"))
                .body("[0].encerradoPorNome", equalTo(null));
        // auditado sem usuário (tarefa do sistema)
        assertThat(jdbc.queryForObject(
                        "select count(*) from audit_log where acao = 'VINCULO_ENCERRADO' and entidade_id = ? and usuario_id is null",
                        Integer.class,
                        a))
                .isEqualTo(1);
    }

    // --- apoio ---

    private String vinculos(String paciente) {
        return "/api/v1/pacientes/" + paciente + "/vinculos";
    }

    private String vinculoManual(String paciente) {
        return criar(
                recepcao,
                vinculos(paciente),
                Map.of("profissionalId", profissional.getId().toString(), "motivo", "Tratamento"));
    }

    private String vinculoAtivo(String paciente) {
        return como(recepcao).get(vinculos(paciente)).then().extract().path("find { it.ativo }.id");
    }

    private boolean ativo(String vinculo) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "select fim is null from vinculo_profissional_paciente where id = ?::uuid", Boolean.class, vinculo));
    }

    private int auditorias(String acao, String entidadeId) {
        Integer total = jdbc.queryForObject(
                "select count(*) from audit_log where acao = ? and entidade_id = ?", Integer.class, acao, entidadeId);
        return total == null ? 0 : total;
    }

    private String marcar(String paciente, Usuario prof, String consultorio, int hora) {
        return criar(
                recepcao,
                "/api/v1/agendamentos",
                Map.of(
                        "pacienteId",
                        paciente,
                        "profissionalId",
                        prof.getId().toString(),
                        "consultorioId",
                        consultorio,
                        "inicio",
                        dia.atTime(LocalTime.of(hora, 0))
                                .atZone(BAHIA)
                                .toInstant()
                                .toString(),
                        "itens",
                        List.of(Map.of("categoriaId", categoria))));
    }

    private void status(String agendamento, String status) {
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("status", status))
                .post("/api/v1/agendamentos/" + agendamento + "/status")
                .then()
                .statusCode(200);
    }

    private void horarioFixo(Usuario prof, String consultorio) {
        criar(
                recepcao,
                "/api/v1/profissionais/" + prof.getId() + "/horarios-fixos",
                Map.of(
                        "consultorioId",
                        consultorio,
                        "diaSemana",
                        dia.getDayOfWeek().name(),
                        "horaInicio",
                        "08:00",
                        "horaFim",
                        "18:00",
                        "vigenciaInicio",
                        LocalDate.now(BAHIA).toString()));
    }

    private String paciente() {
        return criar(
                recepcao,
                "/api/v1/pacientes",
                Map.of(
                        "nomeCompleto",
                        "Paciente Vinculo " + UUID.randomUUID(),
                        "cpf",
                        CpfsFicticios.gerar(),
                        "dataNascimento",
                        "1990-05-20",
                        "telefone",
                        "77999990000"));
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
                "vinc." + UUID.randomUUID() + "@exemplo.com",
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
