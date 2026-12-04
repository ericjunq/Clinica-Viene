package br.com.clinicaviene.dto;

import jakarta.validation.constraints.Size;

/** Resposta do MASTER a um desconto acima do limite (opcional ao aprovar; recomendada ao recusar). */
public record DecisaoDescontoRequest(@Size(max = 300) String resposta) {}
