package br.com.clinicaviene.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.clinicaviene.CpfsFicticios;
import br.com.clinicaviene.FichasDeTeste;
import br.com.clinicaviene.RelogioAjustavel;
import br.com.clinicaviene.TestcontainersConfiguration;
import br.com.clinicaviene.dto.AssinarFichaRequest;
import br.com.clinicaviene.dto.AssinaturaRequest;
import br.com.clinicaviene.dto.FichaAssinadaResponse;
import br.com.clinicaviene.dto.FichaCadastroRequest;
import br.com.clinicaviene.dto.FichaSaudeResponse;
import br.com.clinicaviene.dto.FichaSaudeResumoResponse;
import br.com.clinicaviene.dto.FormularioCadastroResponse;
import br.com.clinicaviene.dto.NovoPacienteRequest;
import br.com.clinicaviene.dto.NovoUsuarioDto;
import br.com.clinicaviene.dto.PerguntaAnamneseDto;
import br.com.clinicaviene.dto.RespostaAnamneseDto;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.ModeloAnamnese;
import br.com.clinicaviene.entity.TermoVersao;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AlertaFicha;
import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.enums.ConselhoProfissional;
import br.com.clinicaviene.enums.MetodoAssinatura;
import br.com.clinicaviene.enums.ModoConvite;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.enums.TipoPergunta;
import br.com.clinicaviene.enums.TipoTermo;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.UsuarioRepository;
import br.com.clinicaviene.util.CpfHasher;
import br.com.clinicaviene.validation.RespostasAnamneseValidator;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

/**
 * Ficha de saúde lida pelo profissional (D-088, D-118): só com vínculo ativo; ADMIN, MASTER e DEV nunca leem; alertas
 * em destaque; PDF conferido pelo hash; "revisei com o paciente" imutável. Tudo auditado.
 */
@Import({TestcontainersConfiguration.class, RelogioAjustavel.Configuracao.class})
@SpringBootTest
@ActiveProfiles("test")
class FichaSaudeIT {

    private static final String IP = "203.0.113.30";
    private static final String APARELHO = "Navegador de teste";

    @Autowired
    private FichaAnamneseService fichaAnamneseService;

    @Autowired
    private VinculoService vinculoService;

    @Autowired
    private CadastroPublicoService cadastroPublicoService;

    @Autowired
    private ConviteService conviteService;

    @Autowired
    private PacienteService pacienteService;

    @Autowired
    private TermoService termoService;

    @Autowired
    private ModeloAnamneseService modeloAnamneseService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private CpfHasher cpfHasher;

    @Autowired
    private RelogioAjustavel relogio;

    @Autowired
    private JdbcTemplate jdbc;

    private UsuarioAutenticado recepcao;
    private UsuarioAutenticado profissional;

    @BeforeEach
    void preparar() {
        recepcao = usuario(Perfil.ADMIN);
        profissional = usuario(Perfil.PROFISSIONAL);
        UsuarioAutenticado master = usuario(Perfil.MASTER);
        if (termoService.vigente(TipoTermo.POLITICA_PRIVACIDADE).isEmpty()) {
            TermoVersao t = termoService.criarRascunho(TipoTermo.POLITICA_PRIVACIDADE, "Política", "Texto", master);
            termoService.publicar(t.getId(), master);
        }
        if (modeloAnamneseService.vigente(AreaAtuacao.ODONTOLOGIA).isEmpty()) {
            ModeloAnamnese m = modeloAnamneseService.criarRascunho(
                    AreaAtuacao.ODONTOLOGIA,
                    "Ficha de teste",
                    List.of(new PerguntaAnamneseDto(
                            "alergia",
                            "Saúde",
                            "Tem alergia?",
                            TipoPergunta.SIM_NAO_DETALHE,
                            true,
                            null,
                            true,
                            true,
                            null)),
                    master);
            modeloAnamneseService.publicar(m.getId(), master);
        }
    }

