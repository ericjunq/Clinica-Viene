package br.com.clinicaviene.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.clinicaviene.CpfsFicticios;
import br.com.clinicaviene.RelogioAjustavel;
import br.com.clinicaviene.TestcontainersConfiguration;
import br.com.clinicaviene.dto.AcessoClinicoResponse;
import br.com.clinicaviene.dto.AcessoEmergenciaResponse;
import br.com.clinicaviene.dto.NovoPacienteRequest;
import br.com.clinicaviene.dto.NovoRegistroAtendimentoRequest;
import br.com.clinicaviene.dto.NovoUsuarioDto;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.enums.ConselhoProfissional;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.enums.SituacaoConferencia;
import br.com.clinicaviene.exceptions.ConflitoException;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.UsuarioRepository;
import br.com.clinicaviene.util.CpfHasher;
import java.time.Duration;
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

/** Acesso de emergência ao prontuário (D-007, D-088, D-122). */
@Import({TestcontainersConfiguration.class, RelogioAjustavel.Configuracao.class})
@SpringBootTest
@ActiveProfiles("test")
class AcessoEmergenciaIT {

    private static final String MOTIVO = "Dentista responsável de férias; paciente com dor aguda.";
    private static final String IP = "203.0.113.50";
    private static final String APARELHO = "Navegador de teste";

    @Autowired
    private AcessoProntuarioService acessoService;

    @Autowired
    private ProntuarioService prontuarioService;

    @Autowired
    private FichaAnamneseService fichaAnamneseService;

    @Autowired
    private ConfiguracaoProntuarioService configuracaoService;

    @Autowired
    private VinculoService vinculoService;

    @Autowired
    private PacienteService pacienteService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private CpfHasher cpfHasher;

    @Autowired
    private RelogioAjustavel relogio;

    @Autowired
    private JdbcTemplate jdbc;

    private UsuarioAutenticado master;
    private UsuarioAutenticado recepcao;
    private UsuarioAutenticado dentista;
    private UUID paciente;

    @BeforeEach
    void preparar() {
        master = usuario(Perfil.MASTER, null);
        // odontologia permite emergência; psicologia não (exemplos da D-120)
        for (AreaAtuacao area : List.of(AreaAtuacao.ODONTOLOGIA, AreaAtuacao.PSICOLOGIA)) {
            configuracaoService.salvar(area, ConfiguracaoProntuarioService.EXEMPLOS.get(area), master);
        }
        recepcao = usuario(Perfil.ADMIN, null);
        dentista = usuario(Perfil.PROFISSIONAL, AreaAtuacao.ODONTOLOGIA);
        paciente = pacienteService
                .preCadastrar(
                        new NovoPacienteRequest(
                                "Paciente Emergência " + UUID.randomUUID(),
                                CpfsFicticios.gerar(),
                                LocalDate.of(1975, 8, 1),
                                null,
                                "77999990003",
                                null,
                                null,
                                null,
                                false),
                        recepcao)
                .getId();
    }

