package br.com.clinicaviene.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Valor recebido de um boleto/carnê (D-130): maior que a parcela = adiantamento (abate as últimas). */
public record RecebimentoRequest(
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2)
        BigDecimal valor,

        @Size(max = 300) String observacao) {}
