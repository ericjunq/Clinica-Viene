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

/** "Revisei a ficha de saúde com o paciente" (D-025, D-118): registro explícito, somente inclusão. */
@Entity
@Immutable
@Table(name = "revisao_anamnese")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RevisaoAnamnese {

    @Id
    private UUID id;

    @Column(name = "ficha_id", nullable = false, updatable = false)
    private UUID fichaId;

    @Column(name = "profissional_id", nullable = false, updatable = false)
    private UUID profissionalId;

    @Column(name = "agendamento_id", updatable = false)
    private UUID agendamentoId;

    @Column(name = "revisada_em", nullable = false, updatable = false)
    private Instant revisadaEm;

    public RevisaoAnamnese(UUID fichaId, UUID profissionalId, UUID agendamentoId, Instant agora) {
        this.id = IdUtils.novoId();
        this.fichaId = fichaId;
        this.profissionalId = profissionalId;
        this.agendamentoId = agendamentoId;
        this.revisadaEm = agora;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RevisaoAnamnese outra)) {
            return false;
        }
        return id != null && id.equals(outra.id);
    }

    @Override
    public int hashCode() {
        return RevisaoAnamnese.class.hashCode();
    }
}
