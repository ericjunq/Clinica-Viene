package br.com.clinicaviene.service;

import br.com.clinicaviene.auth.AgendaPermissoes;
import br.com.clinicaviene.config.AgendaProperties;
import br.com.clinicaviene.dto.AgendaAlteradaDto;
import br.com.clinicaviene.dto.BloqueioConsultorioResponse;
import br.com.clinicaviene.dto.NovoBloqueioConsultorioRequest;
import br.com.clinicaviene.dto.RegistroAuditoria;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.BloqueioConsultorio;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AcaoAuditoria;
import br.com.clinicaviene.exceptions.RecursoNaoEncontradoException;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.AgendamentoRepository;
import br.com.clinicaviene.repository.BloqueioConsultorioRepository;
import br.com.clinicaviene.repository.ConsultorioRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bloqueio de consultório (D-113): recepção ou MASTER, com motivo, sem aprovação (não envolve um profissional). No
 * período ninguém marca no consultório — sai da disponibilidade de todos. Recusado se houver consulta marcada. Tudo
 * auditado; as agendas abertas nos dias afetados se atualizam.
 */
@Service
@RequiredArgsConstructor
public class BloqueioConsultorioService {

    private static final String ENTIDADE = "BloqueioConsultorio";
    private static final int MAXIMO_DIAS = 62;
    /** Avisa as agendas abertas de até 31 dias do período (bloqueios mais longos: a agenda atualiza ao abrir). */
    private static final int DIAS_AVISADOS = 31;

    private static final DateTimeFormatter FORMATO_CONSULTA = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private final BloqueioConsultorioRepository bloqueioRepository;
    private final AgendamentoRepository agendamentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ConsultorioService consultorioService;
    private final ConsultorioRepository consultorioRepository;
    private final AuditoriaService auditoriaService;
    private final AgendaProperties agenda;
    private final ApplicationEventPublisher eventos;
    private final Clock clock;

    @Transactional
    public BloqueioConsultorioResponse bloquear(NovoBloqueioConsultorioRequest pedido, UsuarioAutenticado ator) {
        exigirGestao(ator);
        consultorioService.ativo(pedido.consultorioId());
        // serializa com consultas sendo marcadas nesse consultório ao mesmo tempo
        consultorioRepository.travar(pedido.consultorioId());
        if (!pedido.fim().isAfter(pedido.inicio())) {
            throw new RegraNegocioException("O fim precisa ser depois do início.");
        }
        if (!pedido.fim().isAfter(agora())) {
            throw new RegraNegocioException("Esse período já passou.");
        }
        List<String> consultas =
                agendamentoRepository
                        .emAbertoDoConsultorioEntre(pedido.consultorioId(), pedido.inicio(), pedido.fim())
                        .stream()
                        .map(a -> FORMATO_CONSULTA.format(a.getInicio().atZone(agenda.fuso())))
                        .toList();
        if (!consultas.isEmpty()) {
            throw new RegraNegocioException("Há " + consultas.size() + " consulta(s) marcada(s) nesse consultório nesse"
                    + " período (" + String.join(", ", consultas) + "). Remarque ou cancele antes de bloquear.");
        }
        BloqueioConsultorio b = bloqueioRepository.save(new BloqueioConsultorio(
                pedido.consultorioId(),
                pedido.inicio(),
                pedido.fim(),
                pedido.motivo().trim(),
                ator.id(),
                agora()));
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.BLOQUEIO_CONSULTORIO_CRIADO, ENTIDADE, b.getId()));
        avisarAgendas(b);
        return respostas(List.of(b)).getFirst();
    }

    /** Bloqueios ativos entre os dias (inclusive, hora local) — para o calendário. Quem usa a agenda vê. */
    @Transactional(readOnly = true)
    public List<BloqueioConsultorioResponse> listar(LocalDate de, LocalDate ate, UsuarioAutenticado ator) {
        if (!AgendaPermissoes.usaAgenda(ator.perfil())) {
            throw new AccessDeniedException("Sem acesso à agenda");
        }
        if (ate.isBefore(de) || ChronoUnit.DAYS.between(de, ate) > MAXIMO_DIAS) {
            throw new RegraNegocioException("Período inválido (máximo de " + MAXIMO_DIAS + " dias).");
        }
        return respostas(bloqueioRepository.ativosEntre(
                de.atStartOfDay(agenda.fuso()).toInstant(),
                ate.plusDays(1).atStartOfDay(agenda.fuso()).toInstant()));
    }

    @Transactional
    public void cancelar(UUID id, UsuarioAutenticado ator) {
        exigirGestao(ator);
        BloqueioConsultorio b = bloqueioRepository
                .findById(id)
                .filter(BloqueioConsultorio::ativo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Bloqueio não encontrado."));
        b.cancelar(ator.id(), agora());
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.BLOQUEIO_CONSULTORIO_CANCELADO, ENTIDADE, id));
        avisarAgendas(b);
    }

    private void avisarAgendas(BloqueioConsultorio b) {
        LocalDate primeiro = b.getInicio().atZone(agenda.fuso()).toLocalDate();
        LocalDate ultimo = b.getFim().minusNanos(1).atZone(agenda.fuso()).toLocalDate();
        for (LocalDate dia = primeiro;
                !dia.isAfter(ultimo) && !dia.isAfter(primeiro.plusDays(DIAS_AVISADOS - 1));
                dia = dia.plusDays(1)) {
            eventos.publishEvent(new AgendaAlteradaDto(dia));
        }
    }

    private List<BloqueioConsultorioResponse> respostas(List<BloqueioConsultorio> lista) {
        Map<UUID, String> nomes =
                usuarioRepository
                        .findAllById(lista.stream()
                                .map(BloqueioConsultorio::getCriadoPor)
                                .collect(Collectors.toSet()))
                        .stream()
                        .collect(Collectors.toMap(Usuario::getId, Usuario::getNomeCompleto));
        return lista.stream()
                .map(b -> new BloqueioConsultorioResponse(
                        b.getId(),
                        b.getConsultorioId(),
                        b.getInicio(),
                        b.getFim(),
                        b.getMotivo(),
                        nomes.get(b.getCriadoPor()),
                        b.getCriadoEm()))
                .toList();
    }

    private static void exigirGestao(UsuarioAutenticado ator) {
        if (!AgendaPermissoes.gerenciaAgenda(ator.perfil())) {
            throw new AccessDeniedException("Só a recepção e o MASTER bloqueiam consultórios");
        }
    }

    private Instant agora() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }
}
