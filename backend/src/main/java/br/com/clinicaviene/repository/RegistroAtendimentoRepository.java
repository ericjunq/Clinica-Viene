package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.RegistroAtendimento;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Só o {@code ProntuarioService} usa (dado de saúde — D-105). */
public interface RegistroAtendimentoRepository extends JpaRepository<RegistroAtendimento, UUID> {

    List<RegistroAtendimento> findByPacienteIdOrderByAtendidoEmDesc(UUID pacienteId);

    boolean existsByAgendamentoId(UUID agendamentoId);
}
