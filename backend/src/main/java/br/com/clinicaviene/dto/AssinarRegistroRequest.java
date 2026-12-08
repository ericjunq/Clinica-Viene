package br.com.clinicaviene.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Assinatura do paciente (ou do responsável legal, se menor) no registro de atendimento com procedimentos (D-136).
 *
 * @param declaracao o signatário confirma a declaração mostrada na tela (obrigatório)
 */
public record AssinarRegistroRequest(
        @NotNull @Valid AssinaturaRequest assinatura,
        @NotNull Boolean declaracao) {}
