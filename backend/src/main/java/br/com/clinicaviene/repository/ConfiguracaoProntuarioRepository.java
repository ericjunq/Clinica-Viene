package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.ConfiguracaoProntuario;
import br.com.clinicaviene.enums.AreaAtuacao;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConfiguracaoProntuarioRepository extends JpaRepository<ConfiguracaoProntuario, UUID> {

    /** A vigente: a mais recente da área. */
    Optional<ConfiguracaoProntuario> findFirstByAreaAtuacaoOrderByCriadoEmDesc(AreaAtuacao area);
}
