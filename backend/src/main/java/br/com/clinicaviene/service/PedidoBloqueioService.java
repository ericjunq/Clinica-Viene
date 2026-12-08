package br.com.clinicaviene.service;

import br.com.clinicaviene.auth.AgendaPermissoes;
import br.com.clinicaviene.dto.NovoPedidoBloqueioRequest;
import br.com.clinicaviene.dto.PedidoBloqueioResponse;
import br.com.clinicaviene.dto.RegistroAuditoria;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.ExcecaoAgenda;
import br.com.clinicaviene.entity.PedidoBloqueio;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AcaoAuditoria;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.enums.SituacaoPedidoBloqueio;
import br.com.clinicaviene.exceptions.RecursoNaoEncontradoException;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.PedidoBloqueioRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pedidos de bloqueio da recepção (D-113): a recepção pede, com justificativa; o profissional aprova (vira ausência)
 * ou recusa; quem pediu pode cancelar enquanto estiver pendente. O profissional é avisado do pedido e quem pediu, da
 * resposta. Tudo auditado.
 */
@Service
@RequiredArgsConstructor
public class PedidoBloqueioService {

    private static final String ENTIDADE = "PedidoBloqueio";

    private final PedidoBloqueioRepository pedidoRepository;
    private final UsuarioRepository usuarioRepository;
    private final DisponibilidadeService disponibilidadeService;
    private final ConsultorioService consultorioService;
    private final AuditoriaService auditoriaService;
    private final ApplicationEventPublisher eventos;
    private final Clock clock;

