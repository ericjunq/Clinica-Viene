package br.com.clinicaviene.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Pergunta condicional da ficha de saúde (D-119): a pergunta só aparece quando a pergunta {@code codigo} (anterior a
 * ela) recebeu a resposta {@code valor} — "SIM"/"NAO" nas de Sim/Não, o texto da opção nas de escolha.
 */
public record CondicaoPergunta(
        @NotBlank @Size(max = 60) String codigo,
        @NotBlank @Size(max = 120) String valor) {}
