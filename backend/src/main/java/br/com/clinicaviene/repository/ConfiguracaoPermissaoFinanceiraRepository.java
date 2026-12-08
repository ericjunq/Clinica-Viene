package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.ConfiguracaoPermissaoFinanceira;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConfiguracaoPermissaoFinanceiraRepository
        extends JpaRepository<ConfiguracaoPermissaoFinanceira, UUID> {

    Optional<ConfiguracaoPermissaoFinanceira> findFirstByOrderByCriadoEmDesc();
}