    @Test
    void soOProfissionalVinculadoLeAFichaComOsAlertasEmDestaque() {
        UUID paciente = pacienteComFichaAssinada();

        // sem vínculo ninguém lê; recepção, MASTER e DEV nunca leem (D-088)
        assertThatThrownBy(() -> fichaAnamneseService.listar(paciente, profissional))
                .isInstanceOf(AccessDeniedException.class);
        vinculoService.criarManual(paciente, profissional.id(), "Início do tratamento", recepcao);
        for (Perfil semAcesso : List.of(Perfil.ADMIN, Perfil.MASTER, Perfil.DEV)) {
            assertThatThrownBy(() -> fichaAnamneseService.listar(paciente, usuario(semAcesso)))
                    .isInstanceOf(AccessDeniedException.class);
        }
        assertThatThrownBy(() -> fichaAnamneseService.listar(paciente, usuario(Perfil.PROFISSIONAL)))
                .isInstanceOf(AccessDeniedException.class);

        List<FichaSaudeResumoResponse> fichas = fichaAnamneseService.listar(paciente, profissional);
        assertThat(fichas).hasSize(1);
        FichaSaudeResumoResponse resumo = fichas.getFirst();
        assertThat(resumo.maisRecente()).isTrue();
        assertThat(resumo.vencida()).isFalse();
        assertThat(resumo.validadeMeses()).isEqualTo(12);
        assertThat(resumo.quantidadeAlertas()).isGreaterThanOrEqualTo(1);
        assertThat(resumo.ultimaRevisaoEm()).isNull();

        FichaSaudeResponse ficha = fichaAnamneseService.ler(resumo.id(), profissional);
        assertThat(ficha.alertas()).anySatisfy(a -> {
            assertThat(a.alerta()).isTrue();
            assertThat(a.resposta()).isEqualTo("Sim — Dipirona");
        });
        assertThat(ficha.secoes()).isNotEmpty();
        assertThatThrownBy(() -> fichaAnamneseService.ler(resumo.id(), usuario(Perfil.MASTER)))
                .isInstanceOf(AccessDeniedException.class);

        // o profissional não baixa o PDF assinado (traz CPF, endereço e contatos — D-139); vê a idade
        assertThat(resumo.pacienteIdade()).isGreaterThan(30);

        assertThat(auditoria("FICHAS_SAUDE_LISTADAS", paciente)).isEqualTo(1);
        assertThat(auditoria("ANAMNESE_LIDA", resumo.id())).isEqualTo(1);
    }

    @Test
    void revisaoComOPacienteFicaRegistradaSoNaFichaMaisRecente() {
        UUID paciente = pacienteComFichaAssinada();
        vinculoService.criarManual(paciente, profissional.id(), "Início do tratamento", recepcao);
        UUID primeira =
                fichaAnamneseService.listar(paciente, profissional).getFirst().id();

        assertThatThrownBy(() -> fichaAnamneseService.revisar(primeira, null, usuario(Perfil.PROFISSIONAL)))
                .isInstanceOf(AccessDeniedException.class);
        // antes de cirurgia/implante (D-121): sem revisão, alerta
        assertThat(fichaAnamneseService.alertaParaProcedimento(paciente)).isEqualTo(AlertaFicha.FICHA_NAO_REVISADA);
        FichaSaudeResumoResponse revisada = fichaAnamneseService.revisar(primeira, null, profissional);
        assertThat(fichaAnamneseService.alertaParaProcedimento(paciente)).isNull();
        assertThat(revisada.ultimaRevisaoEm()).isNotNull();
        assertThat(fichaAnamneseService.ler(primeira, profissional).revisoes()).hasSize(1);
        assertThat(auditoria("ANAMNESE_REVISADA", primeira)).isEqualTo(1);
        // somente inclusão: o banco recusa alterar
        assertThatThrownBy(() ->
                        jdbc.update("UPDATE revisao_anamnese SET revisada_em = now() WHERE ficha_id = ?", primeira))
                .isInstanceOf(DataAccessException.class);

        // o paciente assina uma ficha nova: a anterior vira histórico e não se revisa mais
        assinarFicha(paciente);
        List<FichaSaudeResumoResponse> fichas = fichaAnamneseService.listar(paciente, profissional);
        assertThat(fichas).hasSize(2);
        assertThat(fichas.getFirst().maisRecente()).isTrue();
        assertThat(fichas.get(1).id()).isEqualTo(primeira);
        assertThat(fichas.get(1).maisRecente()).isFalse();
        assertThatThrownBy(() -> fichaAnamneseService.revisar(primeira, null, profissional))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("mais recente");
        // ficha nova ainda não revisada; depois de vencida, o alerta muda
        assertThat(fichaAnamneseService.alertaParaProcedimento(paciente)).isEqualTo(AlertaFicha.FICHA_NAO_REVISADA);
        fichaAnamneseService.revisar(fichas.getFirst().id(), null, profissional);
        relogio.avancar(Duration.ofDays(400));
        assertThat(fichaAnamneseService.alertaParaProcedimento(paciente)).isEqualTo(AlertaFicha.FICHA_VENCIDA);
        assertThat(fichaAnamneseService.alertaParaProcedimento(UUID.randomUUID()))
                .isEqualTo(AlertaFicha.SEM_FICHA);
    }

