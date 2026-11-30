package br.com.clinicaviene.dto;

import jakarta.validation.constraints.NotBlank;

/** O DEV cria o MASTER pedido, definindo a senha provisória (trocada no primeiro acesso). */
public record AtenderSolicitacaoMasterRequest(@NotBlank String senhaProvisoria) {

    @Override
    public String toString() {
        return "AtenderSolicitacaoMasterRequest[***]";
    }
}
