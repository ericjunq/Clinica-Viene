package br.com.clinicaviene.dto;

import jakarta.validation.constraints.Size;

/** O profissional recusa o pedido de bloqueio; o motivo é opcional. */
public record RecusarPedidoBloqueioRequest(@Size(max = 300) String motivo) {}
