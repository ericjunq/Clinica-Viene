package br.com.clinicaviene.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Novo orçamento (aberto, sem itens): {@code POST /api/v1/orcamentos}. */
public record NovoOrcamentoRequest(
        @NotNull UUID pacienteId, @Size(max = 500) String observacao) {}
