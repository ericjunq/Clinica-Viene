package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.ConferenciaAcessoEmergencia;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConferenciaAcessoEmergenciaRepository extends JpaRepository<ConferenciaAcessoEmergencia, UUID> {

    List<ConferenciaAcessoEmergencia> findByAcessoIdIn(Collection<UUID> acessoIds);

    boolean existsByAcessoId(UUID acessoId);
}
