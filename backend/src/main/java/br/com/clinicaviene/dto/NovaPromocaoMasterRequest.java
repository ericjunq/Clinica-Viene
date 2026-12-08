package br.com.clinicaviene.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** O MASTER pede ao DEV a promoção de um ADMIN a MASTER (D-117): {@code POST /api/v1/solicitacoes-master/promocao}. */
public record NovaPromocaoMasterRequest(
        @NotNull UUID usuarioId, @NotBlank @Size(max = 500) String justificativa) {}
