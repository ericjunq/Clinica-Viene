package br.com.clinicaviene.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import java.math.BigDecimal;
import java.util.List;

/**
 * O profissional envia à recepção os procedimentos do registro (D-140). {@code valores}: o valor sugerido de cada
 * procedimento, na ordem do registro — opcional (vazio ou {@code null} = a recepção define).
 */
public record EnviarPedidoOrcamentoRequest(
        List<@DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal> valores) {}
