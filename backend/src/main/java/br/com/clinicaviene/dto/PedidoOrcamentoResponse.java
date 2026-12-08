package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.SituacaoPedidoOrcamento;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Pedido de orçamento do profissional (D-140): só procedimento, descrição e valor sugerido — sem anotações clínicas. */
public record PedidoOrcamentoResponse(
        UUID id,
        UUID pacienteId,
        UUID profissionalId,
        String profissionalNome,
        Instant enviadoEm,
        SituacaoPedidoOrcamento situacao,
        UUID orcamentoId,
        List<Item> itens) {

    public record Item(
            UUID id, int ordem, UUID categoriaId, String categoriaNome, String descricao, BigDecimal valorSugerido) {}
}
