package br.com.clinicaviene.enums;

/** Pedido de bloqueio feito pela recepção (D-113): espera o profissional aprovar ou recusar. */
public enum SituacaoPedidoBloqueio {
    PENDENTE,
    APROVADO,
    RECUSADO,
    /** Desistência de quem pediu, antes da resposta. */
    CANCELADO
}
