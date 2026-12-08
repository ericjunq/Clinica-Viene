package br.com.clinicaviene.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Consulta de endereço pelo CEP (D-119): o backend pergunta ao serviço (ViaCEP por padrão) — o serviço recebe só os 8
 * dígitos, nunca o IP do paciente. Desligado, ninguém é consultado e o endereço é digitado à mão.
 *
 * @param urlBase ex.: {@code https://viacep.com.br/ws} (o sistema chama {@code {urlBase}/{cep}/json/})
 */
@Validated
@ConfigurationProperties("clinicaviene.cep")
public record CepProperties(
        boolean habilitado,
        @NotBlank String urlBase,
        @NotNull Duration tempoLimite) {}
