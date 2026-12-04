package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.ModoCalculo;
import br.com.clinicaviene.enums.MomentoRepasseCarne;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Configurações gerais vigentes.
 *
 * @param configurada {@code false} = ninguém salvou ainda; valem os valores padrão (D-126)
 */
public record ConfiguracaoFinanceiraResponse(
        BigDecimal limiteDescontoPercentual,
        ModoCalculo modoCalculo,
        MomentoRepasseCarne momentoRepasseCarne,
        BigDecimal jurosCarneMensal,
        boolean configurada,
        String alteradoPor,
        Instant alteradoEm) {}
