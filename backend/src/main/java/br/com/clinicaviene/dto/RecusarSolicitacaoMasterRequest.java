package br.com.clinicaviene.dto;

import jakarta.validation.constraints.Size;

public record RecusarSolicitacaoMasterRequest(
        @Size(max = 300) String motivo) {}
