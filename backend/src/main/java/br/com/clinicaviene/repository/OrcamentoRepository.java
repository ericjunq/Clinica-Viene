package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.Orcamento;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrcamentoRepository extends JpaRepository<Orcamento, UUID> {

    @EntityGraph(attributePaths = "itens")
    List<Orcamento> findByPacienteIdOrderByCriadoEmDesc(UUID pacienteId);

    /** Com os itens já carregados (para usar fora de transação, ex.: avisos depois do commit). */
    @EntityGraph(attributePaths = "itens")
    @Query("select o from Orcamento o where o.id = :id")
    Optional<Orcamento> comItens(@Param("id") UUID id);

    /** Orçamentos abertos com algum desconto esperando o MASTER (D-128). */
    @EntityGraph(attributePaths = "itens")
    @Query("""
            select distinct o from Orcamento o join o.itens i
            where o.situacao = br.com.clinicaviene.enums.SituacaoOrcamento.ABERTO
              and i.descontoSituacao = br.com.clinicaviene.enums.SituacaoDesconto.AGUARDANDO_APROVACAO
            order by o.atualizadoEm""")
    List<Orcamento> comDescontoAguardando();

    /** Trava o orçamento até o fim da transação: dois pagamentos ao mesmo tempo não passam do total (D-130). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Orcamento o where o.id = :id")
    Optional<Orcamento> travar(@Param("id") UUID id);
}
