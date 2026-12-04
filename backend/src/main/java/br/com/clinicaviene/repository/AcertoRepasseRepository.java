package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.AcertoRepasse;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcertoRepasseRepository extends JpaRepository<AcertoRepasse, UUID> {

    List<AcertoRepasse> findByProfissionalIdOrderByRegistradoEmDesc(UUID profissionalId);

    List<AcertoRepasse> findByRegistradoEmGreaterThanEqualAndRegistradoEmLessThanOrderByRegistradoEmAsc(
            Instant inicio, Instant fim);
}
