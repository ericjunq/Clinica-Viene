package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.FichaAnamnese;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FichaAnamneseRepository extends JpaRepository<FichaAnamnese, UUID> {

    /** Fichas do paciente, da mais recente (a que vale agora) para a mais antiga. */
    List<FichaAnamnese> findByPacienteIdOrderByCriadaEmDesc(UUID pacienteId);
}
