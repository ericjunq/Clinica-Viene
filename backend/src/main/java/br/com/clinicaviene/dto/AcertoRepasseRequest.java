package br.com.clinicaviene.dto;

import jakarta.validation.constraints.Size;

/** Acerto com o profissional (D-131): paga tudo o que está liberado. */
public record AcertoRepasseRequest(@Size(max = 300) String observacao) {}
