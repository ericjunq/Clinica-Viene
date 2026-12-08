package br.com.clinicaviene.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Encerrar um vínculo profissional↔paciente: motivo obrigatório (D-118). */
public record EncerrarVinculoRequest(
        @NotBlank @Size(max = 300) String motivo) {}
