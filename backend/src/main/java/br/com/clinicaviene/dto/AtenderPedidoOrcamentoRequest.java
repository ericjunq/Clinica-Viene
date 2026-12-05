package br.com.clinicaviene.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

/** A recepção transforma o pedido em orçamento (D-140): o valor final de cada item, na ordem do pedido. */
public record AtenderPedidoOrcamentoRequest(
        @NotEmpty List<@NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal> valores) {}
