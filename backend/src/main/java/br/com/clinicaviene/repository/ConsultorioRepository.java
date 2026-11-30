package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.Consultorio;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConsultorioRepository extends JpaRepository<Consultorio, UUID> {

    List<Consultorio> findAllByOrderByNomeAsc();

    boolean existsByNomeIgnoreCase(String nome);

    boolean existsByNomeIgnoreCaseAndIdNot(String nome, UUID id);

    /** Trava a linha do consultório até o fim da transação: serializa marcar consulta x bloquear o consultório. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Consultorio c where c.id = :id")
    Optional<Consultorio> travar(@Param("id") UUID id);
}
