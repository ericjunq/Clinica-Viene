package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.SolicitacaoMaster;
import br.com.clinicaviene.enums.SituacaoSolicitacaoMaster;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SolicitacaoMasterRepository extends JpaRepository<SolicitacaoMaster, UUID> {

    List<SolicitacaoMaster> findAllByOrderBySolicitadoEmDesc();

    List<SolicitacaoMaster> findBySolicitadoPorOrderBySolicitadoEmDesc(UUID solicitadoPor);

    boolean existsByCpfHashAndSituacao(String cpfHash, SituacaoSolicitacaoMaster situacao);
}
