package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.AuditLog;
import br.com.clinicaviene.enums.AcaoAuditoria;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/** Só inclusão: de propósito não estende CrudRepository (sem delete/update). */
public interface AuditLogRepository extends Repository<AuditLog, Long> {

    AuditLog save(AuditLog entrada);

    /** Leitura pontual (ex.: usos de um acesso de emergência — D-125). */
    List<AuditLog> findTop200ByUsuarioIdAndAcaoAndEntidadeIdAndOcorridoEmBetweenOrderByOcorridoEmAsc(
            UUID usuarioId, AcaoAuditoria acao, String entidadeId, Instant de, Instant ate);
}
