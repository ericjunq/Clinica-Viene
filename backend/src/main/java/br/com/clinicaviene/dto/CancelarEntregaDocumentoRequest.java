package br.com.clinicaviene.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cancelar um link de download ainda válido (D-141): o motivo é obrigatório e fica registrado. */
public record CancelarEntregaDocumentoRequest(
        @NotBlank @Size(max = 300) String motivo) {}
