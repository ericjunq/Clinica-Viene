package br.com.clinicaviene.service;

import br.com.clinicaviene.auth.AgendaPermissoes;
import br.com.clinicaviene.config.ProntuarioProperties;
import br.com.clinicaviene.dto.RegistroAuditoria;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.dto.VinculoResponse;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.entity.VinculoProfissionalPaciente;
import br.com.clinicaviene.enums.AcaoAuditoria;
import br.com.clinicaviene.enums.OrigemVinculo;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.exceptions.PacienteNaoEncontradoException;
import br.com.clinicaviene.exceptions.RecursoNaoEncontradoException;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.AgendamentoRepository;
import br.com.clinicaviene.repository.PacienteRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import br.com.clinicaviene.repository.VinculoProfissionalPacienteRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Vínculo profissional↔paciente (D-004, D-088, D-118): é o que dá ao profissional acesso à ficha de saúde e ao
 * prontuário do paciente.
 *
 * <ul>
 *   <li>Criado sozinho no <b>check-in</b> (chegada registrada) da consulta, se ainda não houver vínculo ativo.
 *   <li>Recepção e MASTER criam, encerram e transferem, sempre com motivo; veem só metadados.
 *   <li>Encerra sozinho quando o último atendimento passou do prazo de inatividade (padrão 18 meses) e não há consulta
 *       agendada/confirmada com aquele profissional.
 * </ul>
 *
 * Nunca apagado; tudo auditado.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VinculoService {

    private static final String ENTIDADE = "Vinculo";
    static final String MOTIVO_CHECKIN = "Chegada do paciente à consulta (check-in).";
    static final String MOTIVO_INATIVIDADE =
            "Encerrado automaticamente: sem atendimento no período e sem consulta marcada.";

    private final VinculoProfissionalPacienteRepository vinculoRepository;
    private final AgendamentoRepository agendamentoRepository;
    private final PacienteRepository pacienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final DisponibilidadeService disponibilidadeService;
    private final AuditoriaService auditoriaService;
    private final ProntuarioProperties prontuario;
    private final Clock clock;

    /** Chamado na transação do check-in: abre o vínculo se ainda não houver um ativo (D-118). */
    @Transactional
    public void registrarCheckIn(UUID pacienteId, UUID profissionalId, UUID quemRegistrou) {
        if (vinculoRepository.ativo(pacienteId, profissionalId).isEmpty()) {
            criar(pacienteId, profissionalId, OrigemVinculo.CHECKIN, MOTIVO_CHECKIN, null, quemRegistrou);
        }
    }

    /** O profissional tem vínculo ativo com o paciente? (acesso à ficha de saúde e ao prontuário) */
    @Transactional(readOnly = true)
    public boolean temVinculoAtivo(UUID pacienteId, UUID profissionalId) {
        return vinculoRepository.ativo(pacienteId, profissionalId).isPresent();
    }

    /** Profissionais com vínculo ativo com o paciente (para avisar do acesso de emergência — D-125). */
    @Transactional(readOnly = true)
    public List<UUID> profissionaisComVinculoAtivo(UUID pacienteId) {
        return vinculoRepository.findByPacienteIdOrderByInicioDesc(pacienteId).stream()
                .filter(v -> v.getFim() == null)
                .map(v -> v.getProfissionalId())
                .distinct()
                .toList();
    }

    /**
     * Vínculos do paciente. Recepção e MASTER veem todos (só metadados); o profissional, só os dele com o paciente. A
     * consulta é auditada: saber quem atende o paciente (ex.: psicologia) já é informação sensível.
     */
    @Transactional
    public List<VinculoResponse> listar(UUID pacienteId, UsuarioAutenticado ator) {
        boolean gestao = AgendaPermissoes.gerenciaAgenda(ator.perfil());
        if (!gestao && ator.perfil() != Perfil.PROFISSIONAL) {
            throw new AccessDeniedException("Sem acesso aos vínculos do paciente");
        }
        exigirPaciente(pacienteId);
        List<VinculoProfissionalPaciente> lista =
                vinculoRepository.findByPacienteIdOrderByInicioDesc(pacienteId).stream()
                        .filter(v -> gestao || v.getProfissionalId().equals(ator.id()))
                        .toList();
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.VINCULOS_CONSULTADOS, "Paciente", pacienteId));
        return respostas(lista);
    }

    @Transactional
    public VinculoResponse criarManual(UUID pacienteId, UUID profissionalId, String motivo, UsuarioAutenticado ator) {
        exigirGestao(ator);
        exigirPaciente(pacienteId);
        disponibilidadeService.profissional(profissionalId);
        exigirSemAtivo(pacienteId, profissionalId);
        return respostas(List.of(
                        criar(pacienteId, profissionalId, OrigemVinculo.MANUAL, motivo.trim(), null, ator.id())))
                .getFirst();
    }

    @Transactional
    public VinculoResponse encerrar(UUID id, String motivo, UsuarioAutenticado ator) {
        exigirGestao(ator);
        VinculoProfissionalPaciente v = vinculo(id);
        v.encerrar(ator.id(), motivo.trim(), agora());
        vinculoRepository.flush();
        auditoriaService.registrar(new RegistroAuditoria(
                ator.id(),
                AcaoAuditoria.VINCULO_ENCERRADO,
                ENTIDADE,
                id.toString(),
                "profissional " + v.getProfissionalId()));
        return respostas(List.of(v)).getFirst();
    }

    /** Transferência = encerra este vínculo e abre outro, com o novo profissional, ligado a ele (D-004). */
    @Transactional
    public VinculoResponse transferir(UUID id, UUID novoProfissionalId, String motivo, UsuarioAutenticado ator) {
        exigirGestao(ator);
        VinculoProfissionalPaciente anterior = vinculo(id);
        if (!anterior.ativo()) {
            throw new RegraNegocioException("Este vínculo já foi encerrado.");
        }
        if (anterior.getProfissionalId().equals(novoProfissionalId)) {
            throw new RegraNegocioException("Escolha outro profissional para a transferência.");
        }
        disponibilidadeService.profissional(novoProfissionalId);
        exigirSemAtivo(anterior.getPacienteId(), novoProfissionalId);
        String texto = motivo.trim();
        anterior.encerrar(ator.id(), "Transferido: " + texto, agora());
        vinculoRepository.flush();
        VinculoProfissionalPaciente novo = criar(
                anterior.getPacienteId(),
                novoProfissionalId,
                OrigemVinculo.TRANSFERENCIA,
                texto,
                anterior.getId(),
                ator.id());
        auditoriaService.registrar(new RegistroAuditoria(
                ator.id(), AcaoAuditoria.VINCULO_TRANSFERIDO, ENTIDADE, id.toString(), "novo vínculo " + novo.getId()));
        return respostas(List.of(novo)).getFirst();
    }

    /** Tarefa diária: encerra os vínculos inativos (D-118). */
    @Scheduled(cron = "${clinicaviene.prontuario.encerramento-vinculos-cron}", zone = "America/Bahia")
    @Transactional
    public void encerrarInativosAgendado() {
        int encerrados = encerrarInativos(agora());
        if (encerrados > 0) {
            log.info("Vínculos encerrados por inatividade: {}", encerrados);
        }
    }

    /**
     * Encerra os vínculos cujo último atendimento (ou o início do vínculo, se for mais recente) passou do prazo de
     * inatividade e que não têm consulta agendada/confirmada com aquele profissional. Devolve quantos encerrou.
     */
    @Transactional
    public int encerrarInativos(Instant agora) {
        Instant limite = ZonedDateTime.ofInstant(agora, clock.getZone())
                .minus(prontuario.inatividadeVinculo())
                .toInstant();
        int encerrados = 0;
        for (VinculoProfissionalPaciente v : vinculoRepository.ativosIniciadosAntesDe(limite)) {
            Instant referencia = agendamentoRepository
                    .ultimoAtendimento(v.getPacienteId(), v.getProfissionalId())
                    .filter(ultimo -> ultimo.isAfter(v.getInicio()))
                    .orElse(v.getInicio());
            if (referencia.isBefore(limite)
                    && !agendamentoRepository.temConsultaFuturaEmAberto(
                            v.getPacienteId(), v.getProfissionalId(), agora)) {
                v.encerrar(null, MOTIVO_INATIVIDADE, agora);
                auditoriaService.registrar(new RegistroAuditoria(
                        null,
                        AcaoAuditoria.VINCULO_ENCERRADO,
                        ENTIDADE,
                        v.getId().toString(),
                        "inatividade"));
                encerrados++;
            }
        }
        vinculoRepository.flush();
        return encerrados;
    }

    private VinculoProfissionalPaciente criar(
            UUID pacienteId, UUID profissionalId, OrigemVinculo origem, String motivo, UUID anterior, UUID autor) {
        VinculoProfissionalPaciente v = vinculoRepository.saveAndFlush(
                new VinculoProfissionalPaciente(pacienteId, profissionalId, origem, motivo, anterior, autor, agora()));
        auditoriaService.registrar(new RegistroAuditoria(
                autor,
                AcaoAuditoria.VINCULO_CRIADO,
                ENTIDADE,
                v.getId().toString(),
                origem + " profissional " + profissionalId));
        return v;
    }

    private void exigirSemAtivo(UUID pacienteId, UUID profissionalId) {
        if (vinculoRepository.ativo(pacienteId, profissionalId).isPresent()) {
            throw new RegraNegocioException("O paciente já tem vínculo ativo com este profissional.");
        }
    }

    private void exigirPaciente(UUID pacienteId) {
        if (!pacienteRepository.existsById(pacienteId)) {
            throw new PacienteNaoEncontradoException();
        }
    }

    private VinculoProfissionalPaciente vinculo(UUID id) {
        return vinculoRepository
                .findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Vínculo não encontrado."));
    }

    private static void exigirGestao(UsuarioAutenticado ator) {
        if (!AgendaPermissoes.gerenciaAgenda(ator.perfil())) {
            throw new AccessDeniedException("Só a recepção e o MASTER gerenciam vínculos");
        }
    }

    private List<VinculoResponse> respostas(List<VinculoProfissionalPaciente> lista) {
        Set<UUID> ids = lista.stream()
                .flatMap(v -> Stream.of(v.getProfissionalId(), v.getCriadoPor(), v.getEncerradoPor()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, Usuario> usuarios = usuarioRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Usuario::getId, Function.identity()));
        Function<UUID, String> nome = u ->
                u == null || !usuarios.containsKey(u) ? null : usuarios.get(u).getNomeCompleto();
        return lista.stream()
                .map(v -> {
                    Usuario prof = usuarios.get(v.getProfissionalId());
                    return new VinculoResponse(
                            v.getId(),
                            v.getPacienteId(),
                            v.getProfissionalId(),
                            nome.apply(v.getProfissionalId()),
                            prof == null ? null : prof.getAreaAtuacao(),
                            v.getOrigem(),
                            v.getInicio(),
                            nome.apply(v.getCriadoPor()),
                            v.getMotivo(),
                            v.getVinculoAnteriorId(),
                            v.getFim(),
                            nome.apply(v.getEncerradoPor()),
                            v.getMotivoEncerramento(),
                            v.ativo());
                })
                .toList();
    }

    private Instant agora() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }
}