    @Transactional
    public PedidoBloqueioResponse pedir(
            UUID profissionalId, NovoPedidoBloqueioRequest pedido, UsuarioAutenticado ator) {
        if (!AgendaPermissoes.gerenciaAgenda(ator.perfil())) {
            throw new AccessDeniedException("Só a recepção e o MASTER pedem bloqueio de horário");
        }
        disponibilidadeService.profissional(profissionalId);
        if (!pedido.fim().isAfter(pedido.inicio())) {
            throw new RegraNegocioException("O fim precisa ser depois do início.");
        }
        if (!pedido.fim().isAfter(agora())) {
            throw new RegraNegocioException("Esse período já passou.");
        }
        if (pedido.consultorioId() != null) {
            consultorioService.ativo(pedido.consultorioId());
        }
        disponibilidadeService.exigirQueAtendaNoPeriodo(
                profissionalId, pedido.consultorioId(), pedido.inicio(), pedido.fim());
        disponibilidadeService.exigirSemConsultasNoPeriodo(
                profissionalId, pedido.consultorioId(), pedido.inicio(), pedido.fim());
        PedidoBloqueio p = pedidoRepository.save(new PedidoBloqueio(
                profissionalId,
                pedido.consultorioId(),
                pedido.inicio(),
                pedido.fim(),
                pedido.motivo().trim(),
                ator.id(),
                agora()));
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.PEDIDO_BLOQUEIO_CRIADO, ENTIDADE, p.getId()));
        eventos.publishEvent(new AvisosAgendaService.PedidoBloqueioAlterado(p.getId()));
        return respostas(List.of(p)).getFirst();
    }

    /**
     * Pedidos do profissional que ainda não terminaram: pendentes e os respondidos (aprovados, recusados, cancelados)
     * para a recepção acompanhar. O profissional vê os próprios; recepção e MASTER, de todos.
     */
    @Transactional
    public List<PedidoBloqueioResponse> listar(UUID profissionalId, UsuarioAutenticado ator) {
        boolean proprio = ator.perfil() == Perfil.PROFISSIONAL && ator.id().equals(profissionalId);
        if (!AgendaPermissoes.gerenciaAgenda(ator.perfil()) && !proprio) {
            throw new AccessDeniedException("Sem acesso aos pedidos deste profissional");
        }
        List<PedidoBloqueio> lista =
                pedidoRepository.findByProfissionalIdAndSituacaoInAndFimGreaterThanOrderByInicioAsc(
                        profissionalId, EnumSet.allOf(SituacaoPedidoBloqueio.class), agora());
        auditoriaService.registrar(new RegistroAuditoria(
                ator.id(),
                AcaoAuditoria.PEDIDOS_BLOQUEIO_CONSULTADOS,
                "Profissional",
                profissionalId.toString(),
                null));
        return respostas(lista);
    }

    /** Só o profissional do pedido aprova: o horário vira ausência (recusado se houver consulta marcada no período). */
    @Transactional
    public PedidoBloqueioResponse aprovar(UUID id, UsuarioAutenticado ator) {
        PedidoBloqueio p = doProfissional(id, ator);
        exigirPendente(p);
        if (!p.getFim().isAfter(agora())) {
            throw new RegraNegocioException("Esse período já passou.");
        }
        ExcecaoAgenda ausencia = disponibilidadeService.registrarAusencia(
                p.getProfissionalId(), p.getConsultorioId(), p.getInicio(), p.getFim(), p.getMotivo(), ator.id());
        p.aprovar(ator.id(), ausencia.getId(), agora());
        pedidoRepository.flush();
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.PEDIDO_BLOQUEIO_APROVADO, ENTIDADE, id));
        eventos.publishEvent(new AvisosAgendaService.PedidoBloqueioAlterado(id));
        return respostas(List.of(p)).getFirst();
    }

    @Transactional
    public PedidoBloqueioResponse recusar(UUID id, String motivo, UsuarioAutenticado ator) {
        PedidoBloqueio p = doProfissional(id, ator);
        exigirPendente(p);
        p.recusar(ator.id(), motivo == null || motivo.isBlank() ? null : motivo.trim(), agora());
        pedidoRepository.flush();
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.PEDIDO_BLOQUEIO_RECUSADO, ENTIDADE, id));
        eventos.publishEvent(new AvisosAgendaService.PedidoBloqueioAlterado(id));
        return respostas(List.of(p)).getFirst();
    }

    /** Recepção/MASTER desistem do pedido enquanto ele estiver pendente. */
    @Transactional
    public PedidoBloqueioResponse cancelar(UUID id, UsuarioAutenticado ator) {
        if (!AgendaPermissoes.gerenciaAgenda(ator.perfil())) {
            throw new AccessDeniedException("Só a recepção e o MASTER cancelam pedidos de bloqueio");
        }
        PedidoBloqueio p = pedido(id);
        exigirPendente(p);
        p.cancelar(ator.id(), agora());
        pedidoRepository.flush();
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.PEDIDO_BLOQUEIO_CANCELADO, ENTIDADE, id));
        eventos.publishEvent(new AvisosAgendaService.PedidoBloqueioAlterado(id));
        return respostas(List.of(p)).getFirst();
    }

    private PedidoBloqueio doProfissional(UUID id, UsuarioAutenticado ator) {
        PedidoBloqueio p = pedido(id);
        if (ator.perfil() != Perfil.PROFISSIONAL || !ator.id().equals(p.getProfissionalId())) {
            throw new AccessDeniedException("Só o profissional do pedido aprova ou recusa");
        }
        return p;
    }

    private PedidoBloqueio pedido(UUID id) {
        return pedidoRepository
                .findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pedido de bloqueio não encontrado."));
    }

    private static void exigirPendente(PedidoBloqueio p) {
        if (p.getSituacao() != SituacaoPedidoBloqueio.PENDENTE) {
            throw new RegraNegocioException("Este pedido de bloqueio já foi respondido ou cancelado.");
        }
    }

    private List<PedidoBloqueioResponse> respostas(List<PedidoBloqueio> lista) {
        Set<UUID> usuarios = lista.stream()
                .flatMap(p -> Stream.of(p.getPedidoPor(), p.getRespondidoPor()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, String> nomes = usuarioRepository.findAllById(usuarios).stream()
                .collect(Collectors.toMap(Usuario::getId, Usuario::getNomeCompleto, (a, b) -> a));
        Function<UUID, String> nome = u -> u == null ? null : nomes.get(u);
        return lista.stream()
                .map(p -> new PedidoBloqueioResponse(
                        p.getId(),
                        p.getProfissionalId(),
                        p.getConsultorioId(),
                        p.getInicio(),
                        p.getFim(),
                        p.getMotivo(),
                        p.getSituacao(),
                        nome.apply(p.getPedidoPor()),
                        p.getPedidoEm(),
                        nome.apply(p.getRespondidoPor()),
                        p.getRespondidoEm(),
                        p.getRespostaMotivo()))
                .toList();
    }

    private Instant agora() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }
}
