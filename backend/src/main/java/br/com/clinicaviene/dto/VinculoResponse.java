package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.enums.OrigemVinculo;
import java.time.Instant;
import java.util.UUID;

/**
 * Vínculo profissional↔paciente (D-118). Só metadados (quem, desde quando, por quê) — nada de conteúdo clínico.
 * {@code encerradoPorNome} vazio com {@code fim} preenchido: encerrado automaticamente por inatividade.
 */
public record VinculoResponse(
        UUID id,
        UUID pacienteId,
        UUID profissionalId,
        String profissionalNome,
        AreaAtuacao areaAtuacao,
        OrigemVinculo origem,
        Instant inicio,
        String criadoPorNome,
        String motivo,
        UUID vinculoAnteriorId,
        Instant fim,
        String encerradoPorNome,
        String motivoEncerramento,
        boolean ativo) {}
