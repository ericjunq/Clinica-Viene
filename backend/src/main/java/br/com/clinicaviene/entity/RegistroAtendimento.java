package br.com.clinicaviene.entity;

import br.com.clinicaviene.enums.AlertaFicha;
import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.util.CampoCriptografadoConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/**
 * Registro de um atendimento no prontuário (D-116, D-121): imutável, conteúdo cifrado (JSON com os campos da área
 * que valiam na hora e o texto) e hash SHA-256 conferido a cada leitura. Correção só por {@link AdendoRegistro}.
 */
@Entity
@Immutable
@Table(name = "registro_atendimento")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RegistroAtendimento {

    @Id
    private UUID id;

    @Column(name = "prontuario_id", nullable = false, updatable = false)
    private UUID prontuarioId;

    @Column(name = "paciente_id", nullable = false, updatable = false)
    private UUID pacienteId;

    @Column(name = "profissional_id", nullable = false, updatable = false)
    private UUID profissionalId;

    @Enumerated(EnumType.STRING)
    @Column(name = "area_atuacao", nullable = false, length = 30, updatable = false)
    private AreaAtuacao areaAtuacao;

    @Column(name = "agendamento_id", updatable = false)
    private UUID agendamentoId;

    @Column(name = "configuracao_id", updatable = false)
    private UUID configuracaoId;

    @Convert(converter = CampoCriptografadoConverter.class)
    @Column(nullable = false, updatable = false)
    private String conteudo;

    @Column(name = "hash_conteudo", nullable = false, length = 64, updatable = false)
    private String hashConteudo;

    @Enumerated(EnumType.STRING)
    @Column(name = "alerta_ficha", length = 30, updatable = false)
    private AlertaFicha alertaFicha;

    @Column(name = "atendido_em", nullable = false, updatable = false)
    private Instant atendidoEm;

    @Column(name = "assinado_em", nullable = false, updatable = false)
    private Instant assinadoEm;

    @Column(length = 45, updatable = false)
    private String ip;

    @Column(length = 300, updatable = false)
    private String dispositivo;

    @Builder
    private RegistroAtendimento(
            UUID id,
            UUID prontuarioId,
            UUID pacienteId,
            UUID profissionalId,
            AreaAtuacao areaAtuacao,
            UUID agendamentoId,
            UUID configuracaoId,
            String conteudo,
            String hashConteudo,
            AlertaFicha alertaFicha,
            Instant atendidoEm,
            Instant assinadoEm,
            String ip,
            String dispositivo) {
        this.id = id;
        this.prontuarioId = prontuarioId;
        this.pacienteId = pacienteId;
        this.profissionalId = profissionalId;
        this.areaAtuacao = areaAtuacao;
        this.agendamentoId = agendamentoId;
        this.configuracaoId = configuracaoId;
        this.conteudo = conteudo;
        this.hashConteudo = hashConteudo;
        this.alertaFicha = alertaFicha;
        this.atendidoEm = atendidoEm;
        this.assinadoEm = assinadoEm;
        this.ip = ip;
        this.dispositivo = dispositivo;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RegistroAtendimento outro)) {
            return false;
        }
        return id != null && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return RegistroAtendimento.class.hashCode();
    }
}
