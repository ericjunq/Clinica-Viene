package br.com.clinicaviene.service;

import br.com.clinicaviene.dto.CamposProntuario;
import br.com.clinicaviene.dto.ConfiguracaoProntuarioResponse;
import br.com.clinicaviene.dto.ConteudoRegistro;
import br.com.clinicaviene.dto.NovoRegistroAtendimentoRequest;
import br.com.clinicaviene.dto.ProcedimentosDoRegistroDto;
import br.com.clinicaviene.dto.ProntuarioResponse;
import br.com.clinicaviene.dto.RegistroAuditoria;
import br.com.clinicaviene.dto.RegistroParaAssinaturaDto;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.AdendoRegistro;
import br.com.clinicaviene.entity.Agendamento;
import br.com.clinicaviene.entity.Assinatura;
import br.com.clinicaviene.entity.AssinaturaRegistroAtendimento;
import br.com.clinicaviene.entity.CategoriaProcedimento;
import br.com.clinicaviene.entity.Paciente;
import br.com.clinicaviene.entity.PedidoOrcamento;
import br.com.clinicaviene.entity.Prontuario;
import br.com.clinicaviene.entity.RegistroAtendimento;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AcaoAuditoria;
import br.com.clinicaviene.enums.AlertaFicha;
import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.enums.StatusAgendamento;
import br.com.clinicaviene.exceptions.ConflitoException;
import br.com.clinicaviene.exceptions.RecursoNaoEncontradoException;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.AdendoRegistroRepository;
import br.com.clinicaviene.repository.AgendamentoRepository;
import br.com.clinicaviene.repository.AssinaturaRegistroAtendimentoRepository;
import br.com.clinicaviene.repository.AssinaturaRepository;
import br.com.clinicaviene.repository.CategoriaProcedimentoRepository;
import br.com.clinicaviene.repository.PacienteRepository;
import br.com.clinicaviene.repository.PedidoOrcamentoRepository;
import br.com.clinicaviene.repository.ProntuarioRepository;
import br.com.clinicaviene.repository.RegistroAtendimentoRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import br.com.clinicaviene.util.IdUtils;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Prontuário (Fase 4C — D-116, D-121): registros de atendimento e adendos. Só o profissional com vínculo ativo lê e
 * registra (ADMIN, MASTER e DEV nunca — D-088). Tudo imutável, cifrado, com hash e auditado. Único que usa os
 * repositories do prontuário (regra ArchUnit — D-105).
 */
@Service
@RequiredArgsConstructor
public class ProntuarioService {

    /** Categorias que pedem a ficha de saúde em dia (D-025, D-118): sem isso, alerta forte (não bloqueia). */
    static final Set<String> CATEGORIAS_INVASIVAS = Set.of("CIRURGIA", "IMPLANTE");

    private static final Set<StatusAgendamento> ATENDIDOS =
            Set.of(StatusAgendamento.PACIENTE_CHEGOU, StatusAgendamento.EM_ATENDIMENTO, StatusAgendamento.CONCLUIDO);
    private static final String REGISTRO = "RegistroAtendimento";
    private static final java.time.ZoneId FUSO_CLINICA = java.time.ZoneId.of("America/Bahia");

