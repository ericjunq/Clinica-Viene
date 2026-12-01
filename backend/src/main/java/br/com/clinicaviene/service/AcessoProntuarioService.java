package br.com.clinicaviene.service;

import br.com.clinicaviene.config.ProntuarioProperties;
import br.com.clinicaviene.dto.AcessoClinicoResponse;
import br.com.clinicaviene.dto.AcessoEmergenciaResponse;
import br.com.clinicaviene.dto.RegistroAuditoria;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.AcessoEmergencia;
import br.com.clinicaviene.entity.Paciente;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AcaoAuditoria;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.exceptions.RecursoNaoEncontradoException;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.AcessoEmergenciaRepository;
import br.com.clinicaviene.repository.PacienteRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Quem acessa o conteúdo clínico de um paciente (ficha de saúde e prontuário — D-088, D-122): o PROFISSIONAL com
 * vínculo ativo ou com acesso de emergência vigente. ADMIN, MASTER e DEV nunca. O acesso de emergência ("break-glass",
 * D-007) é para o profissional sem vínculo, com justificativa, por tempo limitado, só nas áreas que permitem (D-120);
 * o MASTER é avisado (sem conteúdo clínico) e todo uso fica na auditoria.
 */
@Service
@RequiredArgsConstructor
public class AcessoProntuarioService {

    /** Para o MASTER acompanhar os acessos de emergência recentes. */
    static final Duration JANELA_LISTA = Duration.ofDays(90);

    private final VinculoService vinculoService;
    private final AcessoEmergenciaRepository acessoRepository;
    private final ConfiguracaoProntuarioService configuracaoService;
    private final PacienteRepository pacienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService;
    private final ProntuarioProperties propriedades;
    private final ApplicationEventPublisher eventos;
    private final Clock clock;

    /** Acesso de emergência aberto — o MASTER é avisado depois do commit. */
    public record AcessoEmergenciaAberto(UUID acessoId) {}

