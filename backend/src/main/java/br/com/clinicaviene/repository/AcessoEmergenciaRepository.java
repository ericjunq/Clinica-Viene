package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.AcessoEmergencia;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcessoEmergenciaRepository extends JpaRepository<AcessoEmergencia, UUID> {

    /** O acesso do par que vence por último (vigente se {@code fim} ainda não passou). */
    Optional<AcessoEmergencia> findFirstByPacienteIdAndProfissionalIdOrderByFimDesc(
            UUID pacienteId, UUID profissionalId);

    /** Para o MASTER acompanhar: os mais recentes primeiro. */
    List<AcessoEmergencia> findTop100ByInicioAfterOrderByInicioDesc(Instant desde);
}
