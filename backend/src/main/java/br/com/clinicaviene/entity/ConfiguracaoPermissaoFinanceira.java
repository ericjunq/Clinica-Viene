package br.com.clinicaviene.entity;

import br.com.clinicaviene.util.IdUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/** Permissões do financeiro (D-131): a recepção (ADMIN) pode estornar? Vale a gravada por último. Somente inclusão. */
@Entity
@Immutable
@Table(name = "configuracao_permissao_financeira")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConfiguracaoPermissaoFinanceira {

    @Id
    private UUID id;

    @Column(name = "admin_pode_estornar", nullable = false)
    private boolean adminPodeEstornar;

    @Column(name = "criado_por", nullable = false)
    private UUID criadoPor;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    public ConfiguracaoPermissaoFinanceira(boolean adminPodeEstornar, UUID criadoPor, Instant agora) {
        this.id = IdUtils.novoId();
        this.adminPodeEstornar = adminPodeEstornar;
        this.criadoPor = criadoPor;
        this.criadoEm = agora;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof ConfiguracaoPermissaoFinanceira outra && id != null && Objects.equals(id, outra.id);
    }

    @Override
    public int hashCode() {
        return ConfiguracaoPermissaoFinanceira.class.hashCode();
    }
}
