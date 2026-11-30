package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.SituacaoPedidoBloqueio;
import java.time.Instant;
import java.util.UUID;

/** Pedido de bloqueio (D-113), com os nomes de quem pediu e de quem respondeu. */
public record PedidoBloqueioResponse(
        UUID id,
        UUID profissionalId,
        UUID consultorioId,
        Instant inicio,
        Instant fim,
        String motivo,
        SituacaoPedidoBloqueio situacao,
        String pedidoPorNome,
        Instant pedidoEm,
        String respondidoPorNome,
        Instant respondidoEm,
        String respostaMotivo) {}
