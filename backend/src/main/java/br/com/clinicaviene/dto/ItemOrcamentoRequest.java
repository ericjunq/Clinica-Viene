package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.TipoDesconto;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Item do orçamento (D-128).
 *
 * @param descontoTipo ausente = sem desconto
 * @param desconto o % (PERCENTUAL) ou o valor em reais (VALOR)
 * @param descontoMotivo obrigatório quando há desconto
 */
public record ItemOrcamentoRequest(
        @NotNull UUID categoriaId,
        @Size(max = 300) String descricao,
        @NotNull UUID profissionalId,

        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2)
        BigDecimal valorProcedimento,

        TipoDesconto descontoTipo,
        @DecimalMin("0") @Digits(integer = 10, fraction = 4) BigDecimal desconto,
        @Size(max = 300) String descontoMotivo) {}
