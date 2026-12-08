package br.com.clinicaviene.entity;

import br.com.clinicaviene.enums.MomentoRepasse;
import br.com.clinicaviene.enums.SituacaoRepasse;
import br.com.clinicaviene.util.IdUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Parte do profissional num pagamento, por item do orçamento (D-131). Valor = valor CHEIO do procedimento × % do
 * profissional (snapshot do vigente no registro — D-012/D-126) × a fração do orçamento que este pagamento cobre. A
 * clínica arca com o desconto. Liberado conforme o {@link MomentoRepasse}; pago nos acertos. Pagamento cancelado ou
 * estornado cancela o repasse (o liberado zera; o que já foi pago fica como crédito da clínica no próximo acerto).
 */
@Entity
@Table(name = "repasse")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Repasse {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);
    private static final BigDecimal CEM = new BigDecimal("100");

    @Id
    private UUID id;

    @Column(name = "pagamento_id", nullable = false, updatable = false)
    private UUID pagamentoId;

    @Column(name = "item_orcamento_id", nullable = false, updatable = false)
    private UUID itemOrcamentoId;

    @Column(name = "profissional_id", nullable = false, updatable = false)
    private UUID profissionalId;

    @Column(name = "valor_procedimento", nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal valorProcedimento;

    /** Nulo = a categoria não tinha % configurado no registro (repasse zero — configurar e acertar à parte). */
    @Column(name = "percentual_profissional", updatable = false, precision = 7, scale = 4)
    private BigDecimal percentualProfissional;

    @Column(nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private MomentoRepasse momento;

    @Column(name = "valor_liberado", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorLiberado;

    @Column(name = "valor_pago", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorPago;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private SituacaoRepasse situacao;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    @Version
    @Column(nullable = false)
    private long versao;

    /**
     * @param fracao base do pagamento / total do orçamento (o quanto do orçamento este pagamento cobre)
     */
    public Repasse(
            UUID pagamentoId,
            UUID itemOrcamentoId,
            UUID profissionalId,
            BigDecimal valorProcedimento,
            BigDecimal percentualProfissional,
            BigDecimal basePagamento,
            BigDecimal totalOrcamento,
            MomentoRepasse momento,
            Instant agora) {
        this.id = IdUtils.novoId();
        this.pagamentoId = pagamentoId;
        this.itemOrcamentoId = itemOrcamentoId;
        this.profissionalId = profissionalId;
        this.valorProcedimento = valorProcedimento;
        this.percentualProfissional =
                percentualProfissional == null ? null : percentualProfissional.setScale(4, RoundingMode.HALF_EVEN);
        this.valor = calcular(valorProcedimento, percentualProfissional, basePagamento, totalOrcamento);
        this.momento = momento;
        this.valorLiberado = momento == MomentoRepasse.CONFORME_PAGAMENTO ? ZERO : valor;
        this.valorPago = ZERO;
        this.situacao = SituacaoRepasse.ATIVO;
        this.criadoEm = agora;
        this.atualizadoEm = agora;
    }

    /** valor cheio × % × (base / total), meio para o par, 2 casas. */
    static BigDecimal calcular(BigDecimal valorProcedimento, BigDecimal percentual, BigDecimal base, BigDecimal total) {
        if (percentual == null || total.signum() == 0) {
            return ZERO;
        }
        return valorProcedimento
                .multiply(percentual)
                .multiply(base)
                .divide(CEM.multiply(total), 2, RoundingMode.HALF_EVEN);
    }

    /** Conforme o paciente paga: liberado = valor × recebido / cobrado (quitado = valor inteiro). */
    public void acompanharRecebimento(BigDecimal recebido, BigDecimal cobrado, Instant agora) {
        if (situacao != SituacaoRepasse.ATIVO || momento != MomentoRepasse.CONFORME_PAGAMENTO) {
            return;
        }
        this.valorLiberado = recebido.compareTo(cobrado) >= 0
                ? valor
                : valor.multiply(recebido).divide(cobrado, 2, RoundingMode.HALF_EVEN);
        this.atualizadoEm = agora;
    }

    public void cancelar(Instant agora) {
        this.situacao = SituacaoRepasse.CANCELADO;
        this.valorLiberado = ZERO;
        this.atualizadoEm = agora;
    }

    /** Liberado ainda não pago (negativo = foi pago e depois o pagamento foi estornado). */
    public BigDecimal saldo() {
        return valorLiberado.subtract(valorPago);
    }

    /** Acerto: tudo o que estava liberado passa a pago. */
    public void acertar(Instant agora) {
        this.valorPago = valorLiberado;
        this.atualizadoEm = agora;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Repasse outro && id != null && Objects.equals(id, outro.id);
    }

    @Override
    public int hashCode() {
        return Repasse.class.hashCode();
    }
}
