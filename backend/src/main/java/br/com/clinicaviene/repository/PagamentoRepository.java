package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.Pagamento;
import br.com.clinicaviene.enums.SituacaoPagamento;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PagamentoRepository extends JpaRepository<Pagamento, UUID> {

    @EntityGraph(attributePaths = "parcelas")
    List<Pagamento> findByOrcamentoIdOrderByRegistradoEmAsc(UUID orcamentoId);

    boolean existsByOrcamentoIdAndSituacaoIn(UUID orcamentoId, Collection<SituacaoPagamento> situacoes);

    /** Trava o pagamento até o fim da transação: dois recebimentos ao mesmo tempo não passam do valor em aberto. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pagamento p where p.id = :id")
    Optional<Pagamento> travar(@Param("id") UUID id);

    List<Pagamento> findByRegistradoEmGreaterThanEqualAndRegistradoEmLessThan(Instant inicio, Instant fim);
}
