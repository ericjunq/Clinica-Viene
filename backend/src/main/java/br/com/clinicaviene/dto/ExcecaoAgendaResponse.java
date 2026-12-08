package br.com.clinicaviene.dto;

import br.com.clinicaviene.entity.ExcecaoAgenda;
import br.com.clinicaviene.enums.TipoExcecaoAgenda;
import java.time.Instant;
import java.util.UUID;

/**
 * Horário extra ou ausência. {@code feitaPeloProfissional}: a ausência foi criada pelo próprio profissional (bloqueio
 * dele ou pedido que ele aprovou — D-113); só essas ele mesmo desfaz.
 */
public record ExcecaoAgendaResponse(
        UUID id,
        UUID consultorioId,
        TipoExcecaoAgenda tipo,
        Instant inicio,
        Instant fim,
        String motivo,
        boolean feitaPeloProfissional) {

    public static ExcecaoAgendaResponse from(ExcecaoAgenda e) {
        return new ExcecaoAgendaResponse(
                e.getId(),
                e.getConsultorioId(),
                e.getTipo(),
                e.getInicio(),
                e.getFim(),
                e.getMotivo(),
                e.getCriadoPor().equals(e.getProfissionalId()));
    }
}
