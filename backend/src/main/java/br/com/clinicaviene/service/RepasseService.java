package br.com.clinicaviene.service;

import br.com.clinicaviene.config.AgendaProperties;
import br.com.clinicaviene.dto.DocumentoBaixadoDto;
import br.com.clinicaviene.dto.RegistroAuditoria;
import br.com.clinicaviene.dto.RepassesResponse;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.AcertoRepasse;
import br.com.clinicaviene.entity.CategoriaProcedimento;
import br.com.clinicaviene.entity.ConfiguracaoRepasse;
import br.com.clinicaviene.entity.ItemOrcamento;
import br.com.clinicaviene.entity.Orcamento;
import br.com.clinicaviene.entity.Paciente;
import br.com.clinicaviene.entity.Pagamento;
import br.com.clinicaviene.entity.Repasse;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AcaoAuditoria;
import br.com.clinicaviene.enums.MomentoRepasse;
import br.com.clinicaviene.enums.MomentoRepasseCarne;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.enums.SituacaoRepasse;
import br.com.clinicaviene.exceptions.RecursoNaoEncontradoException;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.AcertoRepasseRepository;
import br.com.clinicaviene.repository.CategoriaProcedimentoRepository;
import br.com.clinicaviene.repository.OrcamentoRepository;
import br.com.clinicaviene.repository.PacienteRepository;
import br.com.clinicaviene.repository.PagamentoRepository;
import br.com.clinicaviene.repository.RepasseRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Repasse ao profissional (CONTEXTO §8.1/§8.6, D-012, D-126, D-131). Gerado por pagamento e item do orçamento: valor
 * cheio do procedimento × % vigente da categoria × fração do orçamento que o pagamento cobre. PIX/dinheiro/cartão
 * liberam na hora; boleto/carnê conforme a configuração ({@link MomentoRepasseCarne} — Q-018). Pagamento cancelado ou
 * estornado cancela o repasse. O MASTER vê e faz o acerto (paga ao profissional tudo o que está liberado).
 */
