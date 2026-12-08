package br.com.clinicaviene.dto;

import jakarta.validation.constraints.NotNull;

/** Nova configuração do prontuário de uma área (D-120). Todos os itens são obrigatórios (sim ou não). */
public record ConfiguracaoProntuarioRequest(
        @NotNull Boolean queixa,
        @NotNull Boolean evolucao,
        @NotNull Boolean conduta,
        @NotNull Boolean procedimentos,
        @NotNull Boolean denteRegiao,
        @NotNull Boolean encaminhamento,
        @NotNull Boolean sigiloReforcado,
        @NotNull Boolean emergenciaPermitida) {

    public CamposProntuario campos() {
        return new CamposProntuario(
                queixa,
                evolucao,
                conduta,
                procedimentos,
                denteRegiao,
                encaminhamento,
                sigiloReforcado,
                emergenciaPermitida);
    }
}
