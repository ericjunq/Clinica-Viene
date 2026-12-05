package br.com.clinicaviene.dto;

import java.util.List;
import java.util.UUID;

/** Procedimentos de um registro de atendimento para o pedido de orçamento (D-140), já conferido o autor. */
public record ProcedimentosDoRegistroDto(
        UUID registroId, UUID pacienteId, UUID profissionalId, List<ConteudoRegistro.Procedimento> procedimentos) {}
