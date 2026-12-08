package br.com.clinicaviene.entity;

import br.com.clinicaviene.enums.TipoLancamento;
import br.com.clinicaviene.util.IdUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/** Dinheiro que entrou (recebimento) ou foi devolvido (estorno) num pagamento — somente inclusão (D-130). */
@Entity
@Immutable
@Table(name = "lancamento_pagamento")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LancamentoPagamento {

    @Id
    private UUID id;

    @Column(name = "pagamento_id", nullable = false)
    private UUID pagamentoId;

    @Column(name = "parcela_id")
    private UUID parcelaId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private TipoLancamento tipo;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(length = 300)
    private String observacao;

    @Column(name = "registrado_por", nullable = false)
    private UUID registradoPor;

    @Column(name = "registrado_em", nullable = false)
    private Instant registradoEm;

    public LancamentoPagamento(
            UUID pagamentoId,
            UUID parcelaId,
            TipoLancamento tipo,
            BigDecimal valor,
            String observacao,
            UUID registradoPor,
            Instant registradoEm) {
        this.id = IdUtils.novoId();
        this.pagamentoId = pagamentoId;
        this.parcelaId = parcelaId;
        this.tipo = tipo;
        this.valor = valor;
        this.observacao = observacao;
        this.registradoPor = registradoPor;
        this.registradoEm = registradoEm;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof LancamentoPagamento outro && id != null && Objects.equals(id, outro.id);
    }

    @Override
    public int hashCode() {
        return LancamentoPagamento.class.hashCode();
    }
}
