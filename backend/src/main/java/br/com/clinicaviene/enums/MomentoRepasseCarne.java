package br.com.clinicaviene.enums;

/** Quando o profissional recebe o repasse no carnê próprio (D-035 — A CONFIRMAR com a clínica; D-126). */
public enum MomentoRepasseCarne {
    /** Cada parcela paga (ou adiantada) libera a parte proporcional; atraso não gera repasse. Padrão. */
    CONFORME_PAGAMENTO,
    /** A parte inteira quando o orçamento é fechado (a clínica assume a inadimplência). */
    NA_CONTRATACAO
}
