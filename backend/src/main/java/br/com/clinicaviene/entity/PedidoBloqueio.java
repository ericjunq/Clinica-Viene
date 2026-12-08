package br.com.clinicaviene.entity;

import br.com.clinicaviene.enums.SituacaoPedidoBloqueio;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.util.IdUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Pedido da recepção para bloquear um horário do profissional (D-113). Fica pendente até o profissional aprovar (vira
 * uma ausência) ou recusar; quem pediu pode cancelar enquanto estiver pendente. Nunca é apagado.
 */
@Entity
@Table(name = "pedido_bloqueio")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PedidoBloqueio {

    @Id
    private UUID id;

    @Column(name = "profissional_id", nullable = false, updatable = false)
    private UUID profissionalId;

    /** Vazio = todos os consultórios. */
    @Column(name = "consultorio_id", updatable = false)
    private UUID consultorioId;

    @Column(nullable = false, updatable = false)
    private Instant inicio;

    @Column(nullable = false, updatable = false)
    private Instant fim;

    @Column(nullable = false, length = 300, updatable = false)
    private String motivo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private SituacaoPedidoBloqueio situacao;

    @Column(name = "pedido_por", nullable = false, updatable = false)
    private UUID pedidoPor;

    @Column(name = "pedido_em", nullable = false, updatable = false)
    private Instant pedidoEm;

    @Column(name = "respondido_por")
    private UUID respondidoPor;

    @Column(name = "respondido_em")
    private Instant respondidoEm;

    @Column(name = "resposta_motivo", length = 300)
    private String respostaMotivo;

    @Column(name = "excecao_id")
    private UUID excecaoId;

    @Version
    private long versao;

    public PedidoBloqueio(
            UUID profissionalId,
            UUID consultorioId,
            Instant inicio,
            Instant fim,
            String motivo,
            UUID pedidoPor,
            Instant agora) {
        this.id = IdUtils.novoId();
        this.profissionalId = profissionalId;
        this.consultorioId = consultorioId;
        this.inicio = inicio;
        this.fim = fim;
        this.motivo = motivo;
        this.situacao = SituacaoPedidoBloqueio.PENDENTE;
        this.pedidoPor = pedidoPor;
        this.pedidoEm = agora;
    }

    public void aprovar(UUID por, UUID excecaoCriada, Instant agora) {
        responder(SituacaoPedidoBloqueio.APROVADO, por, null, agora);
        this.excecaoId = excecaoCriada;
    }

    public void recusar(UUID por, String motivoResposta, Instant agora) {
        responder(SituacaoPedidoBloqueio.RECUSADO, por, motivoResposta, agora);
    }

    public void cancelar(UUID por, Instant agora) {
        responder(SituacaoPedidoBloqueio.CANCELADO, por, null, agora);
    }

    private void responder(SituacaoPedidoBloqueio nova, UUID por, String motivoResposta, Instant agora) {
        if (situacao != SituacaoPedidoBloqueio.PENDENTE) {
            throw new RegraNegocioException("Este pedido de bloqueio já foi respondido ou cancelado.");
        }
        this.situacao = nova;
        this.respondidoPor = por;
        this.respondidoEm = agora;
        this.respostaMotivo = motivoResposta;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PedidoBloqueio outro)) {
            return false;
        }
        return id != null && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return PedidoBloqueio.class.hashCode();
    }
}
