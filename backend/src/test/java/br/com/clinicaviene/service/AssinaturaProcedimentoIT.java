package br.com.clinicaviene.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.clinicaviene.CpfsFicticios;
import br.com.clinicaviene.TestcontainersConfiguration;
import br.com.clinicaviene.dto.AssinaturaRequest;
import br.com.clinicaviene.dto.LinkAssinaturaResponse;
import br.com.clinicaviene.dto.NovoPacienteRequest;
import br.com.clinicaviene.dto.NovoRegistroAtendimentoRequest;
import br.com.clinicaviene.dto.NovoUsuarioDto;
import br.com.clinicaviene.dto.ProntuarioResponse;
import br.com.clinicaviene.dto.ResponsavelLegalDto;
import br.com.clinicaviene.dto.ResumoAssinaturaResponse;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.enums.ConselhoProfissional;
import br.com.clinicaviene.enums.MetodoAssinatura;
import br.com.clinicaviene.enums.Parentesco;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.enums.TipoSignatario;
import br.com.clinicaviene.exceptions.ConflitoException;
import br.com.clinicaviene.exceptions.CpfNaoConfereException;
import br.com.clinicaviene.exceptions.LinkAssinaturaInvalidoException;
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

/** Assinatura do paciente no registro de atendimento, na hora (Fase 6A — D-135, D-136). */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles("test")
class AssinaturaProcedimentoIT {

    private static final String IP = "203.0.113.60";
    private static final String APARELHO = "Tablet do consultório";

    @Autowired
    private AssinaturaProcedimentoService assinaturaService;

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

    @BeforeEach
    void preparar() {
        UsuarioAutenticado master = usuario(Perfil.MASTER);
        configuracaoService.salvar(
                AreaAtuacao.ODONTOLOGIA, ConfiguracaoProntuarioService.EXEMPLOS.get(AreaAtuacao.ODONTOLOGIA), master);
        categoriaService.carregarExemploOdontologia(master);
        recepcao = usuario(Perfil.ADMIN);
        dentista = usuario(Perfil.PROFISSIONAL);
    }

    @Test
    void pacienteAssinaNaHoraEOPdfFicaGuardado() {
        String nome = "Paciente Assina " + UUID.randomUUID();
        UUID paciente = paciente(nome, LocalDate.of(1988, 4, 2), null);
        ProntuarioResponse.Registro r = comProcedimento(paciente);
        assertThat(r.pedeAssinaturaPaciente()).isTrue();
        assertThat(r.assinaturaPaciente()).isNull();

        // só o autor colhe a assinatura; recepção/MASTER/DEV nunca
        UsuarioAutenticado colega = usuario(Perfil.PROFISSIONAL);
        vinculoService.criarManual(paciente, colega.id(), "Segunda opinião", recepcao);
        assertThatThrownBy(() -> assinaturaService.assinarNaHora(r.id(), digitado(nome), true, colega, IP, APARELHO))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> assinaturaService.assinarNaHora(r.id(), digitado(nome), true, recepcao, IP, APARELHO))
                .isInstanceOf(AccessDeniedException.class);
        // declaração obrigatória; nome digitado tem de ser o do paciente
        assertThatThrownBy(() -> assinaturaService.assinarNaHora(r.id(), digitado(nome), false, dentista, IP, APARELHO))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("declaração");
        assertThatThrownBy(() ->
                        assinaturaService.assinarNaHora(r.id(), digitado("Outra Pessoa"), true, dentista, IP, APARELHO))
                .isInstanceOf(RegraNegocioException.class);

        ProntuarioResponse.AssinaturaPaciente a =
                assinaturaService.assinarNaHora(r.id(), digitado(nome), true, dentista, IP, APARELHO);
        assertThat(a.tipoSignatario()).isEqualTo(TipoSignatario.PACIENTE);
        assertThat(a.metodo()).isEqualTo(MetodoAssinatura.NOME_DIGITADO);
        assertThatThrownBy(() -> assinaturaService.assinarNaHora(r.id(), digitado(nome), true, dentista, IP, APARELHO))
                .isInstanceOf(ConflitoException.class);

