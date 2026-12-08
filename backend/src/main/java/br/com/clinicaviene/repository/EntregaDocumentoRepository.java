package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.EntregaDocumento;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EntregaDocumentoRepository extends JpaRepository<EntregaDocumento, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<EntregaDocumento> findByTokenHash(String tokenHash);

    List<EntregaDocumento> findByDocumentoIdOrderByCriadaEmDesc(UUID documentoId);

    /** Trava o link até o fim da transação: cancelar e baixar ao mesmo tempo não se cruzam. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from EntregaDocumento e where e.id = :id")
    Optional<EntregaDocumento> travar(@Param("id") UUID id);
}
