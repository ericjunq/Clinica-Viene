package br.com.clinicaviene.entity;

import br.com.clinicaviene.util.IdUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/** % do profissional numa categoria de procedimento a partir de uma data (D-126). % clínica = 100 − %. */
@Entity
@Immutable
@Table(name = "configuracao_repasse")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConfiguracaoRepasse {

    @Id
    private UUID id;

    @Column(name = "categoria_id", nullable = false)
    private UUID categoriaId;

    @Column(name = "percentual_profissional", nullable = false, precision = 7, scale = 4)
    private BigDecimal percentualProfissional;

    @Column(name = "vigencia_inicio", nullable = false)
    private LocalDate vigenciaInicio;

    @Column(name = "criado_por", nullable = false)
    private UUID criadoPor;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    public ConfiguracaoRepasse(
            UUID categoriaId,
            BigDecimal percentualProfissional,
            LocalDate vigenciaInicio,
            UUID criadoPor,
            Instant agora) {
        this.id = IdUtils.novoId();
        this.categoriaId = categoriaId;
        this.percentualProfissional = percentualProfissional.setScale(4, RoundingMode.HALF_EVEN);
        this.vigenciaInicio = vigenciaInicio;
        this.criadoPor = criadoPor;
        this.criadoEm = agora;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof ConfiguracaoRepasse outra && id != null && Objects.equals(id, outra.id);
    }

    @Override
    public int hashCode() {
        return ConfiguracaoRepasse.class.hashCode();
    }
}
