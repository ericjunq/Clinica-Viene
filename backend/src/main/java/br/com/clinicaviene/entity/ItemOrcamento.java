package br.com.clinicaviene.entity;

import br.com.clinicaviene.enums.SituacaoDesconto;
import br.com.clinicaviene.enums.TipoDesconto;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.util.IdUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Item do orçamento: procedimento, profissional, valor e desconto com a situação da aprovação (D-128). */
@Entity
@Table(name = "item_orcamento")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ItemOrcamento {

    /** Dados já conferidos e calculados pelo service. */
    public record Dados(
            UUID categoriaId,
            String descricao,
            UUID profissionalId,
            BigDecimal valorProcedimento,
            TipoDesconto descontoTipo,
            BigDecimal descontoPercentual,
            BigDecimal descontoInformado,
            BigDecimal valorDesconto,
            BigDecimal valorFinal,
            String descontoMotivo,
            SituacaoDesconto descontoSituacao,
            UUID descontoPedidoPor) {}

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "orcamento_id", nullable = false, updatable = false)
    private Orcamento orcamento;

    @Column(nullable = false, updatable = false)
    private short ordem;

    @Column(name = "categoria_id", nullable = false)
    private UUID categoriaId;

    @Column(length = 300)
    private String descricao;

    @Column(name = "profissional_id", nullable = false)
    private UUID profissionalId;

    @Column(name = "valor_procedimento", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorProcedimento;

    @Enumerated(EnumType.STRING)
    @Column(name = "desconto_tipo", length = 15)
    private TipoDesconto descontoTipo;

    @Column(name = "desconto_percentual", precision = 7, scale = 4)
    private BigDecimal descontoPercentual;

    @Column(name = "desconto_informado", precision = 12, scale = 2)
    private BigDecimal descontoInformado;

    @Column(name = "valor_desconto", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorDesconto;

    @Column(name = "valor_final", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorFinal;

    @Column(name = "desconto_motivo", length = 300)
    private String descontoMotivo;

    @Enumerated(EnumType.STRING)
    @Column(name = "desconto_situacao", nullable = false, length = 25)
    private SituacaoDesconto descontoSituacao;

    @Column(name = "desconto_pedido_por")
    private UUID descontoPedidoPor;

    @Column(name = "desconto_decidido_por")
    private UUID descontoDecididoPor;

    @Column(name = "desconto_decidido_em")
    private Instant descontoDecididoEm;

    @Column(name = "desconto_resposta", length = 300)
    private String descontoResposta;

    ItemOrcamento(Orcamento orcamento, int ordem, Dados dados) {
        this.id = IdUtils.novoId();
        this.orcamento = orcamento;
        this.ordem = (short) ordem;
        aplicar(dados);
    }

    /** Troca os dados (só com o orçamento aberto); a decisão anterior sobre o desconto deixa de valer. */
    public void alterar(Dados dados, Instant agora) {
        orcamento.exigirAberto();
        aplicar(dados);
        this.descontoDecididoPor = null;
        this.descontoDecididoEm = null;
        this.descontoResposta = null;
        orcamento.tocar(agora);
    }

    /** O MASTER aprova ou recusa um desconto que aguardava. */
    public void decidirDesconto(boolean aprovado, String resposta, UUID master, Instant agora) {
        orcamento.exigirAberto();
        if (descontoSituacao != SituacaoDesconto.AGUARDANDO_APROVACAO) {
            throw new RegraNegocioException("Este desconto não está aguardando aprovação.");
        }
        this.descontoSituacao = aprovado ? SituacaoDesconto.APROVADO : SituacaoDesconto.RECUSADO;
        this.descontoDecididoPor = master;
        this.descontoDecididoEm = agora;
        this.descontoResposta = resposta;
        orcamento.tocar(agora);
    }

    private void aplicar(Dados d) {
        this.categoriaId = d.categoriaId();
        this.descricao = d.descricao();
        this.profissionalId = d.profissionalId();
        this.valorProcedimento = d.valorProcedimento();
        this.descontoTipo = d.descontoTipo();
        this.descontoPercentual = d.descontoPercentual();
        this.descontoInformado = d.descontoInformado();
        this.valorDesconto = d.valorDesconto();
        this.valorFinal = d.valorFinal();
        this.descontoMotivo = d.descontoMotivo();
        this.descontoSituacao = d.descontoSituacao();
        this.descontoPedidoPor = d.descontoPedidoPor();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof ItemOrcamento outro && id != null && Objects.equals(id, outro.id);
    }

    @Override
    public int hashCode() {
        return ItemOrcamento.class.hashCode();
    }
}
