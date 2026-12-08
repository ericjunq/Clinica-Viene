package br.com.clinicaviene.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.clinicaviene.CpfsFicticios;
import br.com.clinicaviene.TestcontainersConfiguration;
import br.com.clinicaviene.dto.CamposProntuario;
import br.com.clinicaviene.dto.NovoPacienteRequest;
import br.com.clinicaviene.dto.NovoRegistroAtendimentoRequest;
import br.com.clinicaviene.dto.NovoUsuarioDto;
import br.com.clinicaviene.dto.ProntuarioResponse;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AlertaFicha;
import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.enums.ConselhoProfissional;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.exceptions.ConflitoException;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.CategoriaProcedimentoRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import br.com.clinicaviene.util.CpfHasher;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;

/** Prontuário: registro de atendimento e adendo (D-121) — acesso, campos da área, alerta da ficha, imutabilidade. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles("test")
class ProntuarioIT {

    private static final java.util.concurrent.atomic.AtomicInteger HORAS =
            new java.util.concurrent.atomic.AtomicInteger();
    private static final String IP = "203.0.113.40";
    private static final String APARELHO = "Navegador de teste";

    @Autowired
    private ProntuarioService prontuarioService;

    @Autowired
    private ConfiguracaoProntuarioService configuracaoService;

    @Autowired
    private CategoriaProcedimentoService categoriaService;

    @Autowired
    private CategoriaProcedimentoRepository categoriaRepository;

    @Autowired
    private VinculoService vinculoService;

    @Autowired
    private PacienteService pacienteService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private CpfHasher cpfHasher;

    @Autowired
    private JdbcTemplate jdbc;

    private UsuarioAutenticado recepcao;
    private UsuarioAutenticado dentista;
    private UUID paciente;

    @BeforeEach
    void preparar() {
        UsuarioAutenticado master = usuario(Perfil.MASTER, null);
        // odontologia com o exemplo (queixa, evolução, conduta, procedimentos com dente/região; sem encaminhamento)
        configuracaoService.salvar(
                AreaAtuacao.ODONTOLOGIA, ConfiguracaoProntuarioService.EXEMPLOS.get(AreaAtuacao.ODONTOLOGIA), master);
        categoriaService.carregarExemploOdontologia(master);
        recepcao = usuario(Perfil.ADMIN, null);
        dentista = usuario(Perfil.PROFISSIONAL, AreaAtuacao.ODONTOLOGIA);
        paciente = pacienteService
                .preCadastrar(
                        new NovoPacienteRequest(
                                "Paciente Prontuário " + UUID.randomUUID(),
                                CpfsFicticios.gerar(),
                                LocalDate.of(1990, 5, 20),
                                null,
                                "77999990001",
                                null,
                                null,
                                null,
                                false),
                        recepcao)
                .getId();
    }

    @Test
    void soOProfissionalVinculadoLeERegistra() {
        assertThatThrownBy(() -> prontuarioService.ler(paciente, dentista)).isInstanceOf(AccessDeniedException.class);
        vinculoService.criarManual(paciente, dentista.id(), "Início do tratamento", recepcao);
        for (Perfil semAcesso : List.of(Perfil.ADMIN, Perfil.MASTER, Perfil.DEV)) {
            UsuarioAutenticado outro = usuario(semAcesso, null);
            assertThatThrownBy(() -> prontuarioService.ler(paciente, outro)).isInstanceOf(AccessDeniedException.class);
            assertThatThrownBy(() -> prontuarioService.registrar(paciente, evolucao("x"), outro, IP, APARELHO))
                    .isInstanceOf(AccessDeniedException.class);
        }

        ProntuarioResponse vazio = prontuarioService.ler(paciente, dentista);
        assertThat(vazio.registros()).isEmpty();
        assertThat(vazio.alertaFicha()).isEqualTo(AlertaFicha.SEM_FICHA);
        assertThat(vazio.configuracao().campos().procedimentos()).isTrue();

        ProntuarioResponse.Registro r = prontuarioService.registrar(
                paciente,
                new NovoRegistroAtendimentoRequest(
                        null,
                        "Dor ao mastigar",
                        "Restauração realizada",
                        "Retorno em 6 meses",
                        null,
                        List.of(new NovoRegistroAtendimentoRequest.Procedimento(
                                categoria("CLINICA"), "Restauração", "36")),
                        null),
                dentista,
                IP,
                APARELHO);
        assertThat(r.integro()).isTrue();
        assertThat(r.meu()).isTrue();
        assertThat(r.alertaFicha()).isNull(); // não é cirurgia/implante
        assertThat(r.conteudo().procedimentos().getFirst().categoriaCodigo()).isEqualTo("CLINICA");
        assertThat(r.conteudo().campos().denteRegiao()).isTrue();

        ProntuarioResponse lido = prontuarioService.ler(paciente, dentista);
        assertThat(lido.registros()).hasSize(1);
        assertThat(lido.registros().getFirst().conteudo().evolucao()).isEqualTo("Restauração realizada");
        assertThat(lido.registros().getFirst().integro()).isTrue();
        assertThat(auditoria("PRONTUARIO_LIDO", paciente)).isEqualTo(2);
        assertThat(auditoria("REGISTRO_ATENDIMENTO_CRIADO", r.id())).isEqualTo(1);

        // cifrado no banco; somente inclusão
        String noBanco =
                jdbc.queryForObject("SELECT conteudo FROM registro_atendimento WHERE id = ?", String.class, r.id());
        assertThat(noBanco).doesNotContain("Restauração");
        assertThatThrownBy(() -> jdbc.update("UPDATE registro_atendimento SET ip = 'x' WHERE id = ?", r.id()))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM prontuario WHERE paciente_id = ?", paciente))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void soOsCamposDaAreaECategoriaDaArea() {
        vinculoService.criarManual(paciente, dentista.id(), "Início", recepcao);
        // encaminhamento está desligado na odontologia (exemplo)
        assertThatThrownBy(() -> prontuarioService.registrar(
                        paciente,
                        new NovoRegistroAtendimentoRequest(null, null, "ok", null, "Psicologia", null, null),
                        dentista,
                        IP,
                        APARELHO))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Encaminhamento");
        assertThatThrownBy(() -> prontuarioService.registrar(
                        paciente,
                        new NovoRegistroAtendimentoRequest(null, " ", null, null, null, List.of(), null),
                        dentista,
                        IP,
                        APARELHO))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Preencha");
        assertThatThrownBy(() -> prontuarioService.registrar(
                        paciente,
                        new NovoRegistroAtendimentoRequest(
                                null,
                                null,
                                null,
                                null,
                                null,
                                List.of(new NovoRegistroAtendimentoRequest.Procedimento(UUID.randomUUID(), "x", null)),
                                null),
                        dentista,
                        IP,
                        APARELHO))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Categoria");
        assertThatThrownBy(() -> prontuarioService.registrar(
                        paciente,
                        new NovoRegistroAtendimentoRequest(UUID.randomUUID(), null, "ok", null, null, null, null),
                        dentista,
                        IP,
                        APARELHO))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Consulta");
    }

    @Test
    void cirurgiaComFichaPendentePedeCienciaQueFicaNoRegistro() {
        vinculoService.criarManual(paciente, dentista.id(), "Início", recepcao);
        List<NovoRegistroAtendimentoRequest.Procedimento> implante = List.of(
                new NovoRegistroAtendimentoRequest.Procedimento(categoria("IMPLANTE"), "Implante unitário", "46"));
        assertThatThrownBy(() -> prontuarioService.registrar(
                        paciente,
                        new NovoRegistroAtendimentoRequest(null, null, "ok", null, null, implante, false),
                        dentista,
                        IP,
                        APARELHO))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("não tem ficha de saúde")
                .hasMessageContaining("ciente");
        ProntuarioResponse.Registro r = prontuarioService.registrar(
                paciente,
                new NovoRegistroAtendimentoRequest(null, null, "ok", null, null, implante, true),
                dentista,
                IP,
                APARELHO);
        assertThat(r.alertaFicha()).isEqualTo(AlertaFicha.SEM_FICHA);
    }

    @Test
    void adendoSoDoAutorEOutraAreaVeSoQueHouveAtendimento() {
        vinculoService.criarManual(paciente, dentista.id(), "Início", recepcao);
        ProntuarioResponse.Registro r =
                prontuarioService.registrar(paciente, evolucao("Profilaxia"), dentista, IP, APARELHO);

        UsuarioAutenticado colega = usuario(Perfil.PROFISSIONAL, AreaAtuacao.ODONTOLOGIA);
        vinculoService.criarManual(paciente, colega.id(), "Segunda opinião", recepcao);
        assertThatThrownBy(() -> prontuarioService.adicionarAdendo(r.id(), "Correção", colega, IP, APARELHO))
                .isInstanceOf(AccessDeniedException.class);
        // colega da mesma área lê o conteúdo
        assertThat(prontuarioService
                        .ler(paciente, colega)
                        .registros()
                        .getFirst()
                        .conteudo()
                        .evolucao())
                .isEqualTo("Profilaxia");

        ProntuarioResponse.Adendo a =
                prontuarioService.adicionarAdendo(r.id(), "  Faltou: flúor tópico.  ", dentista, IP, APARELHO);
        assertThat(a.texto()).isEqualTo("Faltou: flúor tópico.");
        assertThat(a.integro()).isTrue();
        assertThat(prontuarioService
                        .ler(paciente, dentista)
                        .registros()
                        .getFirst()
                        .adendos())
                .singleElement()
                .satisfies(x -> assertThat(x.texto()).isEqualTo("Faltou: flúor tópico."));
        assertThat(auditoria("ADENDO_REGISTRO_CRIADO", r.id())).isEqualTo(1);

        // fonoaudióloga vinculada: vê que houve atendimento da odontologia, sem o conteúdo
        UsuarioAutenticado fono = usuario(Perfil.PROFISSIONAL, AreaAtuacao.FONOAUDIOLOGIA);
        vinculoService.criarManual(paciente, fono.id(), "Avaliação", recepcao);
        ProntuarioResponse.Registro visto =
                prontuarioService.ler(paciente, fono).registros().getFirst();
        assertThat(visto.restrito()).isTrue();
        assertThat(visto.conteudo()).isNull();
        assertThat(visto.adendos()).isEmpty();
        assertThat(visto.area()).isEqualTo(AreaAtuacao.ODONTOLOGIA);
        // área não configurada: vale o padrão (só evolução)
        assertThat(prontuarioService.ler(paciente, fono).configuracao().campos())
                .isIn(
                        CamposProntuario.PADRAO,
                        configuracaoService.vigente(AreaAtuacao.FONOAUDIOLOGIA).campos());
    }

    @Test
    void registroDaConsultaSoDepoisDaChegadaEUmPorConsulta() {
        vinculoService.criarManual(paciente, dentista.id(), "Início", recepcao);
        Instant chegada = Instant.parse("2026-11-10T12:05:00Z");
        UUID marcada = agendamento("AGENDADO", null);
        UUID atendida = agendamento("PACIENTE_CHEGOU", chegada);

        assertThatThrownBy(() -> prontuarioService.registrar(
                        paciente,
                        new NovoRegistroAtendimentoRequest(marcada, null, "ok", null, null, null, null),
                        dentista,
                        IP,
                        APARELHO))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("chegada");
        // consulta de outro profissional não serve
        UsuarioAutenticado colega = usuario(Perfil.PROFISSIONAL, AreaAtuacao.ODONTOLOGIA);
        vinculoService.criarManual(paciente, colega.id(), "Início", recepcao);
        assertThatThrownBy(() -> prontuarioService.registrar(
                        paciente,
                        new NovoRegistroAtendimentoRequest(atendida, null, "ok", null, null, null, null),
                        colega,
                        IP,
                        APARELHO))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Consulta não encontrada");

        ProntuarioResponse.Registro r = prontuarioService.registrar(
                paciente,
                new NovoRegistroAtendimentoRequest(atendida, null, "ok", null, null, null, null),
                dentista,
                IP,
                APARELHO);
        assertThat(r.atendidoEm()).isEqualTo(chegada);
        assertThat(r.agendamentoId()).isEqualTo(atendida);
        assertThatThrownBy(() -> prontuarioService.registrar(
                        paciente,
                        new NovoRegistroAtendimentoRequest(atendida, null, "de novo", null, null, null, null),
                        dentista,
                        IP,
                        APARELHO))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("adendo");
    }

    // --- apoio ---

    private static NovoRegistroAtendimentoRequest evolucao(String texto) {
        return new NovoRegistroAtendimentoRequest(null, null, texto, null, null, null, null);
    }

    /** Consulta do dentista com o paciente (dado fictício direto no banco, só para o teste). */
    private UUID agendamento(String status, Instant chegada) {
        UUID consultorio = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO consultorio (id, nome, ativo, criado_em, atualizado_em) VALUES (?, ?, true, now(), now())",
                consultorio,
                "Sala " + consultorio);
        UUID id = UUID.randomUUID();
        Instant inicio = Instant.parse("2026-11-10T12:00:00Z").plusSeconds(3600L * HORAS.getAndIncrement());
        jdbc.update(
                "INSERT INTO agendamento (id, paciente_id, profissional_id, consultorio_id, inicio, fim, status, chegada_em,"
                        + " criado_por, criado_em, atualizado_em, versao) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, now(), now(), 0)",
                id,
                paciente,
                dentista.id(),
                consultorio,
                java.sql.Timestamp.from(inicio),
                java.sql.Timestamp.from(inicio.plusSeconds(1800)),
                status,
                chegada == null ? null : java.sql.Timestamp.from(chegada),
                recepcao.id());
        return id;
    }

    private UUID categoria(String codigo) {
        return categoriaRepository.findAllByAreaAtuacaoOrderByNomeAsc(AreaAtuacao.ODONTOLOGIA).stream()
                .filter(c -> c.getCodigo().equals(codigo))
                .findFirst()
                .orElseThrow()
                .getId();
    }

    private int auditoria(String acao, UUID entidadeId) {
        Integer total = jdbc.queryForObject(
                "SELECT count(*) FROM audit_log WHERE acao = ? AND entidade_id = ?",
                Integer.class,
                acao,
                entidadeId.toString());
        return total == null ? 0 : total;
    }

    private UsuarioAutenticado usuario(Perfil perfil, AreaAtuacao area) {
        boolean prof = perfil == Perfil.PROFISSIONAL;
        NovoUsuarioDto dados = new NovoUsuarioDto(
                "Usuário " + perfil + " " + UUID.randomUUID(),
                CpfsFicticios.gerar(),
                "pr." + UUID.randomUUID() + "@exemplo.com",
                null,
                perfil,
                prof ? area : null,
                prof ? ConselhoProfissional.OUTRO : null,
                prof ? String.valueOf(System.nanoTime() % 1_000_000_000L) : null,
                prof ? "BA" : null,
                "Senha#Provisoria1");
        Usuario u = usuarioRepository.saveAndFlush(
                new Usuario(dados, cpfHasher.calcular(dados.cpf()), "hash", null, Instant.now()));
        return new UsuarioAutenticado(u.getId(), u.getPerfil());
    }
}
