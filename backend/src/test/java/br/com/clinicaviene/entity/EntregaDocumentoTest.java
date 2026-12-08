package br.com.clinicaviene.entity;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.clinicaviene.enums.SituacaoEntregaDocumento;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Situação do link de download no histórico (D-141). */
class EntregaDocumentoTest {

    private static final Instant AGORA = Instant.parse("2026-12-08T13:00:00Z");

    private static EntregaDocumento nova() {
        return new EntregaDocumento(UUID.randomUUID(), "a".repeat(64), AGORA, AGORA.plus(Duration.ofDays(7)));
    }

    @Test
    void novoLinkEstaAtivo() {
        assertThat(nova().situacao(AGORA, 5, 5, false)).isEqualTo(SituacaoEntregaDocumento.ATIVO);
    }

    @Test
    void passadoOPrazoExpira() {
        assertThat(nova().situacao(AGORA.plus(Duration.ofDays(7)), 5, 5, false))
                .isEqualTo(SituacaoEntregaDocumento.EXPIRADO);
    }

    @Test
    void limiteDeDownloadsEsgota() {
        EntregaDocumento e = nova();
        e.registrarDownload(AGORA);
        e.registrarDownload(AGORA);
        assertThat(e.situacao(AGORA, 2, 5, false)).isEqualTo(SituacaoEntregaDocumento.ESGOTADO);
    }

    @Test
    void cpfsErradosBloqueiam() {
        EntregaDocumento e = nova();
        e.registrarCpfIncorreto();
        assertThat(e.situacao(AGORA, 5, 1, false)).isEqualTo(SituacaoEntregaDocumento.BLOQUEADO);
    }

    @Test
    void canceladoVemAntesDeTudo() {
        EntregaDocumento e = nova();
        e.registrarCpfIncorreto();
        assertThat(e.situacao(AGORA.plus(Duration.ofDays(30)), 5, 1, true))
                .isEqualTo(SituacaoEntregaDocumento.CANCELADO);
    }
}
