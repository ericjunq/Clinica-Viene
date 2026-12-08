package br.com.clinicaviene.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** % do profissional numa categoria a partir de uma data: {@code POST /api/v1/financeiro/configuracao/repasses}. */
public record NovoRepasseRequest(
        @NotNull UUID categoriaId,

        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 4)
        BigDecimal percentualProfissional,

        @NotNull LocalDate vigenciaInicio) {}
