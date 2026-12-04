package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.FormaPagamento;
import br.com.clinicaviene.enums.ModoCalculo;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Simulação de pagamento para mostrar ao paciente antes de cobrar (CONTEXTO §8.3, D-129): para cada forma com taxa
 * vigente, o total cobrado, a taxa e as parcelas. {@code orcamentoId} vem preenchido quando a simulação é de um
 * orçamento; {@code aguardandoAprovacao} avisa que algum desconto ainda depende do MASTER (o valor pode mudar).
 */
public record SimulacaoPagamentoResponse(
        UUID orcamentoId,
        BigDecimal base,
        ModoCalculo modoCalculo,
        BigDecimal jurosCarneMensal,
        boolean aguardandoAprovacao,
        List<Opcao> opcoes) {

    /**
     * Uma forma de pagamento. {@code carne} = boleto próprio parcelado (um boleto por mês). {@code valoresParcelas}
     * somam exatamente {@code valorCobrado}; as maiores (centavo a mais) vêm primeiro.
     */
    public record Opcao(
            FormaPagamento forma,
            int numeroParcelas,
            boolean carne,
            BigDecimal percentualTaxa,
            BigDecimal valorFixo,
            BigDecimal valorCobrado,
            BigDecimal valorTaxa,
            BigDecimal valorJuros,
            List<BigDecimal> valoresParcelas) {}
}
