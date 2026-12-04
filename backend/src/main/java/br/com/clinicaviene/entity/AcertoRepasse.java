package br.com.clinicaviene.entity;

import br.com.clinicaviene.util.IdUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/** Acerto com o profissional (D-131): o valor pago a ele de uma vez (tudo o que estava liberado). Somente inclusão. */
@Entity
@Immutable
@Table(name = "acerto_repasse")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AcertoRepasse {

    @Id
    private UUID id;

    @Column(name = "profissional_id", nullable = false)
    private UUID profissionalId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(length = 300)
    private String observacao;

    @Column(name = "registrado_por", nullable = false)
    private UUID registradoPor;

    @Column(name = "registrado_em", nullable = false)
    private Instant registradoEm;

    public AcertoRepasse(UUID profissionalId, BigDecimal valor, String observacao, UUID registradoPor, Instant agora) {
        this.id = IdUtils.novoId();
        this.profissionalId = profissionalId;
        this.valor = valor;
        this.observacao = observacao;
        this.registradoPor = registradoPor;
        this.registradoEm = agora;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof AcertoRepasse outro && id != null && Objects.equals(id, outro.id);
    }

    @Override
    public int hashCode() {
        return AcertoRepasse.class.hashCode();
    }
}
