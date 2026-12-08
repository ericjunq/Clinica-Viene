package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.PedidoOrcamento;
import br.com.clinicaviene.enums.SituacaoPedidoOrcamento;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PedidoOrcamentoRepository extends JpaRepository<PedidoOrcamento, UUID> {

    List<PedidoOrcamento> findByPacienteIdAndSituacaoOrderByEnviadoEmAsc(
            UUID pacienteId, SituacaoPedidoOrcamento situacao);

    boolean existsByRegistroId(UUID registroId);

    List<PedidoOrcamento> findByRegistroIdIn(Collection<UUID> registroIds);
}
