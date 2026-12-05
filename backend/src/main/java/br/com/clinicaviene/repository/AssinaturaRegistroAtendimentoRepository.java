package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.AssinaturaRegistroAtendimento;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssinaturaRegistroAtendimentoRepository extends JpaRepository<AssinaturaRegistroAtendimento, UUID> {

    Optional<AssinaturaRegistroAtendimento> findByRegistroId(UUID registroId);

    List<AssinaturaRegistroAtendimento> findByRegistroIdIn(Collection<UUID> registroIds);
}
