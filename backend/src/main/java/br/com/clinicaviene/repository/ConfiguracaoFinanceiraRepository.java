package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.ConfiguracaoFinanceira;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConfiguracaoFinanceiraRepository extends JpaRepository<ConfiguracaoFinanceira, UUID> {

    Optional<ConfiguracaoFinanceira> findFirstByOrderByCriadoEmDesc();
}
