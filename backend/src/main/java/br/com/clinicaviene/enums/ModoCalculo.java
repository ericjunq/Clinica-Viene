package br.com.clinicaviene.enums;

/** Como a taxa entra no valor cobrado (CONTEXTO §8.3, D-010). */
public enum ModoCalculo {
    /** valorCobrado = (base + taxaFixa) / (1 − taxa%): a clínica recebe exatamente a base. Padrão. */
    GARANTIR_LIQUIDO,
    /** valorCobrado = base × (1 + taxa%). */
    ACRESCIMO_SIMPLES
}
