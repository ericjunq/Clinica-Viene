package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.Parcela;
import br.com.clinicaviene.enums.SituacaoParcela;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParcelaRepository extends JpaRepository<Parcela, UUID> {

    List<Parcela> findBySituacaoOrderByVencimentoAsc(SituacaoParcela situacao);
}
