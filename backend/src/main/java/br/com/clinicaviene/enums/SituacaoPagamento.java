package br.com.clinicaviene.enums;

/** Situação do pagamento (CONTEXTO §8.4, D-130). */
public enum SituacaoPagamento {
    /** Boleto/carnê sem nada recebido. */
    PENDENTE,
    /** Boleto/carnê com parte recebida. */
    PARCIAL,
    /** Tudo recebido (PIX, dinheiro, débito e crédito já nascem quitados: a operadora assume o parcelamento). */
    QUITADO,
    /** Cancelado sem nada recebido. */
    CANCELADO,
    /** Cancelado depois de receber: o valor recebido foi devolvido (lançamento de estorno). */
    ESTORNADO;

    public boolean ativo() {
        return this != CANCELADO && this != ESTORNADO;
    }
}
