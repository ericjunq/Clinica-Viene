package br.com.clinicaviene.enums;

/** Solicitação de novo MASTER ao DEV (D-114). */
public enum SituacaoSolicitacaoMaster {
    PENDENTE,
    /** O DEV criou o usuário MASTER com os dados da solicitação. */
    ATENDIDA,
    RECUSADA,
    /** Desistência do MASTER que pediu, antes da resposta. */
    CANCELADA
}
