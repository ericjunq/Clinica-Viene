package br.com.clinicaviene.dto;

import java.util.UUID;

/** "Revisei a ficha de saúde com o paciente" (D-118); {@code agendamentoId}: a consulta, se houver. */
public record NovaRevisaoFichaRequest(UUID agendamentoId) {}
