package br.com.clinicaviene.enums;

/** Situação de um link de download (D-141). Calculada na consulta, não é gravada. */
public enum SituacaoEntregaDocumento {
    /** Ainda pode ser usado. */
    ATIVO,
    /** Passou do prazo. */
    EXPIRADO,
    /** Chegou ao limite de downloads. */
    ESGOTADO,
    /** Bloqueado por CPFs errados. */
    BLOQUEADO,
    /** Cancelado pela recepção ou pelo MASTER. */
    CANCELADO
}
