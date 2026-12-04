package br.com.clinicaviene.enums;

/** Quando a parte do profissional fica liberada para o acerto (D-131). */
public enum MomentoRepasse {
    /** PIX, dinheiro, débito e crédito: o pagamento já nasce quitado. */
    IMEDIATO,
    /** Boleto/carnê: libera na proporção do que o paciente já pagou (atraso não gera repasse). */
    CONFORME_PAGAMENTO,
    /** Boleto/carnê: libera a parte inteira quando o pagamento é contratado (registrado). */
    NA_CONTRATACAO
}