    // --- apoio ---

    private UUID pacienteComFichaAssinada() {
        UUID paciente = pacienteService
                .preCadastrar(
                        new NovoPacienteRequest(
                                "Paciente Ficha " + UUID.randomUUID(),
                                CpfsFicticios.gerar(),
                                LocalDate.of(1985, 3, 10),
                                null,
                                "77999990000",
                                null,
                                null,
                                null,
                                false),
                        recepcao)
                .getId();
        assinarFicha(paciente);
        return paciente;
    }

    /** Ficha pelo quiosque, com a primeira pergunta de alerta clínico respondida "Sim — Dipirona". */
    private FichaAssinadaResponse assinarFicha(UUID paciente) {
        String link = conviteService
                .criar(paciente, ModoConvite.QUIOSQUE, AreaAtuacao.ODONTOLOGIA, false, true, recepcao)
                .link();
        String convite = link.substring(link.lastIndexOf('#') + 1);
        String sessao =
                cadastroPublicoService.iniciarQuiosque(convite, IP, APARELHO).token();
        FormularioCadastroResponse formulario = cadastroPublicoService.formulario(convite, sessao);
        FichaCadastroRequest base = FichasDeTeste.completa(formulario, null);
        Map<String, RespostaAnamneseDto> respostas = new HashMap<>(base.respostas());
        PerguntaAnamneseDto alerta = formulario.anamnese().perguntas().stream()
                .filter(p -> p.ehAlertaClinico()
                        && (p.tipo() == TipoPergunta.SIM_NAO || p.tipo() == TipoPergunta.SIM_NAO_DETALHE))
                .findFirst()
                .orElseThrow();
        respostas.put(alerta.codigo(), new RespostaAnamneseDto(RespostasAnamneseValidator.SIM, null, "Dipirona"));
        FichaCadastroRequest ficha =
                new FichaCadastroRequest(base.dados(), base.modeloAnamneseId(), respostas, base.termos(), null, null);
        return cadastroPublicoService.assinar(
                convite,
                sessao,
                new AssinarFichaRequest(
                        ficha,
                        new AssinaturaRequest(
                                MetodoAssinatura.NOME_DIGITADO,
                                null,
                                formulario.dados().nomeCompleto()),
                        true),
                IP,
                APARELHO);
    }

    private int auditoria(String acao, UUID entidadeId) {
        Integer total = jdbc.queryForObject(
                "SELECT count(*) FROM audit_log WHERE acao = ? AND entidade_id = ?",
                Integer.class,
                acao,
                entidadeId.toString());
        return total == null ? 0 : total;
    }

    private UsuarioAutenticado usuario(Perfil perfil) {
        boolean prof = perfil == Perfil.PROFISSIONAL;
        NovoUsuarioDto dados = new NovoUsuarioDto(
                "Usuário " + perfil + " " + UUID.randomUUID(),
                CpfsFicticios.gerar(),
                "fs." + UUID.randomUUID() + "@exemplo.com",
                null,
                perfil,
                prof ? AreaAtuacao.ODONTOLOGIA : null,
                prof ? ConselhoProfissional.CRO : null,
                prof ? String.valueOf(System.nanoTime() % 1_000_000_000L) : null,
                prof ? "BA" : null,
                "Senha#Provisoria1");
        Usuario u = usuarioRepository.saveAndFlush(
                new Usuario(dados, cpfHasher.calcular(dados.cpf()), "hash", null, relogio.instant()));
        return new UsuarioAutenticado(u.getId(), u.getPerfil());
    }
}
