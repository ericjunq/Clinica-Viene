package br.com.clinicaviene.service;

import br.com.clinicaviene.auth.StompAutenticacaoInterceptor;
import br.com.clinicaviene.config.AgendaProperties;
import br.com.clinicaviene.dto.AgendaAlteradaDto;
import br.com.clinicaviene.dto.AvisoAgendaDto;
import br.com.clinicaviene.dto.AvisoChegadaDto;
import br.com.clinicaviene.entity.Agendamento;
import br.com.clinicaviene.enums.SituacaoPedidoBloqueio;
import br.com.clinicaviene.repository.AgendamentoRepository;
import br.com.clinicaviene.repository.ConsultorioRepository;
import br.com.clinicaviene.repository.ExcecaoAgendaRepository;
import br.com.clinicaviene.repository.PacienteRepository;
import br.com.clinicaviene.repository.PedidoBloqueioRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Envia os avisos em tempo real depois que a mudança foi gravada (D-108): nada é avisado se a transação falhar.
 * Quem não está conectado não recebe (a agenda mostra a situação ao abrir).
 *
 * <p>Os eventos levam só ids e datas: o Spring Modulith guarda os eventos publicados (e os arquiva — D-059), então
 * nome de paciente nunca vai neles; é lido aqui, na hora de enviar.
 */
@Service
@RequiredArgsConstructor
public class AvisosAgendaService {

    /** Evento publicado pelo {@link AgendamentoService} no check-in. */
    public record ChegadaRegistrada(UUID agendamentoId) {}

    /** Outra pessoa (MASTER ou aprovação de pedido) bloqueou um horário do profissional (D-113). */
    public record HorarioBloqueado(UUID excecaoId) {}

    /** Outra pessoa desfez um bloqueio (ausência) do profissional. */
    public record BloqueioDesfeito(UUID excecaoId) {}

    /** Pedido de bloqueio criado, respondido ou cancelado (D-113). */
    public record PedidoBloqueioAlterado(UUID pedidoId) {}

    private static final DateTimeFormatter DIA_HORA = DateTimeFormatter.ofPattern("dd/MM HH:mm");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final SimpMessagingTemplate mensagens;
    private final AgendamentoRepository agendamentoRepository;
    private final PacienteRepository pacienteRepository;
    private final ConsultorioRepository consultorioRepository;
    private final UsuarioRepository usuarioRepository;
    private final ExcecaoAgendaRepository excecaoRepository;
    private final PedidoBloqueioRepository pedidoRepository;
    private final AgendaProperties agenda;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void agendaAlterada(AgendaAlteradaDto evento) {
        mensagens.convertAndSend(StompAutenticacaoInterceptor.AGENDA, evento);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void pacienteChegou(ChegadaRegistrada evento) {
        agendamentoRepository.findById(evento.agendamentoId()).ifPresent(this::avisarProfissional);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void horarioBloqueado(HorarioBloqueado evento) {
        excecaoRepository
                .findById(evento.excecaoId())
                .ifPresent(e -> avisar(
                        e.getProfissionalId(),
                        AvisoAgendaDto.HORARIO_BLOQUEADO,
                        e.getId(),
                        nome(e.getCriadoPor()) + " bloqueou seu horário de " + periodo(e.getInicio(), e.getFim())
                                + consultorio(e.getConsultorioId()) + ". Motivo: " + e.getMotivo()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void bloqueioDesfeito(BloqueioDesfeito evento) {
        excecaoRepository
                .findById(evento.excecaoId())
                .ifPresent(e -> avisar(
                        e.getProfissionalId(),
                        AvisoAgendaDto.BLOQUEIO_DESFEITO,
                        e.getId(),
                        nome(e.getCanceladaPor()) + " desfez o bloqueio do seu horário de "
                                + periodo(e.getInicio(), e.getFim()) + consultorio(e.getConsultorioId()) + "."));
    }

    /** Pedido novo ou cancelado → avisa o profissional; respondido → avisa quem pediu. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void pedidoBloqueioAlterado(PedidoBloqueioAlterado evento) {
        pedidoRepository.findById(evento.pedidoId()).ifPresent(p -> {
            String quando = periodo(p.getInicio(), p.getFim()) + consultorio(p.getConsultorioId());
            switch (p.getSituacao()) {
                case PENDENTE ->
                    avisar(
                            p.getProfissionalId(),
                            AvisoAgendaDto.PEDIDO_BLOQUEIO,
                            p.getId(),
                            nome(p.getPedidoPor()) + " pediu para bloquear seu horário de " + quando + ". Motivo: "
                                    + p.getMotivo() + ". Aprove ou recuse em Meus horários.");
                case CANCELADO ->
                    avisar(
                            p.getProfissionalId(),
                            AvisoAgendaDto.PEDIDO_BLOQUEIO_CANCELADO,
                            p.getId(),
                            "O pedido de bloqueio do seu horário de " + quando + " foi cancelado.");
                case APROVADO, RECUSADO ->
                    avisar(
                            p.getPedidoPor(),
                            AvisoAgendaDto.PEDIDO_BLOQUEIO_RESPONDIDO,
                            p.getId(),
                            nome(p.getProfissionalId())
                                    + (p.getSituacao() == SituacaoPedidoBloqueio.APROVADO ? " aprovou" : " recusou")
                                    + " o bloqueio de " + quando
                                    + (p.getRespostaMotivo() == null ? "." : ". Motivo: " + p.getRespostaMotivo()));
            }
        });
    }

    private void avisar(UUID usuarioId, String tipo, UUID referencia, String texto) {
        mensagens.convertAndSendToUser(
                usuarioId.toString(), "/queue/avisos", new AvisoAgendaDto(tipo, referencia, texto));
    }

    private String nome(UUID usuarioId) {
        return usuarioId == null
                ? "Alguém"
                : usuarioRepository
                        .findById(usuarioId)
                        .map(u -> u.getNomeCompleto())
                        .orElse("Alguém");
    }

    private String consultorio(UUID consultorioId) {
        return consultorioId == null
                ? ""
                : consultorioRepository
                        .findById(consultorioId)
                        .map(c -> " (" + c.getNome() + ")")
                        .orElse("");
    }

    /** "02/12 09:00–12:00" no mesmo dia; "02/12 09:00 a 04/12 18:00" em dias diferentes (hora da clínica). */
    private String periodo(Instant inicio, Instant fim) {
        var ini = inicio.atZone(agenda.fuso());
        var f = fim.atZone(agenda.fuso());
        return ini.toLocalDate().equals(f.toLocalDate())
                ? DIA_HORA.format(ini) + "–" + HORA.format(f)
                : DIA_HORA.format(ini) + " a " + DIA_HORA.format(f);
    }

    private void avisarProfissional(Agendamento a) {
        String paciente = pacienteRepository
                .findById(a.getPacienteId())
                .map(p -> p.getNomeCompleto())
                .orElse("");
        String consultorio = consultorioRepository
                .findById(a.getConsultorioId())
                .map(c -> c.getNome())
                .orElse("");
        mensagens.convertAndSendToUser(
                a.getProfissionalId().toString(),
                "/queue/avisos",
                new AvisoChegadaDto(
                        AvisoChegadaDto.PACIENTE_CHEGOU,
                        a.getId(),
                        paciente,
                        consultorio,
                        a.getInicio(),
                        a.getChegadaEm()));
    }
}
