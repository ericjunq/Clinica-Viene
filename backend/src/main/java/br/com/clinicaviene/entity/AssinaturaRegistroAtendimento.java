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
import org.hibernate.annotations.Immutable;

/** Liga o registro de atendimento ao PDF assinado pelo paciente (D-136). Somente inclusão, um por registro. */
@Entity
@Immutable
@Table(name = "assinatura_registro_atendimento")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AssinaturaRegistroAtendimento {

    @Id
    private UUID id;

    @Column(name = "registro_id", nullable = false, updatable = false)
    private UUID registroId;

    @Column(name = "documento_id", nullable = false, updatable = false)
    private UUID documentoId;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    public AssinaturaRegistroAtendimento(UUID registroId, UUID documentoId, Instant agora) {
        this.id = IdUtils.novoId();
        this.registroId = registroId;
        this.documentoId = documentoId;
        this.criadoEm = agora;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof AssinaturaRegistroAtendimento outra)) {
            return false;
        }
        return id != null && id.equals(outra.id);
    }

    @Override
    public int hashCode() {
        return AssinaturaRegistroAtendimento.class.hashCode();
    }
}
