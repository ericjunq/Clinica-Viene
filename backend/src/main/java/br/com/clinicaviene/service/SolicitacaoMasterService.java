package br.com.clinicaviene.service;

import br.com.clinicaviene.dto.NovaSolicitacaoMasterRequest;
import br.com.clinicaviene.dto.NovoUsuarioDto;
import br.com.clinicaviene.dto.RegistroAuditoria;
import br.com.clinicaviene.dto.SolicitacaoMasterResponse;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.dto.UsuarioResponse;
import br.com.clinicaviene.entity.SolicitacaoMaster;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AcaoAuditoria;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.enums.SituacaoSolicitacaoMaster;
import br.com.clinicaviene.enums.StatusUsuario;
import br.com.clinicaviene.enums.TipoSolicitacaoMaster;
import br.com.clinicaviene.exceptions.ConflitoException;
import br.com.clinicaviene.exceptions.RecursoNaoEncontradoException;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.SolicitacaoMasterRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import br.com.clinicaviene.util.CpfHasher;
import br.com.clinicaviene.util.CpfUtils;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Solicitação de novo MASTER (D-114): só o DEV cria MASTER; o MASTER pede, com justificativa. O DEV atende — o
 * usuário MASTER é criado com os dados da solicitação e a senha provisória que o DEV define — ou recusa. O MASTER que
 * pediu pode cancelar enquanto estiver pendente. Avisos em tempo real; tudo auditado.
 */
@Service
@RequiredArgsConstructor
public class SolicitacaoMasterService {

    private static final String ENTIDADE = "SolicitacaoMaster";
    private static final String PENDENTE_MESMA_PESSOA = "Já existe uma solicitação pendente para esta pessoa.";

    /** Evento para os avisos em tempo real (só o id: os eventos ficam guardados — D-108). */
    public record SolicitacaoMasterAlterada(UUID solicitacaoId) {}

    private final SolicitacaoMasterRepository solicitacaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioService usuarioService;
    private final CpfHasher cpfHasher;
    private final AuditoriaService auditoriaService;
    private final ApplicationEventPublisher eventos;
    private final Clock clock;

    @Transactional
    public SolicitacaoMasterResponse solicitar(NovaSolicitacaoMasterRequest pedido, UsuarioAutenticado ator) {
        if (ator.perfil() != Perfil.MASTER) {
            throw new AccessDeniedException("Só o MASTER solicita um novo MASTER");
        }
        String cpf = CpfUtils.normalizar(pedido.cpf());
        if (!CpfUtils.valido(cpf)) {
            throw new RegraNegocioException("CPF inválido.");
        }
        String hash = cpfHasher.calcular(cpf);
        if (usuarioRepository.existsByCpfHash(hash)) {
            throw new RegraNegocioException("Já existe um usuário com este CPF.");
        }
        String email = pedido.email().trim().toLowerCase();
        // conferido já aqui (e de novo ao atender): o DEV não descobre só na hora de criar
        if (usuarioRepository.existsByEmailIgnoreCase(email)) {
            throw new RegraNegocioException("Já existe um usuário com este e-mail.");
        }
        exigirSemPendente(hash);
        String telefone = pedido.telefone() == null || pedido.telefone().isBlank()
                ? null
                : pedido.telefone().trim();
        return registrar(new SolicitacaoMaster(
                pedido.nomeCompleto().trim(),
                cpf,
                hash,
                email,
                telefone,
                pedido.justificativa().trim(),
                ator.id(),
                agora()));
    }

    /** O MASTER pede ao DEV que promova um ADMIN ativo a MASTER (D-117). */
    @Transactional
    public SolicitacaoMasterResponse solicitarPromocao(UUID usuarioId, String justificativa, UsuarioAutenticado ator) {
        if (ator.perfil() != Perfil.MASTER) {
            throw new AccessDeniedException("Só o MASTER solicita um novo MASTER");
        }
        Usuario admin = adminAtivo(usuarioId);
        exigirSemPendente(admin.getCpfHash());
        return registrar(
                SolicitacaoMaster.promocao(admin, admin.getCpfHash(), justificativa.trim(), ator.id(), agora()));
    }

    /**
     * Grava, audita e avisa. Duas solicitações para a mesma pessoa ao mesmo tempo: o índice único do banco segura a
     * segunda, que vira 409 com a mesma mensagem da conferência.
     */
    private SolicitacaoMasterResponse registrar(SolicitacaoMaster nova) {
        SolicitacaoMaster s;
        try {
            s = solicitacaoRepository.saveAndFlush(nova);
        } catch (DataIntegrityViolationException e) {
            throw new ConflitoException(PENDENTE_MESMA_PESSOA);
        }
        auditoriaService.registrar(RegistroAuditoria.sobre(
                s.getSolicitadoPor(), AcaoAuditoria.SOLICITACAO_MASTER_CRIADA, ENTIDADE, s.getId()));
        eventos.publishEvent(new SolicitacaoMasterAlterada(s.getId()));
        return respostas(List.of(s)).getFirst();
    }

    private void exigirSemPendente(String cpfHash) {
        if (solicitacaoRepository.existsByCpfHashAndSituacao(cpfHash, SituacaoSolicitacaoMaster.PENDENTE)) {
            throw new RegraNegocioException(PENDENTE_MESMA_PESSOA);
        }
    }

    /** Só um ADMIN ativo pode ser promovido (PROFISSIONAL perderia registro e agenda — D-117). */
    private Usuario adminAtivo(UUID id) {
        Usuario u = usuarioRepository
                .findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado."));
        if (u.getPerfil() != Perfil.ADMIN || u.getStatus() != StatusUsuario.ATIVO) {
            throw new RegraNegocioException("Só um usuário ADMIN ativo pode ser promovido a MASTER.");
        }
        return u;
    }

