package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.FormaPagamento;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Registro de um pagamento do orçamento (D-130).
 *
 * @param numeroParcelas crédito 1 a 12; boleto 1 (à vista) ou 2 a 12 (carnê); as outras formas 1
 * @param valor a parte do orçamento que este pagamento cobre (sem a taxa) — o total no pagamento único
 * @param primeiroVencimento obrigatório no boleto/carnê (hoje ou depois); as outras parcelas vencem nos meses seguintes
 */
public record NovoPagamentoRequest(
        @NotNull FormaPagamento forma,
        @NotNull @Min(1) @Max(12) Integer numeroParcelas,

        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2)
        BigDecimal valor,

        LocalDate primeiroVencimento) {}