@Service
@RequiredArgsConstructor
public class RepasseService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);
    private static final String ENTIDADE = "Repasse";
    static final String TEMPLATE_RECIBO = "documentos/recibo-acerto";
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");
    private static final DateTimeFormatter DATA_ARQUIVO = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final RepasseRepository repasseRepository;
    private final AcertoRepasseRepository acertoRepository;
    private final PagamentoRepository pagamentoRepository;
    private final OrcamentoRepository orcamentoRepository;
    private final PacienteRepository pacienteRepository;
    private final CategoriaProcedimentoRepository categoriaRepository;
    private final UsuarioRepository usuarioRepository;
    private final ConfiguracaoFinanceiraService configuracaoFinanceira;
    private final AuditoriaService auditoriaService;
    private final DocumentoPdfService documentoPdfService;
    private final AgendaProperties agenda;
    private final Clock clock;

    // --- ciclo do pagamento (chamado pelo PagamentoService, na mesma transação) ---

    /** Um repasse por item do orçamento, com o % vigente hoje (snapshot). */
    void gerar(Orcamento o, Pagamento p, Instant agora) {
        MomentoRepasse momento = !p.temParcelas()
                ? MomentoRepasse.IMEDIATO
                : configuracaoFinanceira.geralVigente().momentoRepasseCarne() == MomentoRepasseCarne.NA_CONTRATACAO
                        ? MomentoRepasse.NA_CONTRATACAO
                        : MomentoRepasse.CONFORME_PAGAMENTO;
        LocalDate hoje = hoje();
        BigDecimal total = o.totalFinal();
        for (ItemOrcamento item : o.getItens()) {
            BigDecimal percentual = configuracaoFinanceira
                    .repasseVigente(item.getCategoriaId(), hoje)
                    .map(ConfiguracaoRepasse::getPercentualProfissional)
                    .orElse(null);
            repasseRepository.save(new Repasse(
                    p.getId(),
                    item.getId(),
                    item.getProfissionalId(),
                    item.getValorProcedimento(),
                    percentual,
                    p.getBase(),
                    total,
                    momento,
                    agora));
        }
    }

    void acompanharRecebimento(Pagamento p, Instant agora) {
        repasseRepository
                .findByPagamentoId(p.getId())
                .forEach(r -> r.acompanharRecebimento(p.getValorRecebido(), p.getValorCobrado(), agora));
    }

    void cancelar(Pagamento p, Instant agora) {
        repasseRepository.findByPagamentoId(p.getId()).forEach(r -> r.cancelar(agora));
    }

    // --- consulta e acerto (MASTER) ---

    @Transactional
    public List<RepassesResponse.Resumo> porProfissional(UsuarioAutenticado ator) {
        exigirMaster(ator);
        auditoriaService.registrar(RegistroAuditoria.de(ator.id(), AcaoAuditoria.REPASSES_CONSULTADOS));
        return resumos(repasseRepository.findAllByOrderByCriadoEmAsc());
    }

    /** Resumo por profissional (também usado no relatório). */
    List<RepassesResponse.Resumo> resumos(Collection<Repasse> repasses) {
        Map<UUID, List<Repasse>> porProfissional = repasses.stream()
                .collect(Collectors.groupingBy(Repasse::getProfissionalId, LinkedHashMap::new, Collectors.toList()));
        Map<UUID, String> nomes = nomes(porProfissional.keySet());
        return porProfissional.entrySet().stream()
                .map(e -> resumo(e.getKey(), nomes.get(e.getKey()), e.getValue()))
                .sorted(Comparator.comparing(
                        RepassesResponse.Resumo::profissionalNome, Comparator.nullsLast(String::compareToIgnoreCase)))
                .toList();
    }

    @Transactional
    public RepassesResponse.DoProfissional doProfissional(UUID profissionalId, UsuarioAutenticado ator) {
        exigirMaster(ator);
        Usuario profissional = usuarioRepository
                .findById(profissionalId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Profissional não encontrado."));
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.REPASSES_CONSULTADOS, "Usuario", profissionalId));
        return detalhe(profissional);
    }

    /** Paga ao profissional tudo o que está liberado (já descontado o crédito de estornos). */
    @Transactional
    public RepassesResponse.DoProfissional acertar(UUID profissionalId, String observacao, UsuarioAutenticado ator) {
        exigirMaster(ator);
        // trava o profissional: dois acertos ao mesmo tempo não pagam em dobro
        Usuario profissional = usuarioRepository
                .travar(profissionalId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Profissional não encontrado."));
        List<Repasse> repasses = repasseRepository.findByProfissionalIdOrderByCriadoEmAsc(profissionalId);
        BigDecimal aPagar = soma(repasses, Repasse::saldo);
        if (aPagar.signum() <= 0) {
            throw new RegraNegocioException("Não há valor liberado a pagar para este profissional.");
        }
        Instant agora = agora();
        repasses.stream().filter(r -> r.saldo().signum() != 0).forEach(r -> r.acertar(agora));
        String obs = observacao == null || observacao.isBlank() ? null : observacao.trim();
        AcertoRepasse a = acertoRepository.save(new AcertoRepasse(profissionalId, aPagar, obs, ator.id(), agora));
        auditoriaService.registrar(new RegistroAuditoria(
                ator.id(),
                AcaoAuditoria.ACERTO_REPASSE_REGISTRADO,
                ENTIDADE,
                a.getId().toString(),
                "profissional " + profissionalId + ", valor " + aPagar));
        return detalhe(profissional);
    }

    // --- profissional: os próprios repasses (D-142) ---

    /** O profissional vê os próprios repasses e acertos — nunca os de outro (D-142). */
    @Transactional
    public RepassesResponse.DoProfissional meus(UsuarioAutenticado ator) {
        if (!ator.eh(Perfil.PROFISSIONAL)) {
            throw new AccessDeniedException("Só o profissional vê os próprios repasses");
        }
        Usuario profissional = usuarioRepository
                .findById(ator.id())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Profissional não encontrado."));
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.REPASSES_CONSULTADOS, "Usuario", ator.id()));
        return detalhe(profissional);
    }

    /**
     * Recibo do acerto em PDF (D-142): o MASTER, ou o profissional que recebeu. Gerado na hora a partir do acerto, que é
     * somente inclusão — o mesmo acerto sempre dá o mesmo recibo. Sem nomes de pacientes (só o que foi pago).
     */
    @Transactional
    public DocumentoBaixadoDto recibo(UUID acertoId, UsuarioAutenticado ator) {
        AcertoRepasse a = acertoRepository
                .findById(acertoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Acerto não encontrado."));
        boolean proprio = ator.eh(Perfil.PROFISSIONAL) && a.getProfissionalId().equals(ator.id());
        if (!ator.eh(Perfil.MASTER) && !proprio) {
            throw new AccessDeniedException("Sem permissão para o recibo deste acerto");
        }
        Usuario profissional = usuarioRepository.findById(a.getProfissionalId()).orElseThrow();
        String registradoPor = usuarioRepository
                .findById(a.getRegistradoPor())
                .map(Usuario::getNomeCompleto)
                .orElse("");
        ZoneId fuso = agenda.fuso();
        Map<String, Object> m = new HashMap<>();
        m.put("acertoId", a.getId().toString());
        m.put("profissionalNome", profissional.getNomeCompleto());
        m.put(
                "profissionalRegistro",
                profissional.getConselho() == null
                        ? ""
                        : profissional.getConselho().name() + " " + profissional.getNumeroRegistro() + "/"
                                + profissional.getUfRegistro());
        m.put("valor", reais(a.getValor()));
        m.put("registradoEm", DATA_HORA.format(a.getRegistradoEm().atZone(fuso)) + " (UTC-3)");
        m.put("registradoPor", registradoPor);
        m.put("observacao", a.getObservacao());
        m.put("emitidoEm", DATA_HORA.format(agora().atZone(fuso)) + " (UTC-3)");
        byte[] pdf = documentoPdfService.gerar(TEMPLATE_RECIBO, m);
        auditoriaService.registrar(new RegistroAuditoria(
                ator.id(),
                AcaoAuditoria.ACERTO_RECIBO_EMITIDO,
                ENTIDADE,
                a.getId().toString(),
                "profissional " + a.getProfissionalId()));
        return new DocumentoBaixadoDto(
                "recibo-repasse-" + DATA_ARQUIVO.format(a.getRegistradoEm().atZone(fuso)) + ".pdf", pdf);
    }

    /** "R$ 1.234,56". */
    static String reais(BigDecimal valor) {
        NumberFormat formato = NumberFormat.getNumberInstance(Locale.of("pt", "BR"));
        formato.setMinimumFractionDigits(2);
        formato.setMaximumFractionDigits(2);
        return "R$ " + formato.format(valor);
    }

    // --- apoio ---

    private RepassesResponse.DoProfissional detalhe(Usuario profissional) {
        List<Repasse> repasses = repasseRepository.findByProfissionalIdOrderByCriadoEmAsc(profissional.getId());
        Map<UUID, Pagamento> pagamentos =
                pagamentoRepository
                        .findAllById(
                                repasses.stream().map(Repasse::getPagamentoId).collect(Collectors.toSet()))
                        .stream()
                        .collect(Collectors.toMap(Pagamento::getId, Function.identity()));
        Map<UUID, Orcamento> orcamentos = orcamentoRepository
                .findAllById(pagamentos.values().stream()
                        .map(Pagamento::getOrcamentoId)
                        .collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(Orcamento::getId, Function.identity()));
        Map<UUID, ItemOrcamento> itens = new HashMap<>();
        orcamentos.values().forEach(o -> o.getItens().forEach(i -> itens.put(i.getId(), i)));
        Map<UUID, String> pacientes = pacienteRepository
                .findAllById(orcamentos.values().stream()
                        .map(Orcamento::getPacienteId)
                        .collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(Paciente::getId, Paciente::getNomeCompleto));
        Map<UUID, String> categorias = categoriaRepository
                .findAllById(itens.values().stream()
                        .map(ItemOrcamento::getCategoriaId)
                        .collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(CategoriaProcedimento::getId, CategoriaProcedimento::getNome));
        List<RepassesResponse.Item> lista = repasses.stream()
                .map(r -> {
                    Pagamento p = pagamentos.get(r.getPagamentoId());
                    Orcamento o = orcamentos.get(p.getOrcamentoId());
                    ItemOrcamento i = itens.get(r.getItemOrcamentoId());
                    return new RepassesResponse.Item(
                            r.getId(),
                            o.getId(),
                            pacientes.get(o.getPacienteId()),
                            i == null ? null : categorias.get(i.getCategoriaId()),
                            i == null ? null : i.getDescricao(),
                            p.getForma(),
                            p.getNumeroParcelas(),
                            r.getValorProcedimento(),
                            r.getPercentualProfissional(),
                            r.getValor(),
                            r.getMomento(),
                            r.getValorLiberado(),
                            r.getValorPago(),
                            r.getSituacao(),
                            r.getCriadoEm());
                })
                .toList();
        List<AcertoRepasse> acertos =
                acertoRepository.findByProfissionalIdOrderByRegistradoEmDesc(profissional.getId());
        Map<UUID, String> quem =
                nomes(acertos.stream().map(AcertoRepasse::getRegistradoPor).collect(Collectors.toSet()));
        return new RepassesResponse.DoProfissional(
                resumo(profissional.getId(), profissional.getNomeCompleto(), repasses),
                lista,
                acertos.stream()
                        .map(a -> new RepassesResponse.Acerto(
                                a.getId(),
                                a.getValor(),
                                a.getObservacao(),
                                quem.get(a.getRegistradoPor()),
                                a.getRegistradoEm()))
                        .toList());
    }

    private static RepassesResponse.Resumo resumo(UUID profissionalId, String nome, List<Repasse> repasses) {
        List<Repasse> ativos = repasses.stream()
                .filter(r -> r.getSituacao() == SituacaoRepasse.ATIVO)
                .toList();
        BigDecimal devido = soma(ativos, Repasse::getValor);
        BigDecimal liberado = soma(ativos, Repasse::getValorLiberado);
        return new RepassesResponse.Resumo(
                profissionalId,
                nome,
                devido,
                liberado,
                soma(repasses, Repasse::getValorPago),
                soma(repasses, Repasse::saldo),
                devido.subtract(liberado));
    }

    private static BigDecimal soma(Collection<Repasse> repasses, Function<Repasse, BigDecimal> valor) {
        return repasses.stream().map(valor).filter(Objects::nonNull).reduce(ZERO, BigDecimal::add);
    }

    private Map<UUID, String> nomes(Collection<UUID> ids) {
        return usuarioRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Usuario::getId, Usuario::getNomeCompleto, (a, b) -> a));
    }

    static void exigirMaster(UsuarioAutenticado ator) {
        if (!ator.eh(Perfil.MASTER)) {
            throw new AccessDeniedException("Só o MASTER vê repasses e relatórios do financeiro");
        }
    }

    private LocalDate hoje() {
        return LocalDate.now(clock.withZone(agenda.fuso()));
    }

    private Instant agora() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }
}
