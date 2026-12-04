package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.ConfiguracaoTaxa;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConfiguracaoTaxaRepository extends JpaRepository<ConfiguracaoTaxa, UUID> {

    List<ConfiguracaoTaxa> findAllByOrderByFormaAscParcelasAscVigenciaInicioDescCriadoEmDesc();
}
