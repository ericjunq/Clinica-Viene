package br.com.clinicaviene.service;

import br.com.clinicaviene.config.AgendaProperties;
import br.com.clinicaviene.dto.RegistroAuditoria;
import br.com.clinicaviene.dto.RelatorioFinanceiroResponse;
import br.com.clinicaviene.dto.RepassesResponse;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.AcertoRepasse;
import br.com.clinicaviene.entity.LancamentoPagamento;
import br.com.clinicaviene.entity.Pagamento;
import br.com.clinicaviene.entity.Parcela;
import br.com.clinicaviene.enums.AcaoAuditoria;
import br.com.clinicaviene.enums.FormaPagamento;
import br.com.clinicaviene.enums.SituacaoParcela;
import br.com.clinicaviene.enums.TipoLancamento;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.AcertoRepasseRepository;
import br.com.clinicaviene.repository.LancamentoPagamentoRepository;
import br.com.clinicaviene.repository.PagamentoRepository;
import br.com.clinicaviene.repository.ParcelaRepository;
import br.com.clinicaviene.repository.RepasseRepository;
import br.com.clinicaviene.util.PlanilhaCsv;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Relatório do financeiro (CONTEXTO §8, D-131): recebido, em aberto, atrasado e repasses por profissional. */
@Service
@RequiredArgsConstructor
public class RelatorioFinanceiroService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);
    /** Período máximo de uma consulta (um ano e um dia, para pegar um ano inteiro com folga). */
    private static final long MAXIMO_DIAS = 366;

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final LancamentoPagamentoRepository lancamentoRepository;
    private final PagamentoRepository pagamentoRepository;
    private final ParcelaRepository parcelaRepository;
    private final RepasseRepository repasseRepository;
    private final AcertoRepasseRepository acertoRepository;
    private final RepasseService repasseService;
    private final AuditoriaService auditoriaService;
    private final AgendaProperties agenda;
    private final Clock clock;

    @Transactional
    public RelatorioFinanceiroResponse gerar(LocalDate inicio, LocalDate fim, UsuarioAutenticado ator) {
        RepasseService.exigirMaster(ator);
        Dados dados = calcular(inicio, fim);
        auditoriaService.registrar(new RegistroAuditoria(
                ator.id(), AcaoAuditoria.RELATORIO_FINANCEIRO_CONSULTADO, "Financeiro", null, inicio + " a " + fim));
        return dados.relatorio();
    }

    /**
     * O mesmo relatório em planilha CSV (D-142), para abrir no Excel/LibreOffice: separador ";", vírgula decimal e
     * UTF-8 com BOM. Traz o resumo, os totais por forma, cada lançamento do período (data, tipo, forma e valor — sem
     * nome de paciente: a contabilidade não precisa dele) e os repasses por profissional.
     */
    @Transactional
    public byte[] planilha(LocalDate inicio, LocalDate fim, UsuarioAutenticado ator) {
        RepasseService.exigirMaster(ator);
        Dados dados = calcular(inicio, fim);
        RelatorioFinanceiroResponse r = dados.relatorio();
        PlanilhaCsv csv = new PlanilhaCsv();
        csv.linha("Relatório financeiro", "Viene Odontologia & Saúde");
        csv.linha("Período", DATA.format(inicio), DATA.format(fim));
        csv.linha();
        csv.linha("Resumo do período", "Valor (R$)");
        csv.linha("Recebido", PlanilhaCsv.numero(r.recebido()));
        csv.linha("Estornado", PlanilhaCsv.numero(r.estornado()));
        csv.linha("Recebido líquido", PlanilhaCsv.numero(r.recebidoLiquido()));
        csv.linha("Taxas e juros (operadora/banco)", PlanilhaCsv.numero(r.taxas()));
        csv.linha("Pago aos profissionais", PlanilhaCsv.numero(r.acertosNoPeriodo()));
        csv.linha("Em aberto hoje (boletos/carnês)", PlanilhaCsv.numero(r.emAberto()));
        csv.linha("Atrasado hoje", PlanilhaCsv.numero(r.atrasado()), r.parcelasAtrasadas() + " parcela(s)");
        csv.linha();
        csv.linha("Por forma", "Recebido (R$)", "Estornado (R$)");
        for (RelatorioFinanceiroResponse.PorForma f : r.porForma()) {
            csv.linha(rotulo(f.forma()), PlanilhaCsv.numero(f.recebido()), PlanilhaCsv.numero(f.estornado()));
        }
        csv.linha();
        csv.linha("Lançamentos do período");
        csv.linha("Data", "Tipo", "Forma", "Valor (R$)");
        dados.lancamentos().stream()
                .sorted(Comparator.comparing(LancamentoPagamento::getRegistradoEm))
                .forEach(l -> {
                    Pagamento p = dados.pagamentos().get(l.getPagamentoId());
                    csv.linha(
                            DATA_HORA.format(l.getRegistradoEm().atZone(agenda.fuso())),
                            l.getTipo() == TipoLancamento.RECEBIMENTO ? "Recebimento" : "Estorno",
                            rotulo(p),
                            PlanilhaCsv.numero(l.getValor()));
                });
        csv.linha();
        csv.linha("Repasses por profissional (situação de hoje)");
        csv.linha("Profissional", "Devido (R$)", "Aguardando (R$)", "Liberado (R$)", "Pago (R$)", "A pagar (R$)");
        for (RepassesResponse.Resumo x : r.repasses()) {
            csv.linha(
                    x.profissionalNome(),
                    PlanilhaCsv.numero(x.devido()),
                    PlanilhaCsv.numero(x.aguardando()),
                    PlanilhaCsv.numero(x.liberado()),
                    PlanilhaCsv.numero(x.pago()),
                    PlanilhaCsv.numero(x.aPagar()));
        }
        auditoriaService.registrar(new RegistroAuditoria(
                ator.id(), AcaoAuditoria.RELATORIO_FINANCEIRO_EXPORTADO, "Financeiro", null, inicio + " a " + fim));
        return csv.bytes();
    }

    private record Dados(
            RelatorioFinanceiroResponse relatorio,
            List<LancamentoPagamento> lancamentos,
            Map<UUID, Pagamento> pagamentos) {}

    private Dados calcular(LocalDate inicio, LocalDate fim) {
        if (fim.isBefore(inicio) || ChronoUnit.DAYS.between(inicio, fim) > MAXIMO_DIAS) {
            throw new RegraNegocioException("Período inválido: o fim vem depois do início, em até um ano.");
        }
        Instant de = inicio.atStartOfDay(agenda.fuso()).toInstant();
        Instant ate = fim.plusDays(1).atStartOfDay(agenda.fuso()).toInstant();

        List<LancamentoPagamento> lancamentos =
                lancamentoRepository.findByRegistradoEmGreaterThanEqualAndRegistradoEmLessThan(de, ate);
        Map<UUID, Pagamento> pagamentos = pagamentoRepository
                .findAllById(lancamentos.stream()
                        .map(LancamentoPagamento::getPagamentoId)
                        .collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(Pagamento::getId, Function.identity()));
        List<RelatorioFinanceiroResponse.PorForma> porForma = new ArrayList<>();
        for (FormaPagamento forma : FormaPagamento.values()) {
            List<LancamentoPagamento> daForma = lancamentos.stream()
                    .filter(l -> pagamentos.get(l.getPagamentoId()).getForma() == forma)
                    .toList();
            if (!daForma.isEmpty()) {
                porForma.add(new RelatorioFinanceiroResponse.PorForma(
                        forma, soma(daForma, TipoLancamento.RECEBIMENTO), soma(daForma, TipoLancamento.ESTORNO)));
            }
        }
        BigDecimal recebido = soma(lancamentos, TipoLancamento.RECEBIMENTO);
        BigDecimal estornado = soma(lancamentos, TipoLancamento.ESTORNO);

        BigDecimal taxas =
                pagamentoRepository.findByRegistradoEmGreaterThanEqualAndRegistradoEmLessThan(de, ate).stream()
                        .filter(p -> p.getSituacao().ativo())
                        .map(p -> p.getValorTaxa().add(p.getValorJuros()))
                        .reduce(ZERO, BigDecimal::add);

        LocalDate hoje = LocalDate.now(clock.withZone(agenda.fuso()));
        List<Parcela> abertas = parcelaRepository.findBySituacaoOrderByVencimentoAsc(SituacaoParcela.PENDENTE);
        List<Parcela> vencidas =
                abertas.stream().filter(x -> x.getVencimento().isBefore(hoje)).toList();

        BigDecimal acertos =
                acertoRepository
                        .findByRegistradoEmGreaterThanEqualAndRegistradoEmLessThanOrderByRegistradoEmAsc(de, ate)
                        .stream()
                        .map(AcertoRepasse::getValor)
                        .reduce(ZERO, BigDecimal::add);

        RelatorioFinanceiroResponse relatorio = new RelatorioFinanceiroResponse(
                inicio,
                fim,
                recebido,
                estornado,
                recebido.subtract(estornado),
                taxas,
                porForma,
                abertas.stream().map(Parcela::saldo).reduce(ZERO, BigDecimal::add),
                vencidas.stream().map(Parcela::saldo).reduce(ZERO, BigDecimal::add),
                vencidas.size(),
                acertos,
                repasseService.resumos(repasseRepository.findAllByOrderByCriadoEmAsc()));
        return new Dados(relatorio, lancamentos, pagamentos);
    }

    /** "PIX", "Débito", "Crédito 3x", "Boleto à vista", "Carnê 3x", "Dinheiro". */
    static String rotulo(Pagamento p) {
        if (p.getForma() == FormaPagamento.BOLETO) {
            return p.getNumeroParcelas() > 1 ? "Carnê " + p.getNumeroParcelas() + "x" : "Boleto à vista";
        }
        if (p.getForma() == FormaPagamento.CREDITO) {
            return "Crédito " + p.getNumeroParcelas() + "x";
        }
        return rotulo(p.getForma());
    }

    static String rotulo(FormaPagamento forma) {
        return switch (forma) {
            case PIX -> "PIX";
            case DEBITO -> "Débito";
            case CREDITO -> "Crédito";
            case BOLETO -> "Boleto/carnê";
            case DINHEIRO -> "Dinheiro";
        };
    }

    private static BigDecimal soma(List<LancamentoPagamento> lancamentos, TipoLancamento tipo) {
        return lancamentos.stream()
                .filter(l -> l.getTipo() == tipo)
                .map(LancamentoPagamento::getValor)
                .reduce(ZERO, BigDecimal::add);
    }
}
