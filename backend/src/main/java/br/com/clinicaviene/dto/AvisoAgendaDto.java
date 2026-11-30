package br.com.clinicaviene.dto;

import java.util.UUID;

/**
 * Aviso pessoal em tempo real sobre os horários (D-113): bloqueio feito por outra pessoa, pedido de bloqueio novo,
 * respondido ou cancelado. O texto já vem pronto (hora da clínica); sem dado clínico.
 */
public record AvisoAgendaDto(String tipo, UUID referenciaId, String texto) {

    public static final String HORARIO_BLOQUEADO = "HORARIO_BLOQUEADO";
    public static final String BLOQUEIO_DESFEITO = "BLOQUEIO_DESFEITO";
    public static final String PEDIDO_BLOQUEIO = "PEDIDO_BLOQUEIO";
    public static final String PEDIDO_BLOQUEIO_RESPONDIDO = "PEDIDO_BLOQUEIO_RESPONDIDO";
    public static final String PEDIDO_BLOQUEIO_CANCELADO = "PEDIDO_BLOQUEIO_CANCELADO";
}
