package br.com.clinicaviene.config;

import jakarta.validation.constraints.NotNull;
import java.time.Period;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Prontuário (Fase 4 — D-118).
 *
 * @param inatividadeVinculo sem atendimento por este período (e sem consulta futura), o vínculo encerra sozinho
 */
@Validated
@ConfigurationProperties("clinicaviene.prontuario")
public record ProntuarioProperties(@NotNull Period inatividadeVinculo) {}