    @Test
    void profissionalSemVinculoAbreAcessoTemporarioAuditado() {
        AcessoClinicoResponse antes = acessoService.situacao(paciente, dentista);
        assertThat(antes.vinculado()).isFalse();
        assertThat(antes.emergenciaAte()).isNull();
        assertThat(antes.emergenciaPermitida()).isTrue();
        assertThat(antes.duracaoEmergenciaHoras()).isEqualTo(24);
        assertThatThrownBy(() -> prontuarioService.ler(paciente, dentista)).isInstanceOf(AccessDeniedException.class);

        assertThatThrownBy(() -> acessoService.abrirEmergencia(paciente, "urgente", dentista, IP, APARELHO))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("20 caracteres");
        AcessoEmergenciaResponse acesso = acessoService.abrirEmergencia(paciente, MOTIVO, dentista, IP, APARELHO);
        assertThat(acesso.vigente()).isTrue();
        assertThat(Duration.between(acesso.inicio(), acesso.fim())).isEqualTo(Duration.ofHours(24));
        // pedir de novo devolve o mesmo (não prorroga)
        assertThat(acessoService
                        .abrirEmergencia(paciente, MOTIVO, dentista, IP, APARELHO)
                        .id())
                .isEqualTo(acesso.id());

        // com a emergência: lê ficha e prontuário e registra; cada uso fica na auditoria
        assertThat(fichaAnamneseService.listar(paciente, dentista)).isEmpty();
        prontuarioService.registrar(
                paciente,
                new NovoRegistroAtendimentoRequest(null, "Dor aguda", "Medicado", null, null, null, null),
                dentista,
                IP,
                APARELHO);
        assertThat(prontuarioService.ler(paciente, dentista).registros()).hasSize(1);
        assertThat(auditoria("ACESSO_EMERGENCIA_ABERTO", acesso.id())).isEqualTo(1);
        assertThat(auditoria("ACESSO_EMERGENCIA_USADO", paciente)).isGreaterThanOrEqualTo(3);
        assertThat(acessoService.situacao(paciente, dentista).emergenciaAte()).isEqualTo(acesso.fim());

        // justificativa cifrada; somente inclusão
        String noBanco = jdbc.queryForObject(
                "SELECT justificativa FROM acesso_emergencia WHERE id = ?", String.class, acesso.id());
        assertThat(noBanco).doesNotContain("férias");
        assertThatThrownBy(() -> jdbc.update("UPDATE acesso_emergencia SET fim = now() WHERE id = ?", acesso.id()))
                .isInstanceOf(DataAccessException.class);

        // quem abriu não recebe de volta motivo nem usos
        assertThat(acesso.justificativa()).isNull();
        assertThat(acesso.usos()).isEmpty();

        // o MASTER confere: vê o motivo (administrativo) e o que foi aberto, quando (D-125)
        AcessoEmergenciaResponse visto = acessoService.listarParaMaster(master).stream()
                .filter(a -> a.id().equals(acesso.id()))
                .findFirst()
                .orElseThrow();
        assertThat(visto.vigente()).isTrue();
        assertThat(visto.justificativa()).isEqualTo(MOTIVO);
        assertThat(visto.conferencia()).isNull();
        assertThat(visto.usos())
                .extracting(AcessoEmergenciaResponse.Uso::recurso)
                .contains("Ficha de saúde", "Prontuário");
        assertThatThrownBy(() -> acessoService.listarParaMaster(recepcao)).isInstanceOf(AccessDeniedException.class);

        assertThatThrownBy(() -> acessoService.conferir(acesso.id(), SituacaoConferencia.QUESTIONADO, " ", master))
                .isInstanceOf(RegraNegocioException.class);
        assertThatThrownBy(() -> acessoService.conferir(acesso.id(), SituacaoConferencia.CONFERIDO, null, recepcao))
                .isInstanceOf(AccessDeniedException.class);
        AcessoEmergenciaResponse conferido =
                acessoService.conferir(acesso.id(), SituacaoConferencia.QUESTIONADO, "Confirmar a urgência", master);
        assertThat(conferido.conferencia().situacao()).isEqualTo(SituacaoConferencia.QUESTIONADO);
        assertThat(conferido.conferencia().comentario()).isEqualTo("Confirmar a urgência");
        assertThatThrownBy(() -> acessoService.conferir(acesso.id(), SituacaoConferencia.CONFERIDO, null, master))
                .isInstanceOf(ConflitoException.class);
        assertThat(auditoria("ACESSO_EMERGENCIA_CONFERIDO", acesso.id())).isEqualTo(1);
        assertThatThrownBy(
                        () -> jdbc.update("DELETE FROM conferencia_acesso_emergencia WHERE acesso_id = ?", acesso.id()))
                .isInstanceOf(DataAccessException.class);

        // vence sozinho
        relogio.avancar(Duration.ofHours(25));
        assertThatThrownBy(() -> prontuarioService.ler(paciente, dentista)).isInstanceOf(AccessDeniedException.class);
        assertThat(acessoService.situacao(paciente, dentista).emergenciaAte()).isNull();
    }

    @Test
    void soProfissionalSemVinculoNaAreaQuePermite() {
        for (Perfil semAcesso : List.of(Perfil.ADMIN, Perfil.MASTER, Perfil.DEV)) {
            UsuarioAutenticado outro = usuario(semAcesso, null);
            assertThatThrownBy(() -> acessoService.abrirEmergencia(paciente, MOTIVO, outro, IP, APARELHO))
                    .isInstanceOf(AccessDeniedException.class);
        }
        UsuarioAutenticado psicologa = usuario(Perfil.PROFISSIONAL, AreaAtuacao.PSICOLOGIA);
        assertThat(acessoService.situacao(paciente, psicologa).emergenciaPermitida())
                .isFalse();
        assertThatThrownBy(() -> acessoService.abrirEmergencia(paciente, MOTIVO, psicologa, IP, APARELHO))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("não está liberado");

        vinculoService.criarManual(paciente, dentista.id(), "Início do tratamento", recepcao);
        // quem tem vínculo é avisado quando um colega abre emergência (D-125)
        assertThat(vinculoService.profissionaisComVinculoAtivo(paciente)).containsExactly(dentista.id());
        assertThatThrownBy(() -> acessoService.abrirEmergencia(paciente, MOTIVO, dentista, IP, APARELHO))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("já tem vínculo");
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
                "em." + UUID.randomUUID() + "@exemplo.com",
                null,
                perfil,
                prof ? area : null,
                prof ? ConselhoProfissional.OUTRO : null,
                prof ? String.valueOf(System.nanoTime() % 1_000_000_000L) : null,
                prof ? "BA" : null,
                "Senha#Provisoria1");
        Usuario u = usuarioRepository.saveAndFlush(
                new Usuario(dados, cpfHasher.calcular(dados.cpf()), "hash", null, relogio.instant()));
        return new UsuarioAutenticado(u.getId(), u.getPerfil());
    }
}
