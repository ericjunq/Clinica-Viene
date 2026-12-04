package br.com.clinicaviene.enums;

/** Formas de pagamento (CONTEXTO §8.2). Só o crédito parcela pela operadora (1x a 12x). */
public enum FormaPagamento {
    PIX,
    DEBITO,
    CREDITO,
    /** Boleto à vista ou carnê próprio (um boleto por parcela — D-126). */
    BOLETO,
    DINHEIRO;

    public int maximoParcelas() {
        return this == CREDITO ? 12 : 1;
    }
}
