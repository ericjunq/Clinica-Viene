package br.com.clinicaviene.entity;

import br.com.clinicaviene.enums.ModoCalculo;
import br.com.clinicaviene.enums.MomentoRepasseCarne;
import br.com.clinicaviene.util.IdUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/** Configurações gerais do financeiro (D-126); vale a gravada por último. Somente inclusão. */
@Entity
@Immutable
@Table(name = "configuracao_financeira")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConfiguracaoFinanceira {

    @Id
    private UUID id;

    @Column(name = "limite_desconto_percentual", nullable = false, precision = 7, scale = 4)
    private BigDecimal limiteDescontoPercentual;

    @Enumerated(EnumType.STRING)
    @Column(name = "modo_calculo", nullable = false, length = 20)
    private ModoCalculo modoCalculo;

    @Enumerated(EnumType.STRING)
    @Column(name = "momento_repasse_carne", nullable = false, length = 20)
    private MomentoRepasseCarne momentoRepasseCarne;

    @Column(name = "juros_carne_mensal", nullable = false, precision = 7, scale = 4)
    private BigDecimal jurosCarneMensal;

    @Column(name = "criado_por", nullable = false)
    private UUID criadoPor;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    public ConfiguracaoFinanceira(
            BigDecimal limiteDescontoPercentual,
            ModoCalculo modoCalculo,
            MomentoRepasseCarne momentoRepasseCarne,
            BigDecimal jurosCarneMensal,
            UUID criadoPor,
            Instant agora) {
        this.id = IdUtils.novoId();
        this.limiteDescontoPercentual = limiteDescontoPercentual.setScale(4, RoundingMode.HALF_EVEN);
        this.modoCalculo = modoCalculo;
        this.momentoRepasseCarne = momentoRepasseCarne;
        this.jurosCarneMensal = jurosCarneMensal.setScale(4, RoundingMode.HALF_EVEN);
        this.criadoPor = criadoPor;
        this.criadoEm = agora;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof ConfiguracaoFinanceira outra && id != null && Objects.equals(id, outra.id);
    }

    @Override
    public int hashCode() {
        return ConfiguracaoFinanceira.class.hashCode();
    }
}