    /**
     * Exige acesso ao conteúdo clínico do paciente. Quando o acesso vem da emergência, o uso também fica na auditoria
     * ({@code ACESSO_EMERGENCIA_USADO}). Chamar dentro de uma transação de escrita (grava auditoria).
     */
    @Transactional
    public void exigirAcessoClinico(UUID pacienteId, UsuarioAutenticado ator) {
        if (ator.perfil() != Perfil.PROFISSIONAL) {
            throw new AccessDeniedException("Só o profissional de saúde acessa o conteúdo clínico");
        }
        if (vinculoService.temVinculoAtivo(pacienteId, ator.id())) {
            return;
        }
        if (emergenciaVigente(pacienteId, ator.id()).isPresent()) {
            auditoriaService.registrar(
                    RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.ACESSO_EMERGENCIA_USADO, "Paciente", pacienteId));
            return;
        }
        throw new AccessDeniedException("Só o profissional vinculado ao paciente acessa o conteúdo clínico");
    }

    /** O que a tela do profissional precisa saber para oferecer (ou não) o acesso de emergência. Sem dado clínico. */
    @Transactional(readOnly = true)
    public AcessoClinicoResponse situacao(UUID pacienteId, UsuarioAutenticado ator) {
        if (ator.perfil() != Perfil.PROFISSIONAL) {
            throw new AccessDeniedException("Só para profissional de saúde");
        }
        paciente(pacienteId);
        Usuario profissional = profissional(ator);
        boolean vinculado = vinculoService.temVinculoAtivo(pacienteId, ator.id());
        Instant emergenciaAte = emergenciaVigente(pacienteId, ator.id()).map(AcessoEmergencia::getFim).orElse(null);
        boolean permitida = configuracaoService.vigente(profissional.getAreaAtuacao()).campos().emergenciaPermitida();
        return new AcessoClinicoResponse(vinculado, emergenciaAte, permitida, propriedades.duracaoEmergencia().toHours());
    }

    /**
     * Abre o acesso de emergência: só PROFISSIONAL sem vínculo, área com emergência permitida, justificativa
     * obrigatória. Se já houver um vigente, devolve esse (não prorroga).
     */
    @Transactional
    public AcessoEmergenciaResponse abrirEmergencia(
            UUID pacienteId, String justificativa, UsuarioAutenticado ator, String ip, String dispositivo) {
        if (ator.perfil() != Perfil.PROFISSIONAL) {
            throw new AccessDeniedException("Só profissional de saúde usa o acesso de emergência (D-088)");
        }
        String motivo = justificativa == null ? "" : justificativa.strip();
        if (motivo.length() < 20) {
            throw new RegraNegocioException("Explique o motivo do acesso de emergência (pelo menos 20 caracteres).");
        }
        Paciente paciente = paciente(pacienteId);
        Usuario profissional = profissional(ator);
        if (vinculoService.temVinculoAtivo(pacienteId, ator.id())) {
            throw new RegraNegocioException("Você já tem vínculo com este paciente: o acesso de emergência não é necessário.");
        }
        if (!configuracaoService.vigente(profissional.getAreaAtuacao()).campos().emergenciaPermitida()) {
            throw new RegraNegocioException("O acesso de emergência não está liberado para a sua área.");
        }
        Optional<AcessoEmergencia> vigente = emergenciaVigente(pacienteId, ator.id());
        if (vigente.isPresent()) {
            return resposta(vigente.get(), profissional.getNomeCompleto(), paciente.getNomeCompleto());
        }
        Instant agora = agora();
        AcessoEmergencia acesso = acessoRepository.save(new AcessoEmergencia(
                pacienteId, ator.id(), motivo, agora, agora.plus(propriedades.duracaoEmergencia()),
                limitar(ip, 45), limitar(dispositivo, 300)));
        auditoriaService.registrar(RegistroAuditoria.sobre(
                ator.id(), AcaoAuditoria.ACESSO_EMERGENCIA_ABERTO, "AcessoEmergencia", acesso.getId()));
        eventos.publishEvent(new AcessoEmergenciaAberto(acesso.getId()));
        return resposta(acesso, profissional.getNomeCompleto(), paciente.getNomeCompleto());
    }

    /** Acessos de emergência dos últimos 90 dias, para o MASTER — sem a justificativa (pode ter dado clínico). */
    @Transactional
    public List<AcessoEmergenciaResponse> listarParaMaster(UsuarioAutenticado ator) {
        if (!ator.eh(Perfil.MASTER)) {
            throw new AccessDeniedException("Só o MASTER acompanha os acessos de emergência");
        }
        List<AcessoEmergencia> acessos = acessoRepository.findTop100ByInicioAfterOrderByInicioDesc(agora().minus(JANELA_LISTA));
        Set<UUID> usuarios = new HashSet<>();
        Set<UUID> pacientes = new HashSet<>();
        acessos.forEach(a -> {
            usuarios.add(a.getProfissionalId());
            pacientes.add(a.getPacienteId());
        });
        Map<UUID, String> nomesUsuarios = usuarioRepository.findAllById(usuarios).stream()
                .collect(Collectors.toMap(Usuario::getId, Usuario::getNomeCompleto));
        Map<UUID, String> nomesPacientes = pacienteRepository.findAllById(pacientes).stream()
                .collect(Collectors.toMap(Paciente::getId, Paciente::getNomeCompleto, (a, b) -> a));
        auditoriaService.registrar(RegistroAuditoria.de(ator.id(), AcaoAuditoria.ACESSOS_EMERGENCIA_CONSULTADOS));
        return acessos.stream()
                .map(a -> resposta(a, nomesUsuarios.get(a.getProfissionalId()), nomesPacientes.get(a.getPacienteId())))
                .toList();
    }

    private AcessoEmergenciaResponse resposta(AcessoEmergencia a, String profissionalNome, String pacienteNome) {
        return new AcessoEmergenciaResponse(
                a.getId(), a.getPacienteId(), pacienteNome, a.getProfissionalId(), profissionalNome, a.getInicio(),
                a.getFim(), a.vigente(agora()));
    }

    private Optional<AcessoEmergencia> emergenciaVigente(UUID pacienteId, UUID profissionalId) {
        Instant agora = agora();
        return acessoRepository.findFirstByPacienteIdAndProfissionalIdOrderByFimDesc(pacienteId, profissionalId)
                .filter(a -> a.vigente(agora));
    }

    private Paciente paciente(UUID id) {
        return pacienteRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Paciente não encontrado."));
    }

    private Usuario profissional(UsuarioAutenticado ator) {
        return usuarioRepository.findById(ator.id()).orElseThrow(() -> new AccessDeniedException("Usuário inválido"));
    }

    private static String limitar(String valor, int maximo) {
        return valor == null || valor.length() <= maximo ? valor : valor.substring(0, maximo);
    }

    private Instant agora() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }
}
