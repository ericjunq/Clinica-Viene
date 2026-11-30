package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.BloqueioConsultorio;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BloqueioConsultorioRepository extends JpaRepository<BloqueioConsultorio, UUID> {

    /** Bloqueios ativos (de qualquer consultório) que tocam [de, ate), por início. */
    @Query("""
            select b from BloqueioConsultorio b
            where b.canceladoEm is null
              and b.inicio < :ate and b.fim > :de
            order by b.inicio""")
    List<BloqueioConsultorio> ativosEntre(@Param("de") Instant de, @Param("ate") Instant ate);
}
