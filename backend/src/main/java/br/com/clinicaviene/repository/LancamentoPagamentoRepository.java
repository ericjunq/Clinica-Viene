package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.LancamentoPagamento;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LancamentoPagamentoRepository extends JpaRepository<LancamentoPagamento, UUID> {

    List<LancamentoPagamento> findByPagamentoIdInOrderByRegistradoEmAsc(Collection<UUID> pagamentoIds);
}
