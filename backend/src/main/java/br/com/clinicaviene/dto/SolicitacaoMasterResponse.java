package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.SituacaoSolicitacaoMaster;
import java.time.Instant;
import java.util.UUID;

/** Solicitação de novo MASTER. CPF sempre mascarado. */
public record SolicitacaoMasterResponse(
        UUID id,
        String nomeCompleto,
        String cpfMascarado,
        String email,
        String telefone,
        String justificativa,
        SituacaoSolicitacaoMaster situacao,
        String solicitadoPor,
        Instant solicitadoEm,
        String respondidoPor,
        Instant respondidoEm,
        String respostaMotivo,
        UUID usuarioCriadoId) {}
