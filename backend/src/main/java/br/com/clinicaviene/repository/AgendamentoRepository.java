package br.com.clinicaviene.repository;

import br.com.clinicaviene.entity.Agendamento;
import br.com.clinicaviene.enums.StatusAgendamento;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AgendamentoRepository extends JpaRepository<Agendamento, UUID> {

    /** Agendamentos que tocam [de, ate) (os filtros por profissional/consultório ficam no service). */
    @EntityGraph(attributePaths = "itens")
    @Query("""
            select distinct a from Agendamento a
            where a.inicio < :ate and a.fim > :de
            order by a.inicio""")
    List<Agendamento> doPeriodo(@Param("de") Instant de, @Param("ate") Instant ate);

    /** Agendamentos ativos (não cancelados) que se sobrepõem ao período, do profissional ou do consultório. */
    @Query("""
            select a from Agendamento a
            where a.status <> br.com.clinicaviene.enums.StatusAgendamento.CANCELADO
              and a.inicio < :fim and a.fim > :inicio
              and (a.profissionalId = :profissional or a.consultorioId = :consultorio)
              and a.id <> :ignorar""")
    List<Agendamento> conflitantes(
            @Param("inicio") Instant inicio,
            @Param("fim") Instant fim,
            @Param("profissional") UUID profissionalId,
            @Param("consultorio") UUID consultorioId,
            @Param("ignorar") UUID ignorar);

    /**
     * Consultas em aberto (agendadas/confirmadas) do profissional que tocam [de, ate), em ordem de horário — para
     * recusar um bloqueio e dizer quais consultas atrapalham (D-113).
     */
    @Query("""
            select a from Agendamento a
            where a.profissionalId = :profissional
              and a.status in (br.com.clinicaviene.enums.StatusAgendamento.AGENDADO,
                               br.com.clinicaviene.enums.StatusAgendamento.CONFIRMADO)
              and a.inicio < :ate and a.fim > :de
            order by a.inicio""")
    List<Agendamento> emAbertoDoProfissionalEntre(
            @Param("profissional") UUID profissionalId, @Param("de") Instant de, @Param("ate") Instant ate);

    /** Consultas em aberto no consultório que tocam [de, ate) — impedem bloquear o consultório (D-113). */
    @Query("""
            select a from Agendamento a
            where a.consultorioId = :consultorio
              and a.status in (br.com.clinicaviene.enums.StatusAgendamento.AGENDADO,
                               br.com.clinicaviene.enums.StatusAgendamento.CONFIRMADO)
              and a.inicio < :ate and a.fim > :de
            order by a.inicio""")
    List<Agendamento> emAbertoDoConsultorioEntre(
            @Param("consultorio") UUID consultorioId, @Param("de") Instant de, @Param("ate") Instant ate);

    /** Início do último atendimento (chegada registrada) do paciente com o profissional — vínculo (D-118). */
    @Query("""
            select max(a.inicio) from Agendamento a
            where a.pacienteId = :paciente and a.profissionalId = :profissional
              and a.status in (br.com.clinicaviene.enums.StatusAgendamento.PACIENTE_CHEGOU,
                               br.com.clinicaviene.enums.StatusAgendamento.EM_ATENDIMENTO,
                               br.com.clinicaviene.enums.StatusAgendamento.CONCLUIDO)""")
    Optional<Instant> ultimoAtendimento(@Param("paciente") UUID pacienteId, @Param("profissional") UUID profissionalId);

    /** Há consulta agendada/confirmada do paciente com o profissional que ainda não acabou? (mantém o vínculo) */
    @Query("""
            select count(a) > 0 from Agendamento a
            where a.pacienteId = :paciente and a.profissionalId = :profissional
              and a.status in (br.com.clinicaviene.enums.StatusAgendamento.AGENDADO,
                               br.com.clinicaviene.enums.StatusAgendamento.CONFIRMADO)
              and a.fim > :agora""")
    boolean temConsultaFuturaEmAberto(
            @Param("paciente") UUID pacienteId,
            @Param("profissional") UUID profissionalId,
            @Param("agora") Instant agora);

    /** Consultas futuras ainda em aberto do profissional (para conferir mudanças de horário). */
    List<Agendamento> findByProfissionalIdAndStatusInAndInicioGreaterThanEqual(
            UUID profissionalId, Collection<StatusAgendamento> status, Instant aPartirDe);
}
