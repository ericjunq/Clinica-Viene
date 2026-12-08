package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.FormaPagamento;
import br.com.clinicaviene.enums.ModoCalculo;
import br.com.clinicaviene.enums.SituacaoPagamento;
import br.com.clinicaviene.enums.SituacaoParcela;
import br.com.clinicaviene.enums.TipoLancamento;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Pagamentos de um orçamento (D-130): o que já tem forma de pagamento, o que falta, o que foi recebido e cada
 * pagamento com o snapshot, as parcelas e os lançamentos. Valores de pagamentos cancelados/estornados não entram nos
 * totais.
 *
 * @param totalComPagamento soma das bases dos pagamentos ativos
 * @param semPagamento parte do orçamento que ainda não tem forma de pagamento (para o próximo pagamento)
 * @param totalCobrado soma do que o paciente paga nos pagamentos ativos (com taxas e juros)
 * @param totalRecebido recebido nos pagamentos ativos
 * @param totalEmAberto a receber nos pagamentos ativos (boletos/carnês)
 */
public record PagamentosOrcamentoResponse(
        UUID orcamentoId,
        BigDecimal totalOrcamento,
        BigDecimal totalComPagamento,
        BigDecimal semPagamento,
        BigDecimal totalCobrado,
        BigDecimal totalRecebido,
        BigDecimal totalEmAberto,
        List<Pagamento> pagamentos) {

    public record Pagamento(
            UUID id,
            FormaPagamento forma,
            int numeroParcelas,
            boolean carne,
            BigDecimal base,
            BigDecimal valorCobrado,
            BigDecimal valorTaxa,
            BigDecimal valorJuros,
            BigDecimal percentualTaxa,
            BigDecimal valorFixo,
            String provedor,
            ModoCalculo modoCalculo,
            BigDecimal jurosCarneMensal,
            SituacaoPagamento situacao,
            BigDecimal valorRecebido,
            BigDecimal valorEmAberto,
            long parcelasPagas,
            long parcelasRestantes,
            long parcelasAtrasadas,
            LocalDate proximoVencimento,
            /** Valores das parcelas (no cartão, só informação: a operadora assume o parcelamento). */
            List<BigDecimal> valoresParcelas,
            List<Parcela> parcelas,
            List<Lancamento> lancamentos,
            String registradoPor,
            Instant registradoEm,
            String canceladoPor,
            Instant canceladoEm,
            String motivoCancelamento) {}

    public record Parcela(
            UUID id,
            int numero,
            BigDecimal valor,
            BigDecimal valorPago,
            LocalDate vencimento,
            SituacaoParcela situacao,
            Instant quitadaEm) {}

    public record Lancamento(
            UUID id,
            TipoLancamento tipo,
            Integer parcela,
            BigDecimal valor,
            String observacao,
            String registradoPor,
            Instant registradoEm) {}
}
