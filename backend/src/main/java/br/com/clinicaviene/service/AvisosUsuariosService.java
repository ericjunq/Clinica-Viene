package br.com.clinicaviene.service;

import br.com.clinicaviene.dto.AvisoAgendaDto;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.enums.StatusUsuario;
import br.com.clinicaviene.enums.TipoSolicitacaoMaster;
import br.com.clinicaviene.repository.AcessoEmergenciaRepository;
import br.com.clinicaviene.repository.PacienteRepository;
import br.com.clinicaviene.repository.PedidoOrcamentoRepository;
import br.com.clinicaviene.repository.SolicitacaoMasterRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Avisos em tempo real sobre solicitações de novo MASTER (D-114), depois do commit: pedido novo ou cancelado → todos os
 * DEV ativos; atendido ou recusado → o MASTER que pediu. Acesso de emergência ao prontuário (D-122) → todos os MASTER
 * ativos, na tela e por e-mail (sem conteúdo clínico; o e-mail nem leva o nome do paciente). O texto é montado aqui
 * (os eventos levam só o id).
 */
@Service
@RequiredArgsConstructor
public class AvisosUsuariosService {

    private static final ZoneId FUSO_CLINICA = ZoneId.of("America/Bahia");

    private final SimpMessagingTemplate mensagens;
    private final SolicitacaoMasterRepository solicitacaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final AcessoEmergenciaRepository acessoEmergenciaRepository;
    private final PacienteRepository pacienteRepository;
    private final EmailService emailService;
    private final VinculoService vinculoService;
    private final PedidoOrcamentoRepository pedidoOrcamentoRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void solicitacaoMasterAlterada(SolicitacaoMasterService.SolicitacaoMasterAlterada evento) {
        solicitacaoRepository.findById(evento.solicitacaoId()).ifPresent(s -> {
            String quem = nome(s.getSolicitadoPor());
            boolean promocao = s.getTipo() == TipoSolicitacaoMaster.PROMOCAO;
            switch (s.getSituacao()) {
                case PENDENTE ->
                    avisarDevs(
                            s.getId(),
                            AvisoAgendaDto.SOLICITACAO_MASTER,
                            quem
                                    + (promocao
                                            ? " pediu a promoção a MASTER de "
                                            : " pediu a criação de um novo MASTER: ")
                                    + s.getNomeCompleto() + ". Veja em Usuários.");
                case CANCELADA ->
                    avisarDevs(
                            s.getId(),
                            AvisoAgendaDto.SOLICITACAO_MASTER,
                            quem + " cancelou o pedido de novo MASTER (" + s.getNomeCompleto() + ").");
                case ATENDIDA ->
                    avisar(
                            s.getSolicitadoPor(),
                            s.getId(),
                            AvisoAgendaDto.SOLICITACAO_MASTER_RESPONDIDA,
                            promocao
                                    ? s.getNomeCompleto() + " agora é MASTER (entra de novo para usar o novo perfil)."
                                    : "O novo MASTER " + s.getNomeCompleto()
                                            + " foi criado. O DEV repassa a senha provisória.");
                case RECUSADA ->
                    avisar(
                            s.getSolicitadoPor(),
                            s.getId(),
                            AvisoAgendaDto.SOLICITACAO_MASTER_RESPONDIDA,
                            "O pedido de novo MASTER (" + s.getNomeCompleto() + ") foi recusado"
                                    + (s.getRespostaMotivo() == null ? "." : ". Motivo: " + s.getRespostaMotivo()));
            }
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void acessoEmergenciaAberto(AcessoProntuarioService.AcessoEmergenciaAberto evento) {
        acessoEmergenciaRepository.findById(evento.acessoId()).ifPresent(a -> {
            String profissional = nome(a.getProfissionalId());
            String paciente = pacienteRepository
                    .findById(a.getPacienteId())
                    .map(p -> p.getNomeCompleto())
                    .orElse("um paciente");
            String ate = DateTimeFormatter.ofPattern("dd/MM 'às' HH:mm")
                    .withZone(FUSO_CLINICA)
                    .format(a.getFim());
            String motivo = " Motivo: " + a.getJustificativa();
            // o(s) profissional(is) responsável(is) pelo paciente também ficam sabendo (D-125)
            vinculoService.profissionaisComVinculoAtivo(a.getPacienteId()).stream()
                    .map(usuarioRepository::findById)
                    .flatMap(java.util.Optional::stream)
                    .filter(u -> u.getStatus() == StatusUsuario.ATIVO)
                    .forEach(responsavel -> {
                        avisar(
                                responsavel.getId(),
                                a.getId(),
                                AvisoAgendaDto.ACESSO_EMERGENCIA_PACIENTE,
                                profissional
                                        + " abriu acesso de emergência ao prontuário de " + paciente
                                        + ", seu paciente (vale até "
                                        + ate + ")." + motivo);
                        enviarEmail(responsavel, profissional, ate, "de um paciente seu");
                    });
            usuarioRepository
                    .findAllByPerfilAndStatusOrderByNomeCompletoAsc(Perfil.MASTER, StatusUsuario.ATIVO)
                    .forEach(master -> {
                        avisar(
                                master.getId(),
                                a.getId(),
                                AvisoAgendaDto.ACESSO_EMERGENCIA,
                                profissional
                                        + " abriu acesso de emergência ao prontuário de " + paciente + " (vale até "
                                        + ate
                                        + ")." + motivo + " Confira em Configurações > Prontuário.");
                        enviarEmail(master, profissional, ate, "de um paciente");
                    });
        });
    }

    /** E-mail sem dados do paciente nem o motivo (o e-mail sai da clínica — minimização, D-122). */
    private void enviarEmail(Usuario destino, String profissional, String ate, String dePaciente) {
        if (destino.getEmail() == null) {
            return;
        }
        emailService.enviar(
                destino.getEmail(),
                "ClinicaViene — acesso de emergência ao prontuário",
                profissional + " abriu um acesso de emergência ao prontuário " + dePaciente + ", válido até " + ate
                        + " (hora da clínica).\n\nPor segurança, este e-mail não traz dados do paciente. Veja os"
                        + " detalhes no sistema.\n\nSe não reconhecer este acesso, avise a clínica.");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void pedidoOrcamentoEnviado(PedidoOrcamentoService.PedidoOrcamentoEnviado evento) {
        pedidoOrcamentoRepository.findById(evento.pedidoId()).ifPresent(p -> {
            String profissional = nome(p.getProfissionalId());
            String paciente = pacienteRepository
                    .findById(p.getPacienteId())
                    .map(x -> x.getNomeCompleto())
                    .orElse("um paciente");
            String texto = profissional + " enviou os procedimentos de " + paciente + " para orçamento.";
            for (Perfil perfil : List.of(Perfil.ADMIN, Perfil.MASTER)) {
                usuarioRepository
                        .findAllByPerfilAndStatusOrderByNomeCompletoAsc(perfil, StatusUsuario.ATIVO)
                        .forEach(u -> avisar(u.getId(), p.getPacienteId(), AvisoAgendaDto.PEDIDO_ORCAMENTO, texto));
            }
        });
    }

    private void avisarDevs(UUID referencia, String tipo, String texto) {
        usuarioRepository
                .findAllByPerfilAndStatusOrderByNomeCompletoAsc(Perfil.DEV, StatusUsuario.ATIVO)
                .forEach(dev -> avisar(dev.getId(), referencia, tipo, texto));
    }

    private void avisar(UUID usuarioId, UUID referencia, String tipo, String texto) {
        mensagens.convertAndSendToUser(
                usuarioId.toString(), "/queue/avisos", new AvisoAgendaDto(tipo, referencia, texto));
    }

    private String nome(UUID usuarioId) {
        return usuarioRepository
                .findById(usuarioId)
                .map(u -> u.getNomeCompleto())
                .orElse("Um MASTER");
    }
}
