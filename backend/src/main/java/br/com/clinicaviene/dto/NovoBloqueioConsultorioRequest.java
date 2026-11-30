package br.com.clinicaviene.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/** Bloqueio de consultório (ex.: manutenção): {@code POST /api/v1/bloqueios-consultorio} (D-113). */
public record NovoBloqueioConsultorioRequest(
        @NotNull UUID consultorioId,
        @NotNull Instant inicio,
        @NotNull Instant fim,
        @NotBlank @Size(max = 300) String motivo) {}
