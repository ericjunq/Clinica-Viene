package br.com.clinicaviene.service;

import br.com.clinicaviene.auth.PacientePermissoes;
import br.com.clinicaviene.config.AgendaProperties;
import br.com.clinicaviene.dto.ConfiguracaoFinanceiraResponse;
import br.com.clinicaviene.dto.NovoPagamentoRequest;
import br.com.clinicaviene.dto.PagamentosOrcamentoResponse;
import br.com.clinicaviene.dto.RegistroAuditoria;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.ConfiguracaoTaxa;
import br.com.clinicaviene.entity.LancamentoPagamento;
import br.com.clinicaviene.entity.Orcamento;
import br.com.clinicaviene.entity.Pagamento;
import br.com.clinicaviene.entity.Parcela;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AcaoAuditoria;
import br.com.clinicaviene.enums.FormaPagamento;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.enums.SituacaoOrcamento;
import br.com.clinicaviene.enums.SituacaoPagamento;
import br.com.clinicaviene.enums.SituacaoParcela;
import br.com.clinicaviene.enums.TipoLancamento;
import br.com.clinicaviene.exceptions.RecursoNaoEncontradoException;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.LancamentoPagamentoRepository;
import br.com.clinicaviene.repository.OrcamentoRepository;
import br.com.clinicaviene.repository.PagamentoRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import br.com.clinicaviene.util.CalculadoraPagamento;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pagamentos de um orçamento fechado (CONTEXTO §8.1–8.4, D-130): pagamento misto (cada pagamento cobre uma parte), com
 * snapshot da taxa vigente; PIX, dinheiro, débito e crédito quitados no registro; boleto à vista e carnê acompanhados
 * parcela a parcela, com adiantamento que abate as últimas parcelas (D-035). Cancelar sem nada recebido: recepção ou
 * MASTER; estornar o que foi recebido: o MASTER (a recepção só com a permissão ligada — D-131). Cada pagamento gera os
 * repasses dos itens (D-131). Tudo auditado; recebimentos e estornos em lançamentos (somente
 * inclusão).
 */
@Service
@RequiredArgsConstructor
public class PagamentoService {

    private static final String ENTIDADE = "Pagamento";
    static final Set<SituacaoPagamento> ATIVOS =
            EnumSet.of(SituacaoPagamento.PENDENTE, SituacaoPagamento.PARCIAL, SituacaoPagamento.QUITADO);

    private final PagamentoRepository pagamentoRepository;
    private final LancamentoPagamentoRepository lancamentoRepository;
    private final OrcamentoRepository orcamentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ConfiguracaoFinanceiraService configuracaoFinanceira;
    private final RepasseService repasseService;
    private final AuditoriaService auditoriaService;
    private final AgendaProperties agenda;
    private final Clock clock;

