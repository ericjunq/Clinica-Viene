package br.com.clinicaviene.enums;

/**
 * Situação da parcela de boleto/carnê (CONTEXTO §8.4, D-130). No banco só PENDENTE, PAGA e CANCELADA; ATRASADA é
 * calculada na resposta (pendente com vencimento já passado), sem job.
 */
public enum SituacaoParcela {
    PENDENTE,
    PAGA,
    CANCELADA,
    /** Só na resposta: pendente e vencida. */
    ATRASADA
}
