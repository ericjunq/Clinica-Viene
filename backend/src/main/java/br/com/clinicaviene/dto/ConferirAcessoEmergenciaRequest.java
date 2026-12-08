package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.SituacaoConferencia;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Conferência do MASTER (D-125). Comentário obrigatório quando questionado. */
public record ConferirAcessoEmergenciaRequest(
        @NotNull SituacaoConferencia situacao,
        @Size(max = 1000) String comentario) {}
