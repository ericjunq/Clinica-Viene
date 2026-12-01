package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.Prontuario;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Só o {@code ProntuarioService} usa (dado de saúde — D-105). */
public interface ProntuarioRepository extends JpaRepository<Prontuario, UUID> {

    Optional<Prontuario> findByPacienteId(UUID pacienteId);
}
