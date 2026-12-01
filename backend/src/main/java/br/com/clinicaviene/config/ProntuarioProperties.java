package br.com.clinicaviene.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.time.Period;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Prontuário (Fase 4 — D-118).
 *
 * @param inatividadeVinculo sem atendimento por este período (e sem consulta futura), o vínculo encerra sozinho
 * @param validadeFichaMeses validade padrão da ficha de saúde, contada da assinatura (o paciente pode escolher menos)
 * @param duracaoEmergencia quanto dura o acesso de emergência ao prontuário (D-122)
 */
@Validated
@ConfigurationProperties("clinicaviene.prontuario")
public record ProntuarioProperties(
        @NotNull Period inatividadeVinculo,
        @NotNull @Min(1) Integer validadeFichaMeses,
        @NotNull Duration duracaoEmergencia) {

    /** Prazos que o paciente pode escolher: o padrão da clínica e os menores entre 12, 6 e 3 meses (D-118). */
    public List<Integer> opcoesValidadeFicha() {
        return Stream.concat(Stream.of(validadeFichaMeses), Stream.of(12, 6, 3).filter(m -> m < validadeFichaMeses))
                .toList();
    }
}
