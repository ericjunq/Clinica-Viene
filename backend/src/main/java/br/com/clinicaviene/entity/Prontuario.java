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

/** Prontuário do paciente (um por paciente — pertence ao paciente, não ao profissional). Nasce no primeiro registro. */
@Entity
@Immutable
@Table(name = "prontuario")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Prontuario {

    @Id
    private UUID id;

    @Column(name = "paciente_id", nullable = false, updatable = false)
    private UUID pacienteId;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    public Prontuario(UUID pacienteId, Instant agora) {
        this.id = IdUtils.novoId();
        this.pacienteId = pacienteId;
        this.criadoEm = agora;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Prontuario outro)) {
            return false;
        }
        return id != null && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return Prontuario.class.hashCode();
    }
}
