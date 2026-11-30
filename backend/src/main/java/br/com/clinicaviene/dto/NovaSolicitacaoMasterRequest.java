package br.com.clinicaviene.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** O MASTER pede ao DEV um novo MASTER (D-114): {@code POST /api/v1/solicitacoes-master}. */
public record NovaSolicitacaoMasterRequest(
        @NotBlank @Size(max = 150) String nomeCompleto,
        @NotBlank String cpf,
        @NotBlank @Email @Size(max = 254) String email,
        @Size(max = 20) String telefone,
        @NotBlank @Size(max = 500) String justificativa) {

    @Override
    public String toString() {
        return "NovaSolicitacaoMasterRequest[***]";
    }
}
