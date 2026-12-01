package br.com.clinicaviene.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Pedido de acesso de emergência ao prontuário (D-122): a justificativa é obrigatória. */
public record NovoAcessoEmergenciaRequest(
        @NotBlank @Size(min = 20, max = 2_000, message = "Explique o motivo (de 20 a 2000 caracteres).")
                String justificativa) {}
