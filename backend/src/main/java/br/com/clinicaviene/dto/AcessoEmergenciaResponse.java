package br.com.clinicaviene.dto;

import java.time.Instant;
import java.util.UUID;

/** Acesso de emergência (D-122). A justificativa não sai daqui (pode ter dado clínico): fica cifrada no banco. */
public record AcessoEmergenciaResponse(
        UUID id,
        UUID pacienteId,
        String pacienteNome,
        UUID profissionalId,
        String profissionalNome,
        Instant inicio,
        Instant fim,
        boolean vigente) {}
