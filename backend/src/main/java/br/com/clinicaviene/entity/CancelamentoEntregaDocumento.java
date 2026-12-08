package br.com.clinicaviene.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/** Cancelamento de um link de download (D-141): quem cancelou, quando e por quê. Somente inclusão. */
@Entity
@Immutable
@Table(name = "cancelamento_entrega_documento")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CancelamentoEntregaDocumento {

    @Id
    @Column(name = "entrega_id")
    private UUID entregaId;

    @Column(nullable = false, length = 300)
    private String motivo;

    @Column(name = "cancelado_por", nullable = false)
    private UUID canceladoPor;

    @Column(name = "cancelado_em", nullable = false)
    private Instant canceladoEm;

    public CancelamentoEntregaDocumento(UUID entregaId, String motivo, UUID canceladoPor, Instant agora) {
        this.entregaId = entregaId;
        this.motivo = motivo;
        this.canceladoPor = canceladoPor;
        this.canceladoEm = agora;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof CancelamentoEntregaDocumento outro
                && entregaId != null
                && Objects.equals(entregaId, outro.entregaId);
    }

    @Override
    public int hashCode() {
        return CancelamentoEntregaDocumento.class.hashCode();
    }
}
