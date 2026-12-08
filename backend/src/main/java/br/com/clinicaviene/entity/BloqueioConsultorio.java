package br.com.clinicaviene.entity;

import br.com.clinicaviene.util.IdUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Consultório fora de uso num período (ex.: manutenção — D-113): ninguém marca nele. Desfazer marca como cancelado;
 * o registro fica.
 */
@Entity
@Table(name = "bloqueio_consultorio")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BloqueioConsultorio {

    @Id
    private UUID id;

    @Column(name = "consultorio_id", nullable = false, updatable = false)
    private UUID consultorioId;

    @Column(nullable = false, updatable = false)
    private Instant inicio;

    @Column(nullable = false, updatable = false)
    private Instant fim;

    @Column(nullable = false, length = 300, updatable = false)
    private String motivo;

    @Column(name = "criado_por", nullable = false, updatable = false)
    private UUID criadoPor;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "cancelado_por")
    private UUID canceladoPor;

    @Column(name = "cancelado_em")
    private Instant canceladoEm;

    public BloqueioConsultorio(
            UUID consultorioId, Instant inicio, Instant fim, String motivo, UUID criadoPor, Instant agora) {
        this.id = IdUtils.novoId();
        this.consultorioId = consultorioId;
        this.inicio = inicio;
        this.fim = fim;
        this.motivo = motivo;
        this.criadoPor = criadoPor;
        this.criadoEm = agora;
    }

    public boolean ativo() {
        return canceladoEm == null;
    }

    public void cancelar(UUID por, Instant agora) {
        this.canceladoPor = por;
        this.canceladoEm = agora;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof BloqueioConsultorio outro)) {
            return false;
        }
        return id != null && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return BloqueioConsultorio.class.hashCode();
    }
}
