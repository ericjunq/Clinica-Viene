package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.ItemPedidoOrcamento;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemPedidoOrcamentoRepository extends JpaRepository<ItemPedidoOrcamento, UUID> {

    List<ItemPedidoOrcamento> findByPedidoIdInOrderByPedidoIdAscOrdemAsc(Collection<UUID> pedidoIds);
}
