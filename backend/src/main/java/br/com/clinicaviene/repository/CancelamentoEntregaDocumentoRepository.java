package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.CancelamentoEntregaDocumento;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CancelamentoEntregaDocumentoRepository extends JpaRepository<CancelamentoEntregaDocumento, UUID> {

    List<CancelamentoEntregaDocumento> findByEntregaIdIn(Collection<UUID> entregaIds);
}
