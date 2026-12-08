package br.com.clinicaviene.entity;

import br.com.clinicaviene.util.CampoCriptografadoConverter;
import br.com.clinicaviene.util.IdUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/** Adendo a um registro de atendimento (correção/complemento — D-121). Imutável, texto cifrado, com hash. */
@Entity
@Immutable
@Table(name = "adendo_registro")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdendoRegistro {

    @Id
    private UUID id;

    @Column(name = "registro_id", nullable = false, updatable = false)
    private UUID registroId;

    @Column(name = "profissional_id", nullable = false, updatable = false)
    private UUID profissionalId;

    @Convert(converter = CampoCriptografadoConverter.class)
    @Column(nullable = false, updatable = false)
    private String texto;

    @Column(name = "hash_conteudo", nullable = false, length = 64, updatable = false)
    private String hashConteudo;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(length = 45, updatable = false)
    private String ip;

    @Column(length = 300, updatable = false)
    private String dispositivo;

    public AdendoRegistro(
            UUID registroId,
            UUID profissionalId,
            String texto,
            String hashConteudo,
            Instant agora,
            String ip,
            String dispositivo) {
        this.id = IdUtils.novoId();
        this.registroId = registroId;
        this.profissionalId = profissionalId;
        this.texto = texto;
        this.hashConteudo = hashConteudo;
        this.criadoEm = agora;
        this.ip = ip;
        this.dispositivo = dispositivo;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof AdendoRegistro outro)) {
            return false;
        }
        return id != null && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return AdendoRegistro.class.hashCode();
    }
}
