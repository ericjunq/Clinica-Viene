package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.SituacaoEntregaDocumento;
import java.time.Instant;
import java.util.UUID;

/**
 * Um link de download de documento, para o histórico da aba Documentos (D-141). Nunca traz o token (só o hash é
 * guardado) nem o conteúdo do documento.
 */
public record EntregaDocumentoResponse(
        UUID id,
        Instant criadaEm,
        Instant expiraEm,
        int downloads,
        int maximoDownloads,
        int tentativasCpf,
        Instant ultimoDownloadEm,
        SituacaoEntregaDocumento situacao,
        Instant canceladoEm,
        String canceladoPor,
        String motivoCancelamento) {}
