package br.com.clinicaviene.enums;

/** Situação de uma linha de configuração com vigência (D-126). Não é persistido: calculado na leitura. */
public enum SituacaoVigencia {
    /** Começa a valer numa data futura. */
    AGENDADA,
    /** É a que vale hoje. */
    VIGENTE,
    /** Já valeu e foi sucedida. */
    ANTERIOR,
    /** Outra gravada depois com a mesma data de início a substituiu (correção). */
    SUBSTITUIDA
}
