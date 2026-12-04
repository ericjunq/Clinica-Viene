package br.com.clinicaviene.entity;

import br.com.clinicaviene.enums.FormaPagamento;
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
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/** Taxa de uma forma de pagamento/nº de parcelas a partir de uma data (D-126). Somente inclusão. */
@Entity
@Immutable
@Table(name = "configuracao_taxa")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConfiguracaoTaxa {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FormaPagamento forma;

    @Column(nullable = false)
    private short parcelas;

    /** Percentual (ex.: 6.1200 = 6,12%). */
    @Column(nullable = false, precision = 7, scale = 4)
    private BigDecimal percentual;

    @Column(name = "valor_fixo", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorFixo;

    @Column(length = 80)
    private String provedor;

    @Column(name = "vigencia_inicio", nullable = false)
    private LocalDate vigenciaInicio;

    @Column(name = "criado_por", nullable = false)
    private UUID criadoPor;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    public ConfiguracaoTaxa(
            FormaPagamento forma,
            int parcelas,
            BigDecimal percentual,
            BigDecimal valorFixo,
            String provedor,
            LocalDate vigenciaInicio,
            UUID criadoPor,
            Instant agora) {
        this.id = IdUtils.novoId();
        this.forma = forma;
        this.parcelas = (short) parcelas;
        // mesma escala das colunas (NUMERIC(7,4) e (12,2)): a resposta logo após gravar já sai igual à lida do banco
        this.percentual = percentual.setScale(4, RoundingMode.HALF_EVEN);
        this.valorFixo = valorFixo.setScale(2, RoundingMode.HALF_EVEN);
        this.provedor = provedor;
        this.vigenciaInicio = vigenciaInicio;
        this.criadoPor = criadoPor;
        this.criadoEm = agora;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof ConfiguracaoTaxa outra && id != null && Objects.equals(id, outra.id);
    }

    @Override
    public int hashCode() {
        return ConfiguracaoTaxa.class.hashCode();
    }
}
