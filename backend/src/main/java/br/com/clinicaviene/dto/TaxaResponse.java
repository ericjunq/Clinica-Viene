package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.FormaPagamento;
import br.com.clinicaviene.enums.SituacaoVigencia;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record TaxaResponse(
        UUID id,
        FormaPagamento forma,
        int parcelas,
        BigDecimal percentual,
        BigDecimal valorFixo,
        String provedor,
        LocalDate vigenciaInicio,
        SituacaoVigencia situacao,
        String criadoPor,
        Instant criadoEm) {}
