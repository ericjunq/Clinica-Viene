package br.com.clinicaviene.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Adendo (correção/complemento) a um registro de atendimento (D-121). */
public record NovoAdendoRequest(@NotBlank @Size(max = 5_000) String texto) {}
