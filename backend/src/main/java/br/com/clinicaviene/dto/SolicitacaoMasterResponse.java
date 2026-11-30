package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.SituacaoSolicitacaoMaster;
import br.com.clinicaviene.enums.TipoSolicitacaoMaster;
import java.time.Instant;
import java.util.UUID;

/** Solicitação de MASTER: novo ou promoção de ADMIN (D-114, D-117). CPF sempre mascarado. */
public record SolicitacaoMasterResponse(
        UUID id,
        TipoSolicitacaoMaster tipo,
        UUID usuarioAlvoId,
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
