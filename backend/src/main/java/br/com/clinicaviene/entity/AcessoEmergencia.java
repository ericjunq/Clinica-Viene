package br.com.clinicaviene.entity;

import br.com.clinicaviene.util.CampoCriptografadoConverter;
import br.com.clinicaviene.util.IdUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/**
 * Acesso de emergência ao prontuário (D-007, D-122): profissional sem vínculo, justificativa cifrada, prazo. Somente
 * inclusão — vence sozinho em {@code fim}.
 */
@Entity
@Immutable
@Table(name = "acesso_emergencia")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AcessoEmergencia {

    @Id
    private UUID id;

    @Column(name = "paciente_id", nullable = false, updatable = false)
    private UUID pacienteId;

    @Column(name = "profissional_id", nullable = false, updatable = false)
    private UUID profissionalId;

    @Convert(converter = CampoCriptografadoConverter.class)
    @Column(nullable = false, updatable = false)
    private String justificativa;

    @Column(nullable = false, updatable = false)
    private Instant inicio;

    @Column(nullable = false, updatable = false)
    private Instant fim;

    @Column(length = 45, updatable = false)
    private String ip;

    @Column(length = 300, updatable = false)
    private String dispositivo;

    public AcessoEmergencia(
            UUID pacienteId,
            UUID profissionalId,
            String justificativa,
            Instant inicio,
            Instant fim,
            String ip,
            String dispositivo) {
        this.id = IdUtils.novoId();
        this.pacienteId = pacienteId;
        this.profissionalId = profissionalId;
        this.justificativa = justificativa;
        this.inicio = inicio;
        this.fim = fim;
        this.ip = ip;
        this.dispositivo = dispositivo;
    }

    public boolean vigente(Instant agora) {
        return !agora.isBefore(inicio) && agora.isBefore(fim);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof AcessoEmergencia outro)) {
            return false;
        }
        return id != null && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return AcessoEmergencia.class.hashCode();
    }
}