    /** Pagamentos do orçamento (consulta auditada: dado financeiro do paciente). */
    @Transactional
    public PagamentosOrcamentoResponse doOrcamento(UUID orcamentoId, UsuarioAutenticado ator) {
        exigirRecepcao(ator);
        Orcamento o = orcamentoRepository
                .findById(orcamentoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Orçamento não encontrado."));
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.PAGAMENTOS_CONSULTADOS, "Orcamento", orcamentoId));
        return resposta(o);
    }

    @Transactional
    public PagamentosOrcamentoResponse registrar(
            UUID orcamentoId, NovoPagamentoRequest pedido, UsuarioAutenticado ator) {
        exigirRecepcao(ator);
        Orcamento o = orcamentoRepository
                .travar(orcamentoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Orçamento não encontrado."));
        if (o.getSituacao() != SituacaoOrcamento.FECHADO) {
            throw new RegraNegocioException("Só um orçamento fechado (aceito pelo paciente) recebe pagamentos.");
        }
        FormaPagamento forma = pedido.forma();
        int n = pedido.numeroParcelas();
        int maximo = forma == FormaPagamento.CREDITO || forma == FormaPagamento.BOLETO
                ? SimulacaoPagamentoService.MAXIMO_PARCELAS_CARNE
                : 1;
        if (n > maximo) {
            throw new RegraNegocioException("Esta forma de pagamento é só à vista (1 parcela).");
        }
        LocalDate hoje = hoje();
        if (forma == FormaPagamento.BOLETO
                && (pedido.primeiroVencimento() == null
                        || pedido.primeiroVencimento().isBefore(hoje))) {
            throw new RegraNegocioException("Informe o primeiro vencimento do boleto (hoje ou depois).");
        }
        BigDecimal semPagamento = o.totalFinal()
                .subtract(totalComPagamento(pagamentoRepository.findByOrcamentoIdOrderByRegistradoEmAsc(orcamentoId)));
        if (pedido.valor().compareTo(semPagamento) > 0) {
            throw new RegraNegocioException("O valor passa do que falta pagar no orçamento (R$ " + semPagamento + ").");
        }
        boolean carne = forma == FormaPagamento.BOLETO && n > 1;
        // no carnê vale a taxa do boleto à vista, em cada boleto (D-129)
        ConfiguracaoTaxa taxa = configuracaoFinanceira
                .taxaVigente(forma, carne ? 1 : n, hoje)
                .orElseThrow(() -> new RegraNegocioException(
                        "Não há taxa vigente para esta forma de pagamento (Configurações → Financeiro)."));
        ConfiguracaoFinanceiraResponse geral = configuracaoFinanceira.geralVigente();
        CalculadoraPagamento.Resultado calculo = carne
                ? CalculadoraPagamento.carne(
                        pedido.valor(),
                        taxa.getPercentual(),
                        taxa.getValorFixo(),
                        n,
                        geral.modoCalculo(),
                        geral.jurosCarneMensal())
                : CalculadoraPagamento.calcular(
                        pedido.valor(), taxa.getPercentual(), taxa.getValorFixo(), n, geral.modoCalculo());
        Instant agora = agora();
        Pagamento p = pagamentoRepository.save(new Pagamento(
                o.getId(),
                new Pagamento.Snapshot(forma, n, calculo, taxa, geral.modoCalculo(), geral.jurosCarneMensal()),
                forma == FormaPagamento.BOLETO ? pedido.primeiroVencimento() : null,
                ator.id(),
                agora));
        if (!p.temParcelas()) {
            lancamentoRepository.save(new LancamentoPagamento(
                    p.getId(), null, TipoLancamento.RECEBIMENTO, p.getValorCobrado(), null, ator.id(), agora));
        }
        repasseService.gerar(o, p, agora);
        auditoriaService.registrar(new RegistroAuditoria(
                ator.id(),
                AcaoAuditoria.PAGAMENTO_REGISTRADO,
                ENTIDADE,
                p.getId().toString(),
                forma + " " + n + "x, base " + p.getBase() + ", cobrado " + p.getValorCobrado()));
        return resposta(o);
    }

    /** Recebimento de boleto/carnê; valor maior que a parcela = adiantamento (abate as últimas — D-035). */
    @Transactional
    public PagamentosOrcamentoResponse receber(
            UUID pagamentoId, BigDecimal valor, String observacao, UsuarioAutenticado ator) {
        exigirRecepcao(ator);
        Pagamento p = pagamento(pagamentoId);
        Instant agora = agora();
        String obs = texto(observacao);
        for (Pagamento.Aplicacao a : p.receber(valor, agora)) {
            lancamentoRepository.save(new LancamentoPagamento(
                    p.getId(), a.parcela().getId(), TipoLancamento.RECEBIMENTO, a.valor(), obs, ator.id(), agora));
        }
        repasseService.acompanharRecebimento(p, agora);
        auditoriaService.registrar(new RegistroAuditoria(
                ator.id(), AcaoAuditoria.PAGAMENTO_RECEBIDO, ENTIDADE, p.getId().toString(), "valor " + valor));
        return resposta(orcamento(p.getOrcamentoId()));
    }

    /** Cancela (nada recebido) ou estorna (já recebido — só o MASTER), com motivo. */
    @Transactional
    public PagamentosOrcamentoResponse cancelar(UUID pagamentoId, String motivo, UsuarioAutenticado ator) {
        exigirRecepcao(ator);
        Pagamento p = pagamento(pagamentoId);
        // estornar o que já foi recebido: o MASTER; a recepção só com a permissão ligada (D-131)
        if (p.getValorRecebido().signum() > 0
                && p.getSituacao().ativo()
                && !ator.eh(Perfil.MASTER)
                && !configuracaoFinanceira.adminPodeEstornar()) {
            throw new AccessDeniedException("Só o MASTER estorna um pagamento já recebido");
        }
        Instant agora = agora();
        String m = motivo.trim();
        BigDecimal estornado = p.cancelar(m, ator.id(), agora);
        repasseService.cancelar(p, agora);
        if (estornado.signum() > 0) {
            lancamentoRepository.save(
                    new LancamentoPagamento(p.getId(), null, TipoLancamento.ESTORNO, estornado, m, ator.id(), agora));
        }
        auditoriaService.registrar(new RegistroAuditoria(
                ator.id(),
                p.getSituacao() == SituacaoPagamento.ESTORNADO
                        ? AcaoAuditoria.PAGAMENTO_ESTORNADO
                        : AcaoAuditoria.PAGAMENTO_CANCELADO,
                ENTIDADE,
                p.getId().toString(),
                m));
        return resposta(orcamento(p.getOrcamentoId()));
    }

    // --- resposta ---

    private PagamentosOrcamentoResponse resposta(Orcamento o) {
        LocalDate hoje = hoje();
        List<Pagamento> pagamentos = pagamentoRepository.findByOrcamentoIdOrderByRegistradoEmAsc(o.getId());
        Map<UUID, List<LancamentoPagamento>> lancamentos =
                lancamentoRepository
                        .findByPagamentoIdInOrderByRegistradoEmAsc(
                                pagamentos.stream().map(Pagamento::getId).toList())
                        .stream()
                        .collect(Collectors.groupingBy(LancamentoPagamento::getPagamentoId));
        Set<UUID> pessoas = new HashSet<>();
        pagamentos.forEach(p -> {
            pessoas.add(p.getRegistradoPor());
            pessoas.add(p.getCanceladoPor());
        });
        lancamentos.values().forEach(l -> l.forEach(x -> pessoas.add(x.getRegistradoPor())));
        pessoas.remove(null);
        Map<UUID, String> nomes = usuarioRepository.findAllById(pessoas).stream()
                .collect(Collectors.toMap(Usuario::getId, Usuario::getNomeCompleto, (a, b) -> a));

        List<Pagamento> ativos =
                pagamentos.stream().filter(p -> p.getSituacao().ativo()).toList();
        BigDecimal comPagamento = totalComPagamento(pagamentos);
        return new PagamentosOrcamentoResponse(
                o.getId(),
                o.totalFinal(),
                comPagamento,
                o.totalFinal().subtract(comPagamento),
                soma(ativos, Pagamento::getValorCobrado),
                soma(ativos, Pagamento::getValorRecebido),
                soma(ativos, Pagamento::emAberto),
                pagamentos.stream()
                        .map(p -> item(p, lancamentos.getOrDefault(p.getId(), List.of()), nomes, hoje))
                        .toList());
    }

    private static PagamentosOrcamentoResponse.Pagamento item(
            Pagamento p, List<LancamentoPagamento> lancamentos, Map<UUID, String> nomes, LocalDate hoje) {
        Map<UUID, Integer> numeros =
                p.getParcelas().stream().collect(Collectors.toMap(Parcela::getId, x -> (int) x.getNumero()));
        List<PagamentosOrcamentoResponse.Parcela> parcelas = p.getParcelas().stream()
                .map(x -> new PagamentosOrcamentoResponse.Parcela(
                        x.getId(),
                        x.getNumero(),
                        x.getValor(),
                        x.getValorPago(),
                        x.getVencimento(),
                        x.situacaoEm(hoje),
                        x.getQuitadaEm()))
                .toList();
        List<Parcela> abertas = p.getParcelas().stream()
                .filter(x -> x.getSituacao() == SituacaoParcela.PENDENTE)
                .toList();
        List<BigDecimal> valores = p.temParcelas()
                ? p.getParcelas().stream().map(Parcela::getValor).toList()
                : CalculadoraPagamento.dividir(p.getValorCobrado(), p.getNumeroParcelas());
        return new PagamentosOrcamentoResponse.Pagamento(
                p.getId(),
                p.getForma(),
                p.getNumeroParcelas(),
                p.isCarne(),
                p.getBase(),
                p.getValorCobrado(),
                p.getValorTaxa(),
                p.getValorJuros(),
                p.getTaxaPercentual(),
                p.getTaxaValorFixo(),
                p.getTaxaProvedor(),
                p.getModoCalculo(),
                p.getJurosCarneMensal(),
                p.getSituacao(),
                p.getValorRecebido(),
                p.emAberto(),
                p.temParcelas() ? p.parcelasPagas() : p.getNumeroParcelas(),
                abertas.size(),
                abertas.stream().filter(x -> x.getVencimento().isBefore(hoje)).count(),
                abertas.stream()
                        .map(Parcela::getVencimento)
                        .min(LocalDate::compareTo)
                        .orElse(null),
                valores,
                parcelas,
                lancamentos.stream()
                        // no mesmo instante (um recebimento em várias parcelas): pela ordem das parcelas
                        .sorted(Comparator.comparing(LancamentoPagamento::getRegistradoEm)
                                .thenComparing(l ->
                                        l.getParcelaId() == null ? Integer.MAX_VALUE : numeros.get(l.getParcelaId())))
                        .map(l -> new PagamentosOrcamentoResponse.Lancamento(
                                l.getId(),
                                l.getTipo(),
                                l.getParcelaId() == null ? null : numeros.get(l.getParcelaId()),
                                l.getValor(),
                                l.getObservacao(),
                                nomes.get(l.getRegistradoPor()),
                                l.getRegistradoEm()))
                        .toList(),
                nomes.get(p.getRegistradoPor()),
                p.getRegistradoEm(),
                p.getCanceladoPor() == null ? null : nomes.get(p.getCanceladoPor()),
                p.getCanceladoEm(),
                p.getMotivoCancelamento());
    }

    private static BigDecimal totalComPagamento(Collection<Pagamento> pagamentos) {
        return soma(pagamentos.stream().filter(p -> p.getSituacao().ativo()).toList(), Pagamento::getBase);
    }

    private static BigDecimal soma(Collection<Pagamento> pagamentos, Function<Pagamento, BigDecimal> valor) {
        return pagamentos.stream()
                .map(valor)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    // --- apoio ---

    private Pagamento pagamento(UUID id) {
        return pagamentoRepository
                .travar(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pagamento não encontrado."));
    }

    private Orcamento orcamento(UUID id) {
        return orcamentoRepository
                .findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Orçamento não encontrado."));
    }

    private static void exigirRecepcao(UsuarioAutenticado ator) {
        if (!PacientePermissoes.gerenciaCadastro(ator.perfil())) {
            throw new AccessDeniedException("Só a recepção e o MASTER cuidam de pagamentos");
        }
    }

    private static String texto(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private LocalDate hoje() {
        return LocalDate.now(clock.withZone(agenda.fuso()));
    }

    private Instant agora() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }
}
