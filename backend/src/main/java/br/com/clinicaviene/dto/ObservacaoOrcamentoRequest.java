package br.com.clinicaviene.dto;

import jakarta.validation.constraints.Size;

public record ObservacaoOrcamentoRequest(@Size(max = 500) String observacao) {}