    private final ProntuarioRepository prontuarioRepository;
    private final RegistroAtendimentoRepository registroRepository;
    private final AdendoRegistroRepository adendoRepository;
    private final AgendamentoRepository agendamentoRepository;
    private final CategoriaProcedimentoRepository categoriaRepository;
    private final PacienteRepository pacienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final AcessoProntuarioService acessoProntuarioService;
    private final FichaAnamneseService fichaAnamneseService;
    private final ConfiguracaoProntuarioService configuracaoService;
    private final AuditoriaService auditoriaService;
    private final AssinaturaRegistroAtendimentoRepository assinaturaRegistroRepository;
    private final PedidoOrcamentoRepository pedidoOrcamentoRepository;
    private final AssinaturaRepository assinaturaRepository;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    /**
     * O prontuário do paciente: registros da área de quem lê com conteúdo; de outras áreas, só que houve atendimento
     * (data, área, profissional). Auditado.
     */
    @Transactional
    public ProntuarioResponse ler(UUID pacienteId, UsuarioAutenticado ator) {
        Paciente paciente = paciente(pacienteId);
        Usuario profissional = exigirVinculo(pacienteId, ator);
        List<RegistroAtendimento> registros = registroRepository.findByPacienteIdOrderByAtendidoEmDesc(pacienteId);
        Map<UUID, List<AdendoRegistro>> adendos = adendoRepository
                .findByRegistroIdInOrderByCriadoEmAsc(
                        registros.stream().map(RegistroAtendimento::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(AdendoRegistro::getRegistroId));
        Map<UUID, String> nomes = nomes(Stream.concat(
                registros.stream().map(RegistroAtendimento::getProfissionalId),
                adendos.values().stream().flatMap(List::stream).map(AdendoRegistro::getProfissionalId)));
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.PRONTUARIO_LIDO, "Paciente", pacienteId));
        Map<UUID, ProntuarioResponse.AssinaturaPaciente> assinaturas = assinaturasDoPaciente(registros);
        Set<UUID> enviados =
                pedidoOrcamentoRepository
                        .findByRegistroIdIn(registros.stream()
                                .map(RegistroAtendimento::getId)
                                .toList())
                        .stream()
                        .map(PedidoOrcamento::getRegistroId)
                        .collect(Collectors.toSet());
        List<ProntuarioResponse.Registro> lista = registros.stream()
                .map(r -> registro(
                        r,
                        profissional,
                        nomes,
                        adendos.getOrDefault(r.getId(), List.of()),
                        assinaturas.get(r.getId()),
                        enviados.contains(r.getId())))
                .toList();
        return new ProntuarioResponse(
                pacienteId,
                paciente.getNomeCompleto(),
                paciente.idade(LocalDate.now(clock.withZone(FUSO_CLINICA))),
                fichaAnamneseService.alertaParaProcedimento(pacienteId),
                configuracaoService.vigente(profissional.getAreaAtuacao()),
                lista);
    }

    /**
     * Registra (e assina) um atendimento. Só os campos ligados na área do profissional; procedimento só de categoria
     * da área. Cirurgia/implante com a ficha de saúde faltando, vencida ou não revisada exige a confirmação de ciência,
     * que fica no registro.
     */
    @Transactional
    public ProntuarioResponse.Registro registrar(
            UUID pacienteId,
            NovoRegistroAtendimentoRequest pedido,
            UsuarioAutenticado ator,
            String ip,
            String dispositivo) {
        paciente(pacienteId);
        Usuario profissional = exigirVinculo(pacienteId, ator);
        AreaAtuacao area = profissional.getAreaAtuacao();
        ConfiguracaoProntuarioResponse configuracao = configuracaoService.vigente(area);
        CamposProntuario campos = configuracao.campos();

        String queixa = campo(pedido.queixa(), campos.queixa(), "Queixa/motivo");
        String evolucao = campo(pedido.evolucao(), campos.evolucao(), "Resumo/evolução");
        String conduta = campo(pedido.conduta(), campos.conduta(), "Conduta/plano");
        String encaminhamento = campo(pedido.encaminhamento(), campos.encaminhamento(), "Encaminhamento");
        List<ConteudoRegistro.Procedimento> procedimentos = procedimentos(pedido.procedimentos(), campos, area);
        if (queixa == null
                && evolucao == null
                && conduta == null
                && encaminhamento == null
                && procedimentos.isEmpty()) {
            throw new RegraNegocioException("Preencha o registro do atendimento.");
        }

        Instant agora = agora();
        Instant atendidoEm = agora;
        if (pedido.agendamentoId() != null) {
            Agendamento a = agendamentoAtendido(pedido.agendamentoId(), pacienteId, ator.id());
            atendidoEm = Objects.requireNonNullElse(
                    a.getAtendimentoInicioEm(), Objects.requireNonNullElse(a.getChegadaEm(), a.getInicio()));
        }

        AlertaFicha alerta = null;
        if (procedimentos.stream().anyMatch(p -> CATEGORIAS_INVASIVAS.contains(p.categoriaCodigo()))) {
            alerta = fichaAnamneseService.alertaParaProcedimento(pacienteId);
            if (alerta != null && !Boolean.TRUE.equals(pedido.cienteAlertaFicha())) {
                throw new RegraNegocioException(mensagemAlerta(alerta)
                        + " Antes de cirurgia ou implante, confirme que está ciente para registrar.");
            }
        }

        Prontuario prontuario = prontuarioRepository
                .findByPacienteId(pacienteId)
                .orElseGet(() -> prontuarioRepository.save(new Prontuario(pacienteId, agora)));
        String conteudo = jsonMapper.writeValueAsString(
                new ConteudoRegistro(campos, queixa, evolucao, conduta, encaminhamento, procedimentos));
        UUID id = IdUtils.novoId();
        RegistroAtendimento r = RegistroAtendimento.builder()
                .id(id)
                .prontuarioId(prontuario.getId())
                .pacienteId(pacienteId)
                .profissionalId(ator.id())
                .areaAtuacao(area)
                .agendamentoId(pedido.agendamentoId())
                .configuracaoId(configuracao.id())
                .conteudo(conteudo)
                .hashConteudo(hashRegistro(id, pacienteId, ator.id(), atendidoEm, conteudo))
                .alertaFicha(alerta)
                .atendidoEm(atendidoEm)
                .assinadoEm(agora)
                .ip(limitar(ip, 45))
                .dispositivo(limitar(dispositivo, 300))
                .build();
        try {
            registroRepository.saveAndFlush(r);
        } catch (DataIntegrityViolationException corrida) {
            throw new ConflitoException("Esta consulta já tem registro de atendimento. Para corrigir, use um adendo.");
        }
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.REGISTRO_ATENDIMENTO_CRIADO, REGISTRO, id));
        return registro(r, profissional, Map.of(ator.id(), profissional.getNomeCompleto()), List.of(), null, false);
    }

    /** Adendo (correção/complemento): só o autor do registro, ainda vinculado ao paciente. */
    @Transactional
    public ProntuarioResponse.Adendo adicionarAdendo(
            UUID registroId, String texto, UsuarioAutenticado ator, String ip, String dispositivo) {
        RegistroAtendimento r = registroRepository
                .findById(registroId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Registro de atendimento não encontrado."));
        Usuario profissional = exigirVinculo(r.getPacienteId(), ator);
        if (!r.getProfissionalId().equals(ator.id())) {
            throw new AccessDeniedException("Só quem fez o registro adiciona adendo a ele");
        }
        String limpo = texto.strip();
        Instant agora = agora();
        AdendoRegistro a = new AdendoRegistro(
                registroId,
                ator.id(),
                limpo,
                hashAdendo(registroId, ator.id(), agora, limpo),
                agora,
                limitar(ip, 45),
                limitar(dispositivo, 300));
        adendoRepository.save(a);
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.ADENDO_REGISTRO_CRIADO, REGISTRO, registroId));
        return adendo(a, profissional.getNomeCompleto());
    }

    /**
     * Para a assinatura do paciente na hora (D-136): só o autor do registro, ainda com acesso ao paciente, e só registro
     * com procedimentos ainda não assinado. Devolve o conteúdo decifrado para montar o PDF.
     */
    @Transactional
    public RegistroParaAssinaturaDto paraAssinatura(UUID registroId, UsuarioAutenticado ator) {
        if (ator.perfil() != Perfil.PROFISSIONAL) {
            throw new AccessDeniedException("Só o profissional autor do registro colhe a assinatura do paciente");
        }
        RegistroAtendimento r = registroRepository
                .findById(registroId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Registro de atendimento não encontrado."));
        exigirVinculo(r.getPacienteId(), ator);
        if (!r.getProfissionalId().equals(ator.id())) {
            throw new AccessDeniedException("Só quem fez o registro colhe a assinatura do paciente");
        }
        return pendenteDeAssinatura(r);
    }

    /**
     * Para a assinatura pelo link (D-137): quem chama já conferiu o token e o CPF de quem assina. Sem usuário logado.
     */
    @Transactional
    public RegistroParaAssinaturaDto paraAssinaturaPeloLink(UUID registroId) {
        RegistroAtendimento r = registroRepository
                .findById(registroId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Registro de atendimento não encontrado."));
        return pendenteDeAssinatura(r);
    }

    private RegistroParaAssinaturaDto pendenteDeAssinatura(RegistroAtendimento r) {
        UUID registroId = r.getId();
        Usuario profissional = usuarioRepository.findById(r.getProfissionalId()).orElseThrow();
        ConteudoRegistro conteudo = jsonMapper.readValue(r.getConteudo(), ConteudoRegistro.class);
        if (conteudo.procedimentos() == null || conteudo.procedimentos().isEmpty()) {
            throw new RegraNegocioException(
                    "Este registro não tem procedimentos: não precisa da assinatura do paciente.");
        }
        if (assinaturaRegistroRepository.findByRegistroId(registroId).isPresent()) {
            throw new ConflitoException("O paciente já assinou este registro.");
        }
        return new RegistroParaAssinaturaDto(r, conteudo, profissional, paciente(r.getPacienteId()));
    }

    /**
     * Procedimentos do registro para o pedido de orçamento à recepção (D-140): só o autor, ainda com acesso ao paciente.
     * Sai só categoria e descrição — nada das anotações clínicas.
     */
    @Transactional
    public ProcedimentosDoRegistroDto procedimentosParaRecepcao(UUID registroId, UsuarioAutenticado ator) {
        if (ator.perfil() != Perfil.PROFISSIONAL) {
            throw new AccessDeniedException("Só o profissional autor do registro envia os procedimentos à recepção");
        }
        RegistroAtendimento r = registroRepository
                .findById(registroId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Registro de atendimento não encontrado."));
        exigirVinculo(r.getPacienteId(), ator);
        if (!r.getProfissionalId().equals(ator.id())) {
            throw new AccessDeniedException("Só quem fez o registro envia os procedimentos à recepção");
        }
        ConteudoRegistro conteudo = jsonMapper.readValue(r.getConteudo(), ConteudoRegistro.class);
        if (conteudo.procedimentos() == null || conteudo.procedimentos().isEmpty()) {
            throw new RegraNegocioException("Este registro não tem procedimentos para enviar à recepção.");
        }
        return new ProcedimentosDoRegistroDto(
                r.getId(), r.getPacienteId(), r.getProfissionalId(), conteudo.procedimentos());
    }

    // --- apoio ---

    private Map<UUID, ProntuarioResponse.AssinaturaPaciente> assinaturasDoPaciente(
            List<RegistroAtendimento> registros) {
        List<AssinaturaRegistroAtendimento> ligacoes = assinaturaRegistroRepository.findByRegistroIdIn(
                registros.stream().map(RegistroAtendimento::getId).toList());
        Map<UUID, Assinatura> porDocumento = assinaturaRepository
                .findByDocumentoIdIn(ligacoes.stream()
                        .map(AssinaturaRegistroAtendimento::getDocumentoId)
                        .toList())
                .stream()
                .collect(Collectors.toMap(Assinatura::getDocumentoId, a -> a, (a, b) -> a));
        Map<UUID, ProntuarioResponse.AssinaturaPaciente> resultado = new java.util.HashMap<>();
        for (AssinaturaRegistroAtendimento l : ligacoes) {
            Assinatura a = porDocumento.get(l.getDocumentoId());
            if (a != null) {
                resultado.put(
                        l.getRegistroId(),
                        new ProntuarioResponse.AssinaturaPaciente(
                                a.getNomeSignatario(), a.getTipoSignatario(), a.getMetodo(), a.getAssinadoEm()));
            }
        }
        return resultado;
    }

    private ProntuarioResponse.Registro registro(
            RegistroAtendimento r,
            Usuario leitor,
            Map<UUID, String> nomes,
            List<AdendoRegistro> adendos,
            ProntuarioResponse.AssinaturaPaciente assinaturaPaciente,
            boolean enviadoARecepcao) {
        boolean restrito = r.getAreaAtuacao() != leitor.getAreaAtuacao();
        boolean meu = r.getProfissionalId().equals(leitor.getId());
        if (restrito) {
            return new ProntuarioResponse.Registro(
                    r.getId(),
                    r.getAreaAtuacao(),
                    nomes.get(r.getProfissionalId()),
                    r.getAgendamentoId(),
                    r.getAtendidoEm(),
                    r.getAssinadoEm(),
                    null,
                    true,
                    null,
                    true,
                    meu,
                    List.of(),
                    false,
                    null,
                    false);
        }
        boolean integro = r.getHashConteudo()
                .equals(hashRegistro(
                        r.getId(), r.getPacienteId(), r.getProfissionalId(), r.getAtendidoEm(), r.getConteudo()));
        ConteudoRegistro conteudo = jsonMapper.readValue(r.getConteudo(), ConteudoRegistro.class);
        boolean pedeAssinatura =
                conteudo.procedimentos() != null && !conteudo.procedimentos().isEmpty();
        return new ProntuarioResponse.Registro(
                r.getId(),
                r.getAreaAtuacao(),
                nomes.get(r.getProfissionalId()),
                r.getAgendamentoId(),
                r.getAtendidoEm(),
                r.getAssinadoEm(),
                r.getAlertaFicha(),
                false,
                conteudo,
                integro,
                meu,
                adendos.stream()
                        .map(a -> adendo(a, nomes.get(a.getProfissionalId())))
                        .toList(),
                pedeAssinatura,
                assinaturaPaciente,
                enviadoARecepcao);
    }

    private ProntuarioResponse.Adendo adendo(AdendoRegistro a, String nome) {
        boolean integro = a.getHashConteudo()
                .equals(hashAdendo(a.getRegistroId(), a.getProfissionalId(), a.getCriadoEm(), a.getTexto()));
        return new ProntuarioResponse.Adendo(a.getId(), nome, a.getTexto(), a.getCriadoEm(), integro);
    }

    private List<ConteudoRegistro.Procedimento> procedimentos(
            List<NovoRegistroAtendimentoRequest.Procedimento> pedidos, CamposProntuario campos, AreaAtuacao area) {
        if (pedidos == null || pedidos.isEmpty()) {
            return List.of();
        }
        if (!campos.procedimentos()) {
            throw new RegraNegocioException("Procedimentos não fazem parte do registro nesta área.");
        }
        List<ConteudoRegistro.Procedimento> lista = new ArrayList<>();
        for (NovoRegistroAtendimentoRequest.Procedimento p : pedidos) {
            CategoriaProcedimento c = categoriaRepository
                    .findById(p.categoriaId())
                    .filter(cat -> cat.getAreaAtuacao() == area)
                    .orElseThrow(
                            () -> new RegraNegocioException("Categoria de procedimento não encontrada nesta área."));
            String dente = texto(p.denteRegiao());
            if (dente != null && !campos.denteRegiao()) {
                throw new RegraNegocioException("Dente/região não faz parte do registro nesta área.");
            }
            lista.add(new ConteudoRegistro.Procedimento(
                    c.getId(), c.getCodigo(), c.getNome(), p.descricao().strip(), dente));
        }
        return lista;
    }

    private Agendamento agendamentoAtendido(UUID agendamentoId, UUID pacienteId, UUID profissionalId) {
        Agendamento a = agendamentoRepository
                .findById(agendamentoId)
                .filter(ag -> ag.getPacienteId().equals(pacienteId)
                        && ag.getProfissionalId().equals(profissionalId))
                .orElseThrow(
                        () -> new RegraNegocioException("Consulta não encontrada para este paciente e profissional."));
        if (!ATENDIDOS.contains(a.getStatus())) {
            throw new RegraNegocioException("A consulta ainda não teve a chegada do paciente registrada.");
        }
        if (registroRepository.existsByAgendamentoId(agendamentoId)) {
            throw new ConflitoException("Esta consulta já tem registro de atendimento. Para corrigir, use um adendo.");
        }
        return a;
    }

    /**
     * Só o profissional com vínculo ativo ou acesso de emergência vigente (D-122); ADMIN, MASTER e DEV nunca (D-088).
     * Devolve o profissional.
     */
    private Usuario exigirVinculo(UUID pacienteId, UsuarioAutenticado ator) {
        acessoProntuarioService.exigirAcessoClinico(pacienteId, ator, AcessoProntuarioService.RECURSO_PRONTUARIO);
        return usuarioRepository.findById(ator.id()).orElseThrow(() -> new AccessDeniedException("Usuário inválido"));
    }

    private Paciente paciente(UUID id) {
        return pacienteRepository
                .findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Paciente não encontrado."));
    }

    private Map<UUID, String> nomes(Stream<UUID> ids) {
        return usuarioRepository.findAllById(ids.collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(Usuario::getId, Usuario::getNomeCompleto));
    }

    private static String campo(String valor, boolean ligado, String nome) {
        String limpo = texto(valor);
        if (limpo != null && !ligado) {
            throw new RegraNegocioException(nome + " não faz parte do registro nesta área.");
        }
        return limpo;
    }

    private static String texto(String valor) {
        if (valor == null) {
            return null;
        }
        String s = valor.strip();
        return s.isEmpty() ? null : s;
    }

    static String mensagemAlerta(AlertaFicha alerta) {
        return switch (alerta) {
            case SEM_FICHA -> "O paciente não tem ficha de saúde assinada.";
            case FICHA_VENCIDA -> "A ficha de saúde do paciente está vencida.";
            case FICHA_NAO_REVISADA -> "A ficha de saúde mais recente ainda não foi revisada com o paciente.";
        };
    }

    static String hashRegistro(UUID id, UUID pacienteId, UUID profissionalId, Instant atendidoEm, String conteudo) {
        return sha256(id + "|" + pacienteId + "|" + profissionalId + "|" + atendidoEm.truncatedTo(ChronoUnit.MICROS)
                + "|" + conteudo);
    }

    static String hashAdendo(UUID registroId, UUID profissionalId, Instant criadoEm, String texto) {
        return sha256(registroId + "|" + profissionalId + "|" + criadoEm.truncatedTo(ChronoUnit.MICROS) + "|" + texto);
    }

    private static String sha256(String texto) {
        try {
            return HexFormat.of()
                    .formatHex(MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String limitar(String valor, int maximo) {
        return valor == null || valor.length() <= maximo ? valor : valor.substring(0, maximo);
    }

    private Instant agora() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }
}
