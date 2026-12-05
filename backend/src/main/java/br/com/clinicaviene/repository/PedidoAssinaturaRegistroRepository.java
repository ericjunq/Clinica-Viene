package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.PedidoAssinaturaRegistro;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PedidoAssinaturaRegistroRepository extends JpaRepository<PedidoAssinaturaRegistro, UUID> {

    Optional<PedidoAssinaturaRegistro> findByTokenHash(String tokenHash);

    List<PedidoAssinaturaRegistro> findByRegistroIdAndUsadoEmIsNullAndCanceladoEmIsNull(UUID registroId);
}
