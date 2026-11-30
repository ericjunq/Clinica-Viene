package br.com.clinicaviene.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/**
 * Pedido de bloqueio de horário feito pela recepção: {@code POST /api/v1/profissionais/{id}/pedidos-bloqueio} (D-113).
 *
 * @param consultorioId vazio = todos os consultórios
 * @param motivo justificativa obrigatória (o profissional vê ao decidir)
 */
public record NovoPedidoBloqueioRequest(
        UUID consultorioId,
        @NotNull Instant inicio,
        @NotNull Instant fim,
        @NotBlank @Size(max = 300) String motivo) {}
