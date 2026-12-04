package br.com.clinicaviene.entity;

import br.com.clinicaviene.enums.SituacaoParcela;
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
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Parcela de boleto à vista ou carnê (CONTEXTO §8.4, D-130): vencimento, valor e quanto já foi pago. */
@Entity
@Table(name = "parcela")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Parcela {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pagamento_id", nullable = false, updatable = false)
    private Pagamento pagamento;

    @Column(nullable = false, updatable = false)
    private short numero;

    @Column(nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(name = "valor_pago", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorPago;

    @Column(nullable = false, updatable = false)
    private LocalDate vencimento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private SituacaoParcela situacao;

    @Column(name = "quitada_em")
    private Instant quitadaEm;

    Parcela(Pagamento pagamento, int numero, BigDecimal valor, LocalDate vencimento) {
        this.id = IdUtils.novoId();
        this.pagamento = pagamento;
        this.numero = (short) numero;
        this.valor = valor;
        this.valorPago = BigDecimal.ZERO.setScale(2);
        this.vencimento = vencimento;
        this.situacao = SituacaoParcela.PENDENTE;
    }

    public BigDecimal saldo() {
        return situacao == SituacaoParcela.PENDENTE ? valor.subtract(valorPago) : BigDecimal.ZERO.setScale(2);
    }

    /** Situação para mostrar: pendente com vencimento passado = atrasada. */
    public SituacaoParcela situacaoEm(LocalDate hoje) {
        return situacao == SituacaoParcela.PENDENTE && vencimento.isBefore(hoje) ? SituacaoParcela.ATRASADA : situacao;
    }

    void pagar(BigDecimal quanto, Instant agora) {
        this.valorPago = valorPago.add(quanto);
        if (valorPago.compareTo(valor) == 0) {
            this.situacao = SituacaoParcela.PAGA;
            this.quitadaEm = agora;
        }
    }

    void cancelar() {
        if (situacao == SituacaoParcela.PENDENTE) {
            this.situacao = SituacaoParcela.CANCELADA;
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Parcela outra && id != null && Objects.equals(id, outra.id);
    }

    @Override
    public int hashCode() {
        return Parcela.class.hashCode();
    }
}
