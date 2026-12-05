package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.enums.OrigemAlteracao;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Ficha de saúde na lista do profissional vinculado (D-118): sem respostas. {@code maisRecente}: a ficha que vale
 * agora (as anteriores ficam como histórico).
 */
public record FichaSaudeResumoResponse(
        UUID id,
        UUID pacienteId,
        String pacienteNome,
        Integer pacienteIdade,
        String modeloTitulo,
        AreaAtuacao areaAtuacao,
        Instant assinadaEm,
        OrigemAlteracao origem,
        boolean peloResponsavel,
        int validadeMeses,
        LocalDate validaAte,
        boolean vencida,
        int quantidadeAlertas,
        Instant ultimaRevisaoEm,
        boolean maisRecente) {}
