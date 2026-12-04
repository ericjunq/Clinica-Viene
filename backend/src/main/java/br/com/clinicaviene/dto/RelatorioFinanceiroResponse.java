package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.FormaPagamento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Relatório do financeiro (D-131), só o MASTER. Recebido, estornado, taxas e acertos são do período (datas na hora da
 * clínica); em aberto, atrasado e repasses são a situação de hoje.
 *
 * @param recebido entradas no período (recebimentos)
 * @param estornado devoluções no período
 * @param recebidoLiquido recebido − estornado
 * @param taxas taxas e juros dos pagamentos registrados no período (ativos): o que fica com operadora/banco
 * @param emAberto saldo das parcelas de boleto/carnê ainda a receber
 * @param atrasado parte do em aberto já vencida
 * @param acertosNoPeriodo pago aos profissionais no período
 */
public record RelatorioFinanceiroResponse(
        LocalDate inicio,
        LocalDate fim,
        BigDecimal recebido,
        BigDecimal estornado,
        BigDecimal recebidoLiquido,
        BigDecimal taxas,
        List<PorForma> porForma,
        BigDecimal emAberto,
        BigDecimal atrasado,
        long parcelasAtrasadas,
        BigDecimal acertosNoPeriodo,
        List<RepassesResponse.Resumo> repasses) {

    public record PorForma(FormaPagamento forma, BigDecimal recebido, BigDecimal estornado) {}
}