    /** DEV: todas (as pendentes primeiro na tela); MASTER: as que ele fez. */
    @Transactional(readOnly = true)
    public List<SolicitacaoMasterResponse> listar(UsuarioAutenticado ator) {
        return switch (ator.perfil()) {
            case DEV -> respostas(solicitacaoRepository.findAllByOrderBySolicitadoEmDesc());
            case MASTER -> respostas(solicitacaoRepository.findBySolicitadoPorOrderBySolicitadoEmDesc(ator.id()));
            default -> throw new AccessDeniedException("Sem acesso às solicitações de MASTER");
        };
    }

    /**
     * Novo MASTER: o DEV cria o usuário com os dados da solicitação e a senha provisória (mesmas regras do cadastro de
     * usuário). Promoção: o DEV muda o perfil do ADMIN para MASTER (mesmas regras da mudança de perfil; as sessões
     * dele caem — D-086).
     */
    @Transactional
    public SolicitacaoMasterResponse atender(UUID id, String senhaProvisoria, UsuarioAutenticado ator) {
        exigirDev(ator);
        SolicitacaoMaster s = solicitacao(id);
        if (s.getSituacao() != SituacaoSolicitacaoMaster.PENDENTE) {
            throw new RegraNegocioException("Esta solicitação já foi respondida ou cancelada.");
        }
        UUID criado = null;
        if (s.getTipo() == TipoSolicitacaoMaster.PROMOCAO) {
            // o ADMIN pode ter sido desativado ou mudado de perfil enquanto o pedido esperava
            adminAtivo(s.getUsuarioAlvoId());
            usuarioService.alterarPerfil(s.getUsuarioAlvoId(), Perfil.MASTER, null, ator);
        } else {
            if (senhaProvisoria == null || senhaProvisoria.isBlank()) {
                throw new RegraNegocioException("Defina a senha provisória do novo MASTER.");
            }
            criado = usuarioService
                    .criar(
                            new NovoUsuarioDto(
                                    s.getNomeCompleto(),
                                    s.getCpf(),
                                    s.getEmail(),
                                    s.getTelefone(),
                                    Perfil.MASTER,
                                    null,
                                    null,
                                    null,
                                    null,
                                    senhaProvisoria),
                            ator)
                    .getId();
        }
        s.atender(ator.id(), criado, agora());
        solicitacaoRepository.flush();
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.SOLICITACAO_MASTER_ATENDIDA, ENTIDADE, id));
        eventos.publishEvent(new SolicitacaoMasterAlterada(id));
        return respostas(List.of(s)).getFirst();
    }

    @Transactional
    public SolicitacaoMasterResponse recusar(UUID id, String motivo, UsuarioAutenticado ator) {
        exigirDev(ator);
        SolicitacaoMaster s = solicitacao(id);
        s.recusar(ator.id(), motivo == null || motivo.isBlank() ? null : motivo.trim(), agora());
        solicitacaoRepository.flush();
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.SOLICITACAO_MASTER_RECUSADA, ENTIDADE, id));
        eventos.publishEvent(new SolicitacaoMasterAlterada(id));
        return respostas(List.of(s)).getFirst();
    }

    /** Só quem pediu desiste, enquanto estiver pendente. */
    @Transactional
    public SolicitacaoMasterResponse cancelar(UUID id, UsuarioAutenticado ator) {
        SolicitacaoMaster s = solicitacao(id);
        if (ator.perfil() != Perfil.MASTER || !ator.id().equals(s.getSolicitadoPor())) {
            throw new AccessDeniedException("Só o MASTER que pediu cancela a solicitação");
        }
        s.cancelar(ator.id(), agora());
        solicitacaoRepository.flush();
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.SOLICITACAO_MASTER_CANCELADA, ENTIDADE, id));
        eventos.publishEvent(new SolicitacaoMasterAlterada(id));
        return respostas(List.of(s)).getFirst();
    }

    private SolicitacaoMaster solicitacao(UUID id) {
        return solicitacaoRepository
                .findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Solicitação não encontrada."));
    }

    private static void exigirDev(UsuarioAutenticado ator) {
        if (ator.perfil() != Perfil.DEV) {
            throw new AccessDeniedException("Só o DEV cria MASTER");
        }
    }

    private List<SolicitacaoMasterResponse> respostas(List<SolicitacaoMaster> lista) {
        Map<UUID, String> nomes = usuarioRepository
                .findAllById(lista.stream()
                        .flatMap(s -> Stream.of(s.getSolicitadoPor(), s.getRespondidoPor()))
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(Usuario::getId, Usuario::getNomeCompleto));
        return lista.stream()
                .map(s -> new SolicitacaoMasterResponse(
                        s.getId(),
                        s.getTipo(),
                        s.getUsuarioAlvoId(),
                        s.getNomeCompleto(),
                        UsuarioResponse.mascararCpf(s.getCpf()),
                        s.getEmail(),
                        s.getTelefone(),
                        s.getJustificativa(),
                        s.getSituacao(),
                        nomes.get(s.getSolicitadoPor()),
                        s.getSolicitadoEm(),
                        s.getRespondidoPor() == null ? null : nomes.get(s.getRespondidoPor()),
                        s.getRespondidoEm(),
                        s.getRespostaMotivo(),
                        s.getUsuarioCriadoId()))
                .toList();
    }

    private Instant agora() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }
}
