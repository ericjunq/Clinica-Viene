package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.RevisaoAnamnese;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Revisões da ficha de saúde (dado de saúde): só o FichaAnamneseService usa (D-105, regra ArchUnit). */
public interface RevisaoAnamneseRepository extends JpaRepository<RevisaoAnamnese, UUID> {

    List<RevisaoAnamnese> findByFichaIdInOrderByRevisadaEmDesc(Collection<UUID> fichaIds);
}
