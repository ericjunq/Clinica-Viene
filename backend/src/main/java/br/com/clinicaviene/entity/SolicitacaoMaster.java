package br.com.clinicaviene.entity;

import br.com.clinicaviene.enums.SituacaoSolicitacaoMaster;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.util.CampoCriptografadoConverter;
import br.com.clinicaviene.util.IdUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Pedido de um MASTER para o DEV criar outro MASTER (D-114). Nunca é apagado; só muda de situação. */
@Entity
@Table(name = "solicitacao_master")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SolicitacaoMaster {

    @Id
    private UUID id;

    @Column(name = "nome_completo", nullable = false, length = 150, updatable = false)
    private String nomeCompleto;

    /** CPF cifrado (AES-GCM — D-052). Só dígitos. */
    @Convert(converter = CampoCriptografadoConverter.class)
    @Column(nullable = false, updatable = false)
    private String cpf;

    @Column(name = "cpf_hash", nullable = false, length = 64, updatable = false)
    private String cpfHash;

    @Column(nullable = false, length = 254, updatable = false)
    private String email;

    @Column(length = 20, updatable = false)
    private String telefone;

    @Column(nullable = false, length = 500, updatable = false)
    private String justificativa;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private SituacaoSolicitacaoMaster situacao;

    @Column(name = "solicitado_por", nullable = false, updatable = false)
    private UUID solicitadoPor;

    @Column(name = "solicitado_em", nullable = false, updatable = false)
    private Instant solicitadoEm;

    @Column(name = "respondido_por")
    private UUID respondidoPor;

    @Column(name = "respondido_em")
    private Instant respondidoEm;

    @Column(name = "resposta_motivo", length = 300)
    private String respostaMotivo;

    @Column(name = "usuario_criado_id")
    private UUID usuarioCriadoId;

    @Version
    @Column(nullable = false)
    private long versao;

    public SolicitacaoMaster(
            String nomeCompleto,
            String cpf,
            String cpfHash,
            String email,
            String telefone,
            String justificativa,
            UUID solicitadoPor,
            Instant agora) {
        this.id = IdUtils.novoId();
        this.nomeCompleto = nomeCompleto;
        this.cpf = cpf;
        this.cpfHash = cpfHash;
        this.email = email;
        this.telefone = telefone;
        this.justificativa = justificativa;
        this.situacao = SituacaoSolicitacaoMaster.PENDENTE;
        this.solicitadoPor = solicitadoPor;
        this.solicitadoEm = agora;
    }

    public void atender(UUID dev, UUID usuarioCriado, Instant agora) {
        responder(SituacaoSolicitacaoMaster.ATENDIDA, dev, null, agora);
        this.usuarioCriadoId = usuarioCriado;
    }

    public void recusar(UUID dev, String motivo, Instant agora) {
        responder(SituacaoSolicitacaoMaster.RECUSADA, dev, motivo, agora);
    }

    public void cancelar(UUID master, Instant agora) {
        responder(SituacaoSolicitacaoMaster.CANCELADA, master, null, agora);
    }

    private void responder(SituacaoSolicitacaoMaster nova, UUID por, String motivo, Instant agora) {
        if (situacao != SituacaoSolicitacaoMaster.PENDENTE) {
            throw new RegraNegocioException("Esta solicitação já foi respondida ou cancelada.");
        }
        this.situacao = nova;
        this.respondidoPor = por;
        this.respondidoEm = agora;
        this.respostaMotivo = motivo;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof SolicitacaoMaster outra && id != null && Objects.equals(id, outra.id);
    }

    @Override
    public int hashCode() {
        return SolicitacaoMaster.class.hashCode();
    }
}
