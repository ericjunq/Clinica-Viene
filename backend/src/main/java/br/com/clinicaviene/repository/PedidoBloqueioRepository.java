package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.PedidoBloqueio;
import br.com.clinicaviene.enums.SituacaoPedidoBloqueio;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PedidoBloqueioRepository extends JpaRepository<PedidoBloqueio, UUID> {

    /** Pedidos do profissional nas situações dadas que terminam depois de {@code aPartirDe}, por início. */
    List<PedidoBloqueio> findByProfissionalIdAndSituacaoInAndFimGreaterThanOrderByInicioAsc(
            UUID profissionalId, Collection<SituacaoPedidoBloqueio> situacoes, Instant aPartirDe);
}
