package br.com.clinicaviene.enums;

/** Desconto de um item do orçamento (D-128). Só fecha o orçamento sem nada aguardando ou recusado. */
public enum SituacaoDesconto {
    SEM_DESCONTO,
    /** Até o limite configurado (D-126) e sem a clínica ficar no prejuízo: vale direto. */
    DENTRO_DO_LIMITE,
    /** Acima do limite (ou a parte da clínica ficaria negativa): espera o MASTER. */
    AGUARDANDO_APROVACAO,
    APROVADO,
    /** O MASTER recusou: a recepção ajusta o desconto (volta a ser avaliado) ou tira o item. */
    RECUSADO;

    /** Não impede fechar o orçamento. */
    public boolean liberado() {
        return this == SEM_DESCONTO || this == DENTRO_DO_LIMITE || this == APROVADO;
    }
}
