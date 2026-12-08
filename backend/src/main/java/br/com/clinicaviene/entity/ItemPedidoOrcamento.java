package br.com.clinicaviene.entity;

import br.com.clinicaviene.util.IdUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/** Procedimento do pedido de orçamento, copiado do registro de atendimento, com o valor sugerido (D-140). */
@Entity
@Immutable
@Table(name = "item_pedido_orcamento")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ItemPedidoOrcamento {

    @Id
    private UUID id;

    @Column(name = "pedido_id", nullable = false, updatable = false)
    private UUID pedidoId;

    @Column(nullable = false, updatable = false)
    private short ordem;

    @Column(name = "categoria_id", nullable = false, updatable = false)
    private UUID categoriaId;

    @Column(name = "categoria_nome", nullable = false, length = 80, updatable = false)
    private String categoriaNome;

    @Column(nullable = false, length = 500, updatable = false)
    private String descricao;

    @Column(name = "valor_sugerido", precision = 12, scale = 2, updatable = false)
    private BigDecimal valorSugerido;

    public ItemPedidoOrcamento(
            UUID pedidoId,
            short ordem,
            UUID categoriaId,
            String categoriaNome,
            String descricao,
            BigDecimal valorSugerido) {
        this.id = IdUtils.novoId();
        this.pedidoId = pedidoId;
        this.ordem = ordem;
        this.categoriaId = categoriaId;
        this.categoriaNome = categoriaNome;
        this.descricao = descricao;
        this.valorSugerido = valorSugerido == null ? null : valorSugerido.setScale(2, RoundingMode.HALF_EVEN);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ItemPedidoOrcamento outro)) {
            return false;
        }
        return id != null && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return ItemPedidoOrcamento.class.hashCode();
    }
}
