package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.VinculoProfissionalPaciente;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VinculoProfissionalPacienteRepository extends JpaRepository<VinculoProfissionalPaciente, UUID> {

    /** O vínculo ativo do par, se houver (no máximo um — índice único parcial). */
    @Query("""
            select v from VinculoProfissionalPaciente v
            where v.pacienteId = :paciente and v.profissionalId = :profissional and v.fim is null""")
    Optional<VinculoProfissionalPaciente> ativo(
            @Param("paciente") UUID pacienteId, @Param("profissional") UUID profissionalId);

    /** Todos os vínculos do paciente (ativos e encerrados), do mais recente para o mais antigo. */
    List<VinculoProfissionalPaciente> findByPacienteIdOrderByInicioDesc(UUID pacienteId);

    /** Ativos que começaram antes de {@code antesDe} — candidatos ao encerramento por inatividade. */
    @Query("""
            select v from VinculoProfissionalPaciente v
            where v.fim is null and v.inicio < :antesDe""")
    List<VinculoProfissionalPaciente> ativosIniciadosAntesDe(@Param("antesDe") Instant antesDe);
}
