package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.Repasse;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RepasseRepository extends JpaRepository<Repasse, UUID> {

    List<Repasse> findByPagamentoId(UUID pagamentoId);

    List<Repasse> findByProfissionalIdOrderByCriadoEmAsc(UUID profissionalId);

    List<Repasse> findAllByOrderByCriadoEmAsc();
}
