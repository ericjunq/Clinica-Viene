package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.AdendoRegistro;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Só o {@code ProntuarioService} usa (dado de saúde — D-105). */
public interface AdendoRegistroRepository extends JpaRepository<AdendoRegistro, UUID> {

    List<AdendoRegistro> findByRegistroIdInOrderByCriadoEmAsc(Collection<UUID> registroIds);
}
