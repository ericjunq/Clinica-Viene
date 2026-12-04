package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.ConfiguracaoRepasse;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConfiguracaoRepasseRepository extends JpaRepository<ConfiguracaoRepasse, UUID> {

    List<ConfiguracaoRepasse> findAllByOrderByVigenciaInicioDescCriadoEmDesc();

    List<ConfiguracaoRepasse> findByCategoriaIdOrderByVigenciaInicioDescCriadoEmDesc(UUID categoriaId);
}