        // aparece no prontuário (o PDF fica com a recepção para entregar ao paciente — D-139)
        ProntuarioResponse.Registro lido =
                prontuarioService.ler(paciente, dentista).registros().getFirst();
        assertThat(lido.assinaturaPaciente()).isNotNull();
        assertThat(lido.assinaturaPaciente().nomeSignatario()).isEqualTo(nome);
        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM documento WHERE paciente_id = ? AND tipo = 'REGISTRO_PROCEDIMENTO'",
                        Integer.class,
                        paciente))
                .isEqualTo(1);
        assertThat(auditoria("REGISTRO_ASSINADO_PACIENTE", r.id())).isEqualTo(1);
        assertThatThrownBy(
                        () -> jdbc.update("DELETE FROM assinatura_registro_atendimento WHERE registro_id = ?", r.id()))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void menorAssinaPeloResponsavelESemProcedimentoNaoPedeAssinatura() {
        // (menor sem responsável não chega aqui: o pré-cadastro já exige o responsável — LGPD art. 14)
        String mae = "Mãe Responsável " + UUID.randomUUID();
        UUID menor = paciente(
                "Menor Com Mãe " + UUID.randomUUID(),
                LocalDate.now().minusYears(9),
                new ResponsavelLegalDto(mae, CpfsFicticios.gerar(), Parentesco.MAE, "77999991234", null));
        ProntuarioResponse.Registro r2 = comProcedimento(menor);
        ProntuarioResponse.AssinaturaPaciente a =
                assinaturaService.assinarNaHora(r2.id(), digitado(mae), true, dentista, IP, APARELHO);
        assertThat(a.tipoSignatario()).isEqualTo(TipoSignatario.RESPONSAVEL_LEGAL);
        assertThat(a.nomeSignatario()).isEqualTo(mae);

        ProntuarioResponse.Registro soEvolucao = prontuarioService.registrar(
                menor,
                new NovoRegistroAtendimentoRequest(null, null, "Orientação de higiene", null, null, null, null),
                dentista,
                IP,
                APARELHO);
        assertThat(soEvolucao.pedeAssinaturaPaciente()).isFalse();
        assertThatThrownBy(() ->
                        assinaturaService.assinarNaHora(soEvolucao.id(), digitado(mae), true, dentista, IP, APARELHO))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("não tem procedimentos");
    }

    @Test
    void linkParaAssinarDepoisComCpfUsoUnicoECancelaOAnterior() {
        String nome = "Paciente Link " + UUID.randomUUID();
        String cpf = CpfsFicticios.gerar();
        UUID paciente = pacienteService
                .preCadastrar(
                        new NovoPacienteRequest(
                                nome, cpf, LocalDate.of(1979, 3, 3), null, "77999990010", null, null, null, false),
                        recepcao)
                .getId();
        ProntuarioResponse.Registro r = comProcedimento(paciente);

        UsuarioAutenticado colega = usuario(Perfil.PROFISSIONAL);
        vinculoService.criarManual(paciente, colega.id(), "Apoio", recepcao);
        assertThatThrownBy(() -> assinaturaService.criarLink(r.id(), false, colega))
                .isInstanceOf(AccessDeniedException.class);
        // sem e-mail cadastrado: pedir envio por e-mail é recusado (mostra o QR)
        assertThatThrownBy(() -> assinaturaService.criarLink(r.id(), true, dentista))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("QR code");

        String primeiro = token(assinaturaService.criarLink(r.id(), false, dentista));
        LinkAssinaturaResponse segundo = assinaturaService.criarLink(r.id(), false, dentista);
        assertThat(segundo.qrCode()).startsWith("data:image/png;base64,");
        assertThat(segundo.link()).contains("/assinar#");
        String token = token(segundo);
        // gerar outro cancela o anterior
        assertThatThrownBy(() -> assinaturaService.resumo(primeiro, cpf))
                .isInstanceOf(LinkAssinaturaInvalidoException.class);

        assertThatThrownBy(() -> assinaturaService.resumo(token, CpfsFicticios.gerar()))
                .isInstanceOf(CpfNaoConfereException.class);
        ResumoAssinaturaResponse resumo = assinaturaService.resumo(token, cpf);
        assertThat(resumo.signatario()).isEqualTo(nome);
        assertThat(resumo.procedimentos())
                .singleElement()
                .satisfies(p -> assertThat(p.descricao()).isEqualTo("Restauração"));
        assertThat(auditoria("ASSINATURA_LINK_ABERTO", r.id())).isEqualTo(1);

        assertThatThrownBy(() -> assinaturaService.assinarPeloLink(token, cpf, digitado(nome), false, IP, APARELHO))
                .isInstanceOf(RegraNegocioException.class);
        ProntuarioResponse.AssinaturaPaciente a =
                assinaturaService.assinarPeloLink(token, cpf, digitado(nome), true, IP, APARELHO);
        assertThat(a.tipoSignatario()).isEqualTo(TipoSignatario.PACIENTE);
        // uso único; já assinado não gera outro link
        assertThatThrownBy(() -> assinaturaService.resumo(token, cpf))
                .isInstanceOf(LinkAssinaturaInvalidoException.class);
        assertThatThrownBy(() -> assinaturaService.criarLink(r.id(), false, dentista))
                .isInstanceOf(ConflitoException.class);
        String evidencias = jdbc.queryForObject(
                "SELECT a.evidencias FROM assinatura a JOIN assinatura_registro_atendimento ar ON ar.documento_id = a.documento_id"
                        + " WHERE ar.registro_id = ?",
                String.class,
                r.id());
        assertThat(evidencias).isNotNull();
    }

    @Test
    void cincoCpfsErradosBloqueiamOLink() {
        String cpf = CpfsFicticios.gerar();
        UUID paciente = pacienteService
                .preCadastrar(
                        new NovoPacienteRequest(
                                "Paciente Bloqueio " + UUID.randomUUID(),
                                cpf,
                                LocalDate.of(1970, 1, 1),
                                null,
                                "77999990011",
                                null,
                                null,
                                null,
                                false),
                        recepcao)
                .getId();
        String token =
                token(assinaturaService.criarLink(comProcedimento(paciente).id(), false, dentista));
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> assinaturaService.resumo(token, CpfsFicticios.gerar()))
                    .isInstanceOf(CpfNaoConfereException.class);
        }
        assertThatThrownBy(() -> assinaturaService.resumo(token, cpf))
                .isInstanceOf(LinkAssinaturaInvalidoException.class);
    }

    // --- apoio ---

    private static String token(LinkAssinaturaResponse link) {
        return link.link().substring(link.link().indexOf('#') + 1);
    }

    private ProntuarioResponse.Registro comProcedimento(UUID paciente) {
        if (!vinculoService.temVinculoAtivo(paciente, dentista.id())) {
            vinculoService.criarManual(paciente, dentista.id(), "Início", recepcao);
        }
        return prontuarioService.registrar(
                paciente,
                new NovoRegistroAtendimentoRequest(
                        null,
                        null,
                        "Restauração",
                        null,
                        null,
                        List.of(new NovoRegistroAtendimentoRequest.Procedimento(
                                categoria("CLINICA"), "Restauração", "36")),
                        null),
                dentista,
                IP,
                APARELHO);
    }

    private static AssinaturaRequest digitado(String nome) {
        return new AssinaturaRequest(MetodoAssinatura.NOME_DIGITADO, null, nome);
    }

    private UUID paciente(String nome, LocalDate nascimento, ResponsavelLegalDto responsavel) {
        boolean menor = nascimento.isAfter(LocalDate.now().minusYears(18));
        return pacienteService
                .preCadastrar(
                        new NovoPacienteRequest(
                                nome,
                                menor ? null : CpfsFicticios.gerar(),
                                nascimento,
                                null,
                                "77999990009",
                                null,
                                responsavel,
                                null,
                                false),
                        recepcao)
                .getId();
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

    private UsuarioAutenticado usuario(Perfil perfil) {
        boolean prof = perfil == Perfil.PROFISSIONAL;
        NovoUsuarioDto dados = new NovoUsuarioDto(
                "Usuário " + perfil + " " + UUID.randomUUID(),
                CpfsFicticios.gerar(),
                "ap." + UUID.randomUUID() + "@exemplo.com",
                null,
                perfil,
                prof ? AreaAtuacao.ODONTOLOGIA : null,
                prof ? ConselhoProfissional.CRO : null,
                prof ? String.valueOf(System.nanoTime() % 1_000_000_000L) : null,
                prof ? "BA" : null,
                "Senha#Provisoria1");
        Usuario u = usuarioRepository.saveAndFlush(
                new Usuario(dados, cpfHasher.calcular(dados.cpf()), "hash", null, Instant.now()));
        return new UsuarioAutenticado(u.getId(), u.getPerfil());
    }
}
