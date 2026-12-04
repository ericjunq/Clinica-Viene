package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.ModoCalculo;
import br.com.clinicaviene.enums.MomentoRepasseCarne;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/** Configurações gerais: {@code PUT /api/v1/financeiro/configuracao/geral} (só MASTER e DEV — D-126). */
public record ConfiguracaoFinanceiraRequest(
        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 4) BigDecimal limiteDescontoPercentual,
        @NotNull ModoCalculo modoCalculo,
        @NotNull MomentoRepasseCarne momentoRepasseCarne,
        @NotNull @DecimalMin("0") @DecimalMax(value = "100", inclusive = false) @Digits(integer = 3, fraction = 4)
                BigDecimal jurosCarneMensal) {}
