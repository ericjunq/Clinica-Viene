package br.com.clinicaviene.service;

import br.com.clinicaviene.dto.AvisoAgendaDto;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.enums.StatusUsuario;
import br.com.clinicaviene.enums.TipoSolicitacaoMaster;
import br.com.clinicaviene.repository.SolicitacaoMasterRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Avisos em tempo real sobre solicitações de novo MASTER (D-114), depois do commit: pedido novo ou cancelado → todos os
 * DEV ativos; atendido ou recusado → o MASTER que pediu. O texto é montado aqui (os eventos levam só o id).
 */
@Service
@RequiredArgsConstructor
public class AvisosUsuariosService {

    private final SimpMessagingTemplate mensagens;
    private final SolicitacaoMasterRepository solicitacaoRepository;
    private final UsuarioRepository usuarioRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void solicitacaoMasterAlterada(SolicitacaoMasterService.SolicitacaoMasterAlterada evento) {
        solicitacaoRepository.findById(evento.solicitacaoId()).ifPresent(s -> {
            String quem = nome(s.getSolicitadoPor());
            boolean promocao = s.getTipo() == TipoSolicitacaoMaster.PROMOCAO;
            switch (s.getSituacao()) {
                case PENDENTE -> avisarDevs(s.getId(), AvisoAgendaDto.SOLICITACAO_MASTER, quem
                        + (promocao ? " pediu a promoção a MASTER de " : " pediu a criação de um novo MASTER: ")
                        + s.getNomeCompleto() + ". Veja em Usuários.");
                case CANCELADA -> avisarDevs(s.getId(), AvisoAgendaDto.SOLICITACAO_MASTER,
                        quem + " cancelou o pedido de novo MASTER (" + s.getNomeCompleto() + ").");
                case ATENDIDA -> avisar(s.getSolicitadoPor(), s.getId(), AvisoAgendaDto.SOLICITACAO_MASTER_RESPONDIDA,
                        promocao
                                ? s.getNomeCompleto() + " agora é MASTER (entra de novo para usar o novo perfil)."
                                : "O novo MASTER " + s.getNomeCompleto() + " foi criado. O DEV repassa a senha provisória.");
                case RECUSADA -> avisar(s.getSolicitadoPor(), s.getId(), AvisoAgendaDto.SOLICITACAO_MASTER_RESPONDIDA,
                        "O pedido de novo MASTER (" + s.getNomeCompleto() + ") foi recusado"
                                + (s.getRespostaMotivo() == null ? "." : ". Motivo: " + s.getRespostaMotivo()));
            }
        });
    }

    private void avisarDevs(UUID referencia, String tipo, String texto) {
        usuarioRepository.findAllByPerfilAndStatusOrderByNomeCompletoAsc(Perfil.DEV, StatusUsuario.ATIVO)
                .forEach(dev -> avisar(dev.getId(), referencia, tipo, texto));
    }

    private void avisar(UUID usuarioId, UUID referencia, String tipo, String texto) {
        mensagens.convertAndSendToUser(usuarioId.toString(), "/queue/avisos", new AvisoAgendaDto(tipo, referencia, texto));
    }

    private String nome(UUID usuarioId) {
        return usuarioRepository.findById(usuarioId).map(u -> u.getNomeCompleto()).orElse("Um MASTER");
    }
}
