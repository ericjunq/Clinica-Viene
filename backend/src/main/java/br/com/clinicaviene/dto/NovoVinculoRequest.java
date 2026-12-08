package br.com.clinicaviene.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Vínculo criado pela recepção/MASTER ({@code POST /api/v1/pacientes/{id}/vinculos}) ou transferência
 * ({@code POST /api/v1/vinculos/{id}/transferir}): o profissional e o motivo (D-118).
 */
public record NovoVinculoRequest(
        @NotNull UUID profissionalId,
        @NotBlank @Size(max = 300) String motivo) {}
