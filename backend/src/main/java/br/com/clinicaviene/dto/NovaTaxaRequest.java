package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.FormaPagamento;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Nova taxa (ou nova vigência de uma taxa): {@code POST /api/v1/financeiro/configuracao/taxas}.
 *
 * @param percentual ex.: 6.12 = 6,12% (abaixo de 100)
 * @param valorFixo ausente = 0
 */
public record NovaTaxaRequest(
        @NotNull FormaPagamento forma,
        @NotNull Integer parcelas,
        @NotNull @DecimalMin("0") @DecimalMax(value = "100", inclusive = false) @Digits(integer = 3, fraction = 4)
                BigDecimal percentual,
        @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal valorFixo,
        @Size(max = 80) String provedor,
        @NotNull LocalDate vigenciaInicio) {}
