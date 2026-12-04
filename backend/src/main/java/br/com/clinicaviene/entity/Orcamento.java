package br.com.clinicaviene.entity;

import br.com.clinicaviene.enums.SituacaoOrcamento;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.util.IdUtils;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Orçamento do paciente (CONTEXTO §8.1, D-128). Só muda enquanto aberto; fechado vai para os pagamentos. */
@Entity
@Table(name = "orcamento")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Orcamento {

    @Id
    private UUID id;

    @Column(name = "paciente_id", nullable = false, updatable = false)
    private UUID pacienteId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private SituacaoOrcamento situacao;

    @Column(length = 500)
    private String observacao;

    @Column(name = "criado_por", nullable = false, updatable = false)
    private UUID criadoPor;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    @Column(name = "fechado_por")
    private UUID fechadoPor;

    @Column(name = "fechado_em")
    private Instant fechadoEm;

    @Column(name = "cancelado_por")
    private UUID canceladoPor;

    @Column(name = "cancelado_em")
    private Instant canceladoEm;

    @Column(name = "motivo_cancelamento", length = 300)
    private String motivoCancelamento;

    @Version
    @Column(nullable = false)
    private long versao;

    @OneToMany(mappedBy = "orcamento", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordem")
    private List<ItemOrcamento> itens = new ArrayList<>();

    public Orcamento(UUID pacienteId, String observacao, UUID criadoPor, Instant agora) {
        this.id = IdUtils.novoId();
        this.pacienteId = pacienteId;
        this.situacao = SituacaoOrcamento.ABERTO;
        this.observacao = observacao;
        this.criadoPor = criadoPor;
        this.criadoEm = agora;
        this.atualizadoEm = agora;
    }

    public List<ItemOrcamento> getItens() {
        return Collections.unmodifiableList(itens);
    }

    public ItemOrcamento item(UUID itemId) {
        return itens.stream()
                .filter(i -> i.getId().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new RegraNegocioException("Item não encontrado neste orçamento."));
    }

    public ItemOrcamento adicionarItem(ItemOrcamento.Dados dados, Instant agora) {
        exigirAberto();
        int ordem = itens.stream().mapToInt(ItemOrcamento::getOrdem).max().orElse(0) + 1;
        ItemOrcamento item = new ItemOrcamento(this, ordem, dados);
        itens.add(item);
        this.atualizadoEm = agora;
        return item;
    }

    public void removerItem(UUID itemId, Instant agora) {
        exigirAberto();
        itens.remove(item(itemId));
        this.atualizadoEm = agora;
    }

    public void alterarObservacao(String observacao, Instant agora) {
        exigirAberto();
        this.observacao = observacao;
        this.atualizadoEm = agora;
    }

    public void tocar(Instant agora) {
        this.atualizadoEm = agora;
    }

    /** Fecha (o paciente aceitou): pelo menos um item e nenhum desconto aguardando ou recusado. */
    public void fechar(UUID por, Instant agora) {
        exigirAberto();
        if (itens.isEmpty()) {
            throw new RegraNegocioException("Inclua pelo menos um procedimento antes de fechar o orçamento.");
        }
        if (itens.stream().anyMatch(i -> !i.getDescontoSituacao().liberado())) {
            throw new RegraNegocioException(
                    "Há desconto aguardando a aprovação do MASTER ou recusado: resolva antes de fechar.");
        }
        this.situacao = SituacaoOrcamento.FECHADO;
        this.fechadoPor = por;
        this.fechadoEm = agora;
        this.atualizadoEm = agora;
    }

    public void cancelar(String motivo, UUID por, Instant agora) {
        if (situacao == SituacaoOrcamento.CANCELADO) {
            throw new RegraNegocioException("Este orçamento já está cancelado.");
        }
        this.situacao = SituacaoOrcamento.CANCELADO;
        this.motivoCancelamento = motivo;
        this.canceladoPor = por;
        this.canceladoEm = agora;
        this.atualizadoEm = agora;
    }

    public void exigirAberto() {
        if (situacao != SituacaoOrcamento.ABERTO) {
            throw new RegraNegocioException("Só é possível alterar um orçamento aberto.");
        }
    }

    public BigDecimal totalProcedimentos() {
        return itens.stream().map(ItemOrcamento::getValorProcedimento).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal totalDescontos() {
        return itens.stream().map(ItemOrcamento::getValorDesconto).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal totalFinal() {
        return itens.stream().map(ItemOrcamento::getValorFinal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Orcamento outro && id != null && Objects.equals(id, outro.id);
    }

    @Override
    public int hashCode() {
        return Orcamento.class.hashCode();
    }
}
