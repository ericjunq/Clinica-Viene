package br.com.clinicaviene.entity;

import br.com.clinicaviene.enums.SituacaoConferencia;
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
import org.hibernate.annotations.Immutable;

/** Conferência do MASTER sobre um acesso de emergência (D-125). Uma por acesso, somente inclusão. */
@Entity
@Immutable
@Table(name = "conferencia_acesso_emergencia")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConferenciaAcessoEmergencia {

    @Id
    private UUID id;

    @Column(name = "acesso_id", nullable = false, updatable = false)
    private UUID acessoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private SituacaoConferencia situacao;

    @Column(length = 1000, updatable = false)
    private String comentario;

    @Column(name = "conferido_por", nullable = false, updatable = false)
    private UUID conferidoPor;

    @Column(name = "conferido_em", nullable = false, updatable = false)
    private Instant conferidoEm;

    public ConferenciaAcessoEmergencia(
            UUID acessoId, SituacaoConferencia situacao, String comentario, UUID conferidoPor, Instant agora) {
        this.id = IdUtils.novoId();
        this.acessoId = acessoId;
        this.situacao = situacao;
        this.comentario = comentario;
        this.conferidoPor = conferidoPor;
        this.conferidoEm = agora;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ConferenciaAcessoEmergencia outra)) {
            return false;
        }
        return id != null && id.equals(outra.id);
    }

    @Override
    public int hashCode() {
        return ConferenciaAcessoEmergencia.class.hashCode();
    }
}
