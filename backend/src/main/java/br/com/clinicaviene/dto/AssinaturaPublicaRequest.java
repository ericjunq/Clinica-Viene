package br.com.clinicaviene.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

/**
 * Página pública do link de assinatura (D-137): o CPF de quem assina (paciente, ou responsável se menor) e, para
 * assinar, a assinatura e a declaração.
 */
public record AssinaturaPublicaRequest(
        @NotBlank String cpf, @Valid AssinaturaRequest assinatura, Boolean declaracao) {

    @Override
    public String toString() {
        return "AssinaturaPublicaRequest[***]";
    }
}
