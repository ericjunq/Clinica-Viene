package br.com.clinicaviene.service;

import br.com.clinicaviene.config.AgendaProperties;
import br.com.clinicaviene.dto.RegistroAuditoria;
import br.com.clinicaviene.dto.RelatorioFinanceiroResponse;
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
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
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
        if (fim.isBefore(inicio) || ChronoUnit.DAYS.between(inicio, fim) > MAXIMO_DIAS) {
            throw new RegraNegocioException("Período inválido: o fim vem depois do início, em até um ano.");
        }
        Instant de = inicio.atStartOfDay(agenda.fuso()).toInstant();
        Instant ate = fim.plusDays(1).atStartOfDay(agenda.fuso()).toInstant();

        List<LancamentoPagamento> lancamentos = lancamentoRepository.findByRegistradoEmGreaterThanEqualAndRegistradoEmLessThan(de, ate);
        Map<UUID, Pagamento> pagamentos = pagamentoRepository
                .findAllById(lancamentos.stream().map(LancamentoPagamento::getPagamentoId).collect(Collectors.toSet()))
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

        BigDecimal taxas = pagamentoRepository.findByRegistradoEmGreaterThanEqualAndRegistradoEmLessThan(de, ate).stream()
                .filter(p -> p.getSituacao().ativo())
                .map(p -> p.getValorTaxa().add(p.getValorJuros()))
                .reduce(ZERO, BigDecimal::add);

        LocalDate hoje = LocalDate.now(clock.withZone(agenda.fuso()));
        List<Parcela> abertas = parcelaRepository.findBySituacaoOrderByVencimentoAsc(SituacaoParcela.PENDENTE);
        List<Parcela> vencidas = abertas.stream().filter(x -> x.getVencimento().isBefore(hoje)).toList();

        BigDecimal acertos = acertoRepository
                .findByRegistradoEmGreaterThanEqualAndRegistradoEmLessThanOrderByRegistradoEmAsc(de, ate).stream()
                .map(AcertoRepasse::getValor)
                .reduce(ZERO, BigDecimal::add);

        auditoriaService.registrar(new RegistroAuditoria(
                ator.id(), AcaoAuditoria.RELATORIO_FINANCEIRO_CONSULTADO, "Financeiro", null, inicio + " a " + fim));
        return new RelatorioFinanceiroResponse(
                inicio, fim, recebido, estornado, recebido.subtract(estornado), taxas, porForma,
                abertas.stream().map(Parcela::saldo).reduce(ZERO, BigDecimal::add),
                vencidas.stream().map(Parcela::saldo).reduce(ZERO, BigDecimal::add),
                vencidas.size(), acertos, repasseService.resumos(repasseRepository.findAllByOrderByCriadoEmAsc()));
    }

    private static BigDecimal soma(List<LancamentoPagamento> lancamentos, TipoLancamento tipo) {
        return lancamentos.stream()
                .filter(l -> l.getTipo() == tipo)
                .map(LancamentoPagamento::getValor)
                .reduce(ZERO, BigDecimal::add);
    }
}
