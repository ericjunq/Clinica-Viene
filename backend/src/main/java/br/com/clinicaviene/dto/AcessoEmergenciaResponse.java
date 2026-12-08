package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.SituacaoConferencia;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Acesso de emergência (D-122, D-125).
 *
 * @param justificativa motivo administrativo (por que precisou do acesso) — só na lista do MASTER
 * @param conferencia {@code null} enquanto o MASTER não conferiu
 * @param usos quando e o que foi aberto com este acesso (sem conteúdo clínico) — só na lista do MASTER
 */
public record AcessoEmergenciaResponse(
        UUID id,
        UUID pacienteId,
        String pacienteNome,
        UUID profissionalId,
        String profissionalNome,
        Instant inicio,
        Instant fim,
        boolean vigente,
        String justificativa,
        Conferencia conferencia,
        List<Uso> usos) {

    public record Conferencia(
            SituacaoConferencia situacao, String comentario, String conferidoPorNome, Instant conferidoEm) {}

    /** @param recurso "Prontuário" ou "Ficha de saúde" */
    public record Uso(Instant quando, String recurso) {}
}
