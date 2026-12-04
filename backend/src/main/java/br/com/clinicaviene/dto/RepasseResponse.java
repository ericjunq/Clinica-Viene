package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.enums.SituacaoVigencia;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** % do profissional e da clínica (100 − %) numa categoria, com a situação da vigência. */
public record RepasseResponse(
        UUID id,
        UUID categoriaId,
        String categoriaNome,
        AreaAtuacao areaAtuacao,
        BigDecimal percentualProfissional,
        BigDecimal percentualClinica,
        LocalDate vigenciaInicio,
        SituacaoVigencia situacao,
        String criadoPor,
        Instant criadoEm) {}
