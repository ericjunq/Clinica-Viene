package br.com.clinicaviene.entity;

import br.com.clinicaviene.enums.OrigemVinculo;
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
 * Vínculo profissional↔paciente (D-004, D-088, D-118): enquanto ativo, o profissional lê a ficha de saúde e o
 * prontuário do paciente. Nunca é apagado; encerrar só preenche o fim.
 */
@Entity
@Table(name = "vinculo_profissional_paciente")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VinculoProfissionalPaciente {

    @Id
    private UUID id;

    @Column(name = "paciente_id", nullable = false, updatable = false)
    private UUID pacienteId;

    @Column(name = "profissional_id", nullable = false, updatable = false)
    private UUID profissionalId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15, updatable = false)
    private OrigemVinculo origem;

    @Column(nullable = false, updatable = false)
    private Instant inicio;

    @Column(name = "criado_por", nullable = false, updatable = false)
    private UUID criadoPor;

    @Column(nullable = false, length = 300, updatable = false)
    private String motivo;

    @Column(name = "vinculo_anterior_id", updatable = false)
    private UUID vinculoAnteriorId;

    private Instant fim;

    /** Vazio com fim preenchido: encerrado automaticamente (inatividade). */
    @Column(name = "encerrado_por")
    private UUID encerradoPor;

    @Column(name = "motivo_encerramento", length = 300)
    private String motivoEncerramento;

    @Version
    private long versao;

    public VinculoProfissionalPaciente(
            UUID pacienteId,
            UUID profissionalId,
            OrigemVinculo origem,
            String motivo,
            UUID vinculoAnteriorId,
            UUID criadoPor,
            Instant agora) {
        this.id = IdUtils.novoId();
        this.pacienteId = pacienteId;
        this.profissionalId = profissionalId;
        this.origem = origem;
        this.motivo = motivo;
        this.vinculoAnteriorId = vinculoAnteriorId;
        this.criadoPor = criadoPor;
        this.inicio = agora;
    }

    public boolean ativo() {
        return fim == null;
    }

    /** {@code por} nulo: encerramento automático. */
    public void encerrar(UUID por, String motivoEncerramento, Instant agora) {
        if (!ativo()) {
            throw new RegraNegocioException("Este vínculo já foi encerrado.");
        }
        this.fim = agora;
        this.encerradoPor = por;
        this.motivoEncerramento = motivoEncerramento;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof VinculoProfissionalPaciente outro)) {
            return false;
        }
        return id != null && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return VinculoProfissionalPaciente.class.hashCode();
    }
}
