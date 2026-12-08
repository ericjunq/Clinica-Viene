package br.com.clinicaviene.dto;

import java.time.Instant;
import java.util.UUID;

/** Consultório bloqueado num período (D-113), com quem bloqueou. */
public record BloqueioConsultorioResponse(
        UUID id,
        UUID consultorioId,
        Instant inicio,
        Instant fim,
        String motivo,
        String criadoPorNome,
        Instant criadoEm) {}
