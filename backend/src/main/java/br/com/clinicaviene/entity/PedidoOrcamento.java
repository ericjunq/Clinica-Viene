package br.com.clinicaviene.entity;

import br.com.clinicaviene.enums.SituacaoPedidoOrcamento;
import br.com.clinicaviene.exceptions.ConflitoException;
import br.com.clinicaviene.util.IdUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Pedido de orçamento que o profissional envia à recepção a partir do registro de atendimento (D-140). */
@Entity
@Table(name = "pedido_orcamento")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PedidoOrcamento {

    @Id
    private UUID id;

    @Column(name = "paciente_id", nullable = false, updatable = false)
    private UUID pacienteId;

    @Column(name = "profissional_id", nullable = false, updatable = false)
    private UUID profissionalId;

    @Column(name = "registro_id", nullable = false, updatable = false)
    private UUID registroId;

    @Column(name = "enviado_em", nullable = false, updatable = false)
    private Instant enviadoEm;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SituacaoPedidoOrcamento situacao;

    @Column(name = "orcamento_id")
    private UUID orcamentoId;

    @Column(name = "atendido_por")
    private UUID atendidoPor;

    @Column(name = "atendido_em")
    private Instant atendidoEm;

    public PedidoOrcamento(UUID pacienteId, UUID profissionalId, UUID registroId, Instant agora) {
        this.id = IdUtils.novoId();
        this.pacienteId = pacienteId;
        this.profissionalId = profissionalId;
        this.registroId = registroId;
        this.enviadoEm = agora;
        this.situacao = SituacaoPedidoOrcamento.PENDENTE;
    }

    public void atender(UUID orcamentoId, UUID atendidoPor, Instant agora) {
        if (situacao != SituacaoPedidoOrcamento.PENDENTE) {
            throw new ConflitoException("Este pedido já virou orçamento.");
        }
        this.situacao = SituacaoPedidoOrcamento.ATENDIDO;
        this.orcamentoId = orcamentoId;
        this.atendidoPor = atendidoPor;
        this.atendidoEm = agora;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PedidoOrcamento outro)) {
            return false;
        }
        return id != null && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return PedidoOrcamento.class.hashCode();
    }
}
