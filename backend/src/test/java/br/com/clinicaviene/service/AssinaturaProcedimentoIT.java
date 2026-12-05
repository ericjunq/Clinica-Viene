package br.com.clinicaviene.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.clinicaviene.CpfsFicticios;
import br.com.clinicaviene.TestcontainersConfiguration;
import br.com.clinicaviene.dto.AssinaturaRequest;
import br.com.clinicaviene.dto.NovoPacienteRequest;
import br.com.clinicaviene.dto.NovoRegistroAtendimentoRequest;
import br.com.clinicaviene.dto.NovoUsuarioDto;
import br.com.clinicaviene.dto.ProntuarioResponse;
import br.com.clinicaviene.dto.ResponsavelLegalDto;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.enums.ConselhoProfissional;
import br.com.clinicaviene.enums.MetodoAssinatura;
import br.com.clinicaviene.enums.Parentesco;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.enums.TipoSignatario;
import br.com.clinicaviene.exceptions.ConflitoException;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.CategoriaProcedimentoRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import br.com.clinicaviene.util.CpfHasher;
import java.nio.charset.StandardCharsets;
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
        assertThatThrownBy(() -> assinaturaService.assinarNaHora(
                        r.id(), digitado("Outra Pessoa"), true, dentista, IP, APARELHO))
                .isInstanceOf(RegraNegocioException.class);

        ProntuarioResponse.AssinaturaPaciente a =
                assinaturaService.assinarNaHora(r.id(), digitado(nome), true, dentista, IP, APARELHO);
        assertThat(a.tipoSignatario()).isEqualTo(TipoSignatario.PACIENTE);
        assertThat(a.metodo()).isEqualTo(MetodoAssinatura.NOME_DIGITADO);
        assertThatThrownBy(() -> assinaturaService.assinarNaHora(r.id(), digitado(nome), true, dentista, IP, APARELHO))
                .isInstanceOf(ConflitoException.class);

        // aparece no prontuário e o PDF baixa (conferido pelo hash)
        ProntuarioResponse.Registro lido = prontuarioService.ler(paciente, dentista).registros().getFirst();
        assertThat(lido.assinaturaPaciente()).isNotNull();
        assertThat(lido.assinaturaPaciente().nomeSignatario()).isEqualTo(nome);
        byte[] pdf = prontuarioService.pdf(r.id(), dentista).conteudo();
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM documento WHERE paciente_id = ? AND tipo = 'REGISTRO_PROCEDIMENTO'",
                        Integer.class, paciente))
                .isEqualTo(1);
        assertThat(auditoria("REGISTRO_ASSINADO_PACIENTE", r.id())).isEqualTo(1);
        assertThat(auditoria("REGISTRO_PDF_BAIXADO", r.id())).isEqualTo(1);
        assertThatThrownBy(() -> jdbc.update(
                        "DELETE FROM assinatura_registro_atendimento WHERE registro_id = ?", r.id()))
                .isInstanceOf(DataAccessException.class);
        // ainda não assinado → sem PDF
        ProntuarioResponse.Registro outro = comProcedimento(paciente);
        assertThatThrownBy(() -> prontuarioService.pdf(outro.id(), dentista)).hasMessageContaining("ainda não assinou");
    }

    @Test
    void menorAssinaPeloResponsavelESemProcedimentoNaoPedeAssinatura() {
        // (menor sem responsável não chega aqui: o pré-cadastro já exige o responsável — LGPD art. 14)
        String mae = "Mãe Responsável " + UUID.randomUUID();
        UUID menor = paciente("Menor Com Mãe " + UUID.randomUUID(), LocalDate.now().minusYears(9),
                new ResponsavelLegalDto(mae, CpfsFicticios.gerar(), Parentesco.MAE, "77999991234", null));
        ProntuarioResponse.Registro r2 = comProcedimento(menor);
        ProntuarioResponse.AssinaturaPaciente a =
                assinaturaService.assinarNaHora(r2.id(), digitado(mae), true, dentista, IP, APARELHO);
        assertThat(a.tipoSignatario()).isEqualTo(TipoSignatario.RESPONSAVEL_LEGAL);
        assertThat(a.nomeSignatario()).isEqualTo(mae);

        ProntuarioResponse.Registro soEvolucao = prontuarioService.registrar(
                menor, new NovoRegistroAtendimentoRequest(null, null, "Orientação de higiene", null, null, null, null),
                dentista, IP, APARELHO);
        assertThat(soEvolucao.pedeAssinaturaPaciente()).isFalse();
        assertThatThrownBy(() -> assinaturaService.assinarNaHora(
                        soEvolucao.id(), digitado(mae), true, dentista, IP, APARELHO))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("não tem procedimentos");
    }

    // --- apoio ---

    private ProntuarioResponse.Registro comProcedimento(UUID paciente) {
        if (!vinculoService.temVinculoAtivo(paciente, dentista.id())) {
            vinculoService.criarManual(paciente, dentista.id(), "Início", recepcao);
        }
        return prontuarioService.registrar(
                paciente,
                new NovoRegistroAtendimentoRequest(
                        null, null, "Restauração", null, null,
                        List.of(new NovoRegistroAtendimentoRequest.Procedimento(categoria("CLINICA"), "Restauração", "36")),
                        null),
                dentista, IP, APARELHO);
    }

    private static AssinaturaRequest digitado(String nome) {
        return new AssinaturaRequest(MetodoAssinatura.NOME_DIGITADO, null, nome);
    }

    private UUID paciente(String nome, LocalDate nascimento, ResponsavelLegalDto responsavel) {
        boolean menor = nascimento.isAfter(LocalDate.now().minusYears(18));
        return pacienteService
                .preCadastrar(
                        new NovoPacienteRequest(
                                nome, menor ? null : CpfsFicticios.gerar(), nascimento, null, "77999990009", null,
                                responsavel, null, false),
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
                "SELECT count(*) FROM audit_log WHERE acao = ? AND entidade_id = ?", Integer.class, acao,
                entidadeId.toString());
        return total == null ? 0 : total;
    }

    private UsuarioAutenticado usuario(Perfil perfil) {
        boolean prof = perfil == Perfil.PROFISSIONAL;
        NovoUsuarioDto dados = new NovoUsuarioDto(
                "Usuário " + perfil + " " + UUID.randomUUID(), CpfsFicticios.gerar(),
                "ap." + UUID.randomUUID() + "@exemplo.com", null, perfil,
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
