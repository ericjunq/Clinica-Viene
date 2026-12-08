package br.com.clinicaviene.entity;

import br.com.clinicaviene.dto.CamposProntuario;
import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.util.IdUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/**
 * Uma versão da configuração do prontuário de uma área (D-116, D-120). Somente inclusão: cada alteração do MASTER é
 * uma nova linha e vale a mais recente.
 */
@Entity
@Immutable
@Table(name = "configuracao_prontuario")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConfiguracaoProntuario {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "area_atuacao", nullable = false, length = 30, updatable = false)
    private AreaAtuacao areaAtuacao;

    @Column(name = "campo_queixa", nullable = false, updatable = false)
    private boolean campoQueixa;

    @Column(name = "campo_evolucao", nullable = false, updatable = false)
    private boolean campoEvolucao;

    @Column(name = "campo_conduta", nullable = false, updatable = false)
    private boolean campoConduta;

    @Column(name = "campo_procedimentos", nullable = false, updatable = false)
    private boolean campoProcedimentos;

    @Column(name = "campo_dente_regiao", nullable = false, updatable = false)
    private boolean campoDenteRegiao;

    @Column(name = "campo_encaminhamento", nullable = false, updatable = false)
    private boolean campoEncaminhamento;

    @Column(name = "sigilo_reforcado", nullable = false, updatable = false)
    private boolean sigiloReforcado;

    @Column(name = "emergencia_permitida", nullable = false, updatable = false)
    private boolean emergenciaPermitida;

    @Column(name = "criado_por", nullable = false, updatable = false)
    private UUID criadoPor;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    public ConfiguracaoProntuario(AreaAtuacao area, CamposProntuario c, UUID criadoPor, Instant agora) {
        this.id = IdUtils.novoId();
        this.areaAtuacao = area;
        this.campoQueixa = c.queixa();
        this.campoEvolucao = c.evolucao();
        this.campoConduta = c.conduta();
        this.campoProcedimentos = c.procedimentos();
        this.campoDenteRegiao = c.denteRegiao();
        this.campoEncaminhamento = c.encaminhamento();
        this.sigiloReforcado = c.sigiloReforcado();
        this.emergenciaPermitida = c.emergenciaPermitida();
        this.criadoPor = criadoPor;
        this.criadoEm = agora;
    }

    public CamposProntuario campos() {
        return new CamposProntuario(
                campoQueixa,
                campoEvolucao,
                campoConduta,
                campoProcedimentos,
                campoDenteRegiao,
                campoEncaminhamento,
                sigiloReforcado,
                emergenciaPermitida);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ConfiguracaoProntuario outra)) {
            return false;
        }
        return id != null && id.equals(outra.id);
    }

    @Override
    public int hashCode() {
        return ConfiguracaoProntuario.class.hashCode();
    }
}
