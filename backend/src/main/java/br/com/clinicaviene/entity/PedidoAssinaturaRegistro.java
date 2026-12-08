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
 * Link para o paciente assinar o registro de procedimento depois (D-135, D-137). Uso único, com prazo e limite de CPF
 * errado; gerar outro cancela este.
 */
@Entity
@Table(name = "pedido_assinatura_registro")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PedidoAssinaturaRegistro {

    @Id
    private UUID id;

    @Column(name = "registro_id", nullable = false, updatable = false)
    private UUID registroId;

    @Column(name = "token_hash", nullable = false, length = 64, updatable = false)
    private String tokenHash;

    @Column(name = "criado_por", nullable = false, updatable = false)
    private UUID criadoPor;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "expira_em", nullable = false, updatable = false)
    private Instant expiraEm;

    @Column(name = "enviado_para", length = 120, updatable = false)
    private String enviadoPara;

    @Column(name = "tentativas_cpf", nullable = false)
    private int tentativasCpf;

    @Column(name = "usado_em")
    private Instant usadoEm;

    @Column(name = "cancelado_em")
    private Instant canceladoEm;

    public PedidoAssinaturaRegistro(
            UUID registroId, String tokenHash, UUID criadoPor, Instant agora, Instant expiraEm, String enviadoPara) {
        this.id = IdUtils.novoId();
        this.registroId = registroId;
        this.tokenHash = tokenHash;
        this.criadoPor = criadoPor;
        this.criadoEm = agora;
        this.expiraEm = expiraEm;
        this.enviadoPara = enviadoPara;
        this.tentativasCpf = 0;
    }

    public boolean utilizavel(Instant agora, int maximoTentativasCpf) {
        return usadoEm == null
                && canceladoEm == null
                && agora.isBefore(expiraEm)
                && tentativasCpf < maximoTentativasCpf;
    }

    public void registrarCpfIncorreto() {
        tentativasCpf++;
    }

    public void marcarUsado(Instant agora) {
        usadoEm = agora;
    }

    public void cancelar(Instant agora) {
        if (usadoEm == null && canceladoEm == null) {
            canceladoEm = agora;
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PedidoAssinaturaRegistro outro)) {
            return false;
        }
        return id != null && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return PedidoAssinaturaRegistro.class.hashCode();
    }
}
