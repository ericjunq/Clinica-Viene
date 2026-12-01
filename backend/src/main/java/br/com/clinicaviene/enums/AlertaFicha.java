package br.com.clinicaviene.enums;

/**
 * Situação da ficha de saúde que pede atenção antes de cirurgia/implante (D-025, D-118, D-121). Não bloqueia: o
 * profissional confirma que está ciente e isso fica no registro do atendimento.
 */
public enum AlertaFicha {
    /** O paciente não tem ficha de saúde assinada. */
    SEM_FICHA,
    /** A ficha mais recente passou da validade. */
    FICHA_VENCIDA,
    /** Ninguém registrou "Revisei a ficha de saúde com o paciente" na ficha mais recente. */
    FICHA_NAO_REVISADA
}
