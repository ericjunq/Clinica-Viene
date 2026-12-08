package br.com.clinicaviene.service;

import br.com.clinicaviene.config.AgendaProperties;
import br.com.clinicaviene.dto.ConfiguracaoFinanceiraRequest;
import br.com.clinicaviene.dto.ConfiguracaoFinanceiraResponse;
import br.com.clinicaviene.dto.ExemplosFinanceiroResponse;
import br.com.clinicaviene.dto.NovaTaxaRequest;
import br.com.clinicaviene.dto.NovoRepasseRequest;
import br.com.clinicaviene.dto.RegistroAuditoria;
import br.com.clinicaviene.dto.RepasseResponse;
import br.com.clinicaviene.dto.TaxaResponse;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.CategoriaProcedimento;
import br.com.clinicaviene.entity.ConfiguracaoFinanceira;
import br.com.clinicaviene.entity.ConfiguracaoPermissaoFinanceira;
import br.com.clinicaviene.entity.ConfiguracaoRepasse;
import br.com.clinicaviene.entity.ConfiguracaoTaxa;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AcaoAuditoria;
import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.enums.FormaPagamento;
import br.com.clinicaviene.enums.ModoCalculo;
import br.com.clinicaviene.enums.MomentoRepasseCarne;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.enums.SituacaoVigencia;
import br.com.clinicaviene.exceptions.RecursoNaoEncontradoException;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.CategoriaProcedimentoRepository;
import br.com.clinicaviene.repository.ConfiguracaoFinanceiraRepository;
import br.com.clinicaviene.repository.ConfiguracaoPermissaoFinanceiraRepository;
import br.com.clinicaviene.repository.ConfiguracaoRepasseRepository;
import br.com.clinicaviene.repository.ConfiguracaoTaxaRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Configurações do financeiro (D-126): taxas por forma/parcelas, % de repasse por categoria e configurações gerais.
 * Só o MASTER e o DEV alteram; mudar = nova linha com vigência a partir de uma data (nunca retroativa) — o passado
 * fica (somente inclusão no banco) e os pagamentos guardam o que usaram. A recepção lê taxas e configurações gerais
 * (para orçar e cobrar).
 */
@Service
@RequiredArgsConstructor
public class ConfiguracaoFinanceiraService {

    private static final String ENTIDADE = "ConfiguracaoFinanceira";
    /** Padrões enquanto ninguém salvou a configuração geral (D-126, D-038, D-036). */
    static final BigDecimal LIMITE_DESCONTO_PADRAO = new BigDecimal("10.0000");

    static final BigDecimal JUROS_CARNE_PADRAO = new BigDecimal("0.0000");

    private final ConfiguracaoTaxaRepository taxaRepository;
    private final ConfiguracaoRepasseRepository repasseRepository;
    private final ConfiguracaoFinanceiraRepository geralRepository;
    private final ConfiguracaoPermissaoFinanceiraRepository permissaoRepository;
    private final CategoriaProcedimentoRepository categoriaRepository;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService;
    private final AgendaProperties agenda;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    // --- taxas ---

    @Transactional(readOnly = true)
    public List<TaxaResponse> taxas(UsuarioAutenticado ator) {
        exigirLeitura(ator);
        List<ConfiguracaoTaxa> todas =
                taxaRepository.findAllByOrderByFormaAscParcelasAscVigenciaInicioDescCriadoEmDesc();
        Map<UUID, SituacaoVigencia> situacoes = situacoes(
                todas,
                t -> t.getForma() + ":" + t.getParcelas(),
                ConfiguracaoTaxa::getVigenciaInicio,
                ConfiguracaoTaxa::getId);
        Map<UUID, String> nomes =
                nomes(todas.stream().map(ConfiguracaoTaxa::getCriadoPor).collect(Collectors.toSet()));
        return todas.stream()
                .map(t -> new TaxaResponse(
                        t.getId(),
                        t.getForma(),
                        t.getParcelas(),
                        t.getPercentual(),
                        t.getValorFixo(),
                        t.getProvedor(),
                        t.getVigenciaInicio(),
                        situacoes.get(t.getId()),
                        nomes.get(t.getCriadoPor()),
                        t.getCriadoEm()))
                .toList();
    }

    @Transactional
    public TaxaResponse criarTaxa(NovaTaxaRequest pedido, UsuarioAutenticado ator) {
        exigirConfiguracao(ator);
        if (pedido.parcelas() < 1 || pedido.parcelas() > pedido.forma().maximoParcelas()) {
            throw new RegraNegocioException(
                    pedido.forma() == FormaPagamento.CREDITO
                            ? "O crédito vai de 1 a 12 parcelas."
                            : "Esta forma de pagamento não parcela pela operadora (use 1).");
        }
        exigirVigenciaSemRetroagir(pedido.vigenciaInicio());
        String provedor = pedido.provedor() == null || pedido.provedor().isBlank()
                ? null
                : pedido.provedor().trim();
        ConfiguracaoTaxa t = taxaRepository.save(new ConfiguracaoTaxa(
                pedido.forma(),
                pedido.parcelas(),
                pedido.percentual(),
                pedido.valorFixo() == null ? BigDecimal.ZERO.setScale(2) : pedido.valorFixo(),
                provedor,
                pedido.vigenciaInicio(),
                ator.id(),
                agora()));
        auditoriaService.registrar(new RegistroAuditoria(
                ator.id(),
                AcaoAuditoria.CONFIGURACAO_TAXA_CRIADA,
                ENTIDADE,
                t.getId().toString(),
                t.getForma() + " " + t.getParcelas() + "x a partir de " + t.getVigenciaInicio()));
        return taxas(ator).stream()
                .filter(r -> r.id().equals(t.getId()))
                .findFirst()
                .orElseThrow();
    }

    /** A taxa que vale numa data (para a calculadora e o snapshot do pagamento). */
    @Transactional(readOnly = true)
    public Optional<ConfiguracaoTaxa> taxaVigente(FormaPagamento forma, int parcelas, LocalDate data) {
        return taxaRepository.findAllByOrderByFormaAscParcelasAscVigenciaInicioDescCriadoEmDesc().stream()
                .filter(t -> t.getForma() == forma
                        && t.getParcelas() == parcelas
                        && !t.getVigenciaInicio().isAfter(data))
                .findFirst();
    }

    /** A taxa que vale hoje para cada forma + nº de parcelas configurada (para a simulação — D-129). */
    @Transactional(readOnly = true)
    public List<ConfiguracaoTaxa> taxasVigentesHoje() {
        LocalDate hoje = hoje();
        Set<String> vistas = new HashSet<>();
        return taxaRepository.findAllByOrderByFormaAscParcelasAscVigenciaInicioDescCriadoEmDesc().stream()
                .filter(t -> !t.getVigenciaInicio().isAfter(hoje))
                .filter(t -> vistas.add(t.getForma() + ":" + t.getParcelas()))
                .toList();
    }

    // --- repasses ---

    @Transactional(readOnly = true)
    public List<RepasseResponse> repasses(UsuarioAutenticado ator) {
        exigirConfiguracao(ator);
        List<ConfiguracaoRepasse> todos = repasseRepository.findAllByOrderByVigenciaInicioDescCriadoEmDesc();
        Map<UUID, SituacaoVigencia> situacoes = situacoes(
                todos,
                r -> r.getCategoriaId().toString(),
                ConfiguracaoRepasse::getVigenciaInicio,
                ConfiguracaoRepasse::getId);
        Map<UUID, CategoriaProcedimento> categorias = categoriaRepository
                .findAllById(
                        todos.stream().map(ConfiguracaoRepasse::getCategoriaId).collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(CategoriaProcedimento::getId, Function.identity()));
        Map<UUID, String> nomes =
                nomes(todos.stream().map(ConfiguracaoRepasse::getCriadoPor).collect(Collectors.toSet()));
        return todos.stream()
                .map(r -> {
                    CategoriaProcedimento c = categorias.get(r.getCategoriaId());
                    return new RepasseResponse(
                            r.getId(),
                            r.getCategoriaId(),
                            c.getNome(),
                            c.getAreaAtuacao(),
                            r.getPercentualProfissional(),
                            new BigDecimal("100").subtract(r.getPercentualProfissional()),
                            r.getVigenciaInicio(),
                            situacoes.get(r.getId()),
                            nomes.get(r.getCriadoPor()),
                            r.getCriadoEm());
                })
                .toList();
    }

    @Transactional
    public RepasseResponse criarRepasse(NovoRepasseRequest pedido, UsuarioAutenticado ator) {
        exigirConfiguracao(ator);
        if (!categoriaRepository.existsById(pedido.categoriaId())) {
            throw new RecursoNaoEncontradoException("Categoria não encontrada.");
        }
        exigirVigenciaSemRetroagir(pedido.vigenciaInicio());
        ConfiguracaoRepasse r = repasseRepository.save(new ConfiguracaoRepasse(
                pedido.categoriaId(), pedido.percentualProfissional(), pedido.vigenciaInicio(), ator.id(), agora()));
        auditoriaService.registrar(new RegistroAuditoria(
                ator.id(),
                AcaoAuditoria.CONFIGURACAO_REPASSE_CRIADA,
                ENTIDADE,
                r.getId().toString(),
                "categoria " + r.getCategoriaId() + " a partir de " + r.getVigenciaInicio()));
        return repasses(ator).stream()
                .filter(x -> x.id().equals(r.getId()))
                .findFirst()
                .orElseThrow();
    }

    /** O % que vale numa data para a categoria (vazio = a clínica ainda não configurou — D-126). */
    @Transactional(readOnly = true)
    public Optional<ConfiguracaoRepasse> repasseVigente(UUID categoriaId, LocalDate data) {
        return repasseRepository.findByCategoriaIdOrderByVigenciaInicioDescCriadoEmDesc(categoriaId).stream()
                .filter(r -> !r.getVigenciaInicio().isAfter(data))
                .findFirst();
    }

    // --- configurações gerais ---

    @Transactional(readOnly = true)
    public ConfiguracaoFinanceiraResponse geral(UsuarioAutenticado ator) {
        exigirLeitura(ator);
        return geralVigente();
    }

    /** Para o orçamento e a cobrança (limite de desconto, modo de cálculo, repasse do carnê). */
    @Transactional(readOnly = true)
    public ConfiguracaoFinanceiraResponse geralVigente() {
        boolean adminEstorna = adminPodeEstornar();
        return geralRepository
                .findFirstByOrderByCriadoEmDesc()
                .map(g -> new ConfiguracaoFinanceiraResponse(
                        g.getLimiteDescontoPercentual(),
                        g.getModoCalculo(),
                        g.getMomentoRepasseCarne(),
                        g.getJurosCarneMensal(),
                        true,
                        nomes(Set.of(g.getCriadoPor())).get(g.getCriadoPor()),
                        g.getCriadoEm(),
                        adminEstorna))
                .orElseGet(() -> new ConfiguracaoFinanceiraResponse(
                        LIMITE_DESCONTO_PADRAO,
                        ModoCalculo.GARANTIR_LIQUIDO,
                        MomentoRepasseCarne.CONFORME_PAGAMENTO,
                        JUROS_CARNE_PADRAO,
                        false,
                        null,
                        null,
                        adminEstorna));
    }

    /** A recepção (ADMIN) pode estornar pagamentos já recebidos? Padrão: não — só o MASTER (D-131). */
    @Transactional(readOnly = true)
    public boolean adminPodeEstornar() {
        return permissaoRepository
                .findFirstByOrderByCriadoEmDesc()
                .map(ConfiguracaoPermissaoFinanceira::isAdminPodeEstornar)
                .orElse(false);
    }

    @Transactional
    public ConfiguracaoFinanceiraResponse salvarGeral(ConfiguracaoFinanceiraRequest pedido, UsuarioAutenticado ator) {
        exigirConfiguracao(ator);
        ConfiguracaoFinanceira g = geralRepository.save(new ConfiguracaoFinanceira(
                pedido.limiteDescontoPercentual(),
                pedido.modoCalculo(),
                pedido.momentoRepasseCarne(),
                pedido.jurosCarneMensal(),
                ator.id(),
                agora()));
        auditoriaService.registrar(RegistroAuditoria.sobre(
                ator.id(), AcaoAuditoria.CONFIGURACAO_FINANCEIRA_ALTERADA, ENTIDADE, g.getId()));
        if (pedido.adminPodeEstornar() != null && pedido.adminPodeEstornar() != adminPodeEstornar()) {
            ConfiguracaoPermissaoFinanceira p = permissaoRepository.save(
                    new ConfiguracaoPermissaoFinanceira(pedido.adminPodeEstornar(), ator.id(), agora()));
            auditoriaService.registrar(new RegistroAuditoria(
                    ator.id(),
                    AcaoAuditoria.CONFIGURACAO_PERMISSAO_FINANCEIRA_ALTERADA,
                    ENTIDADE,
                    p.getId().toString(),
                    "recepção pode estornar: " + (p.isAdminPodeEstornar() ? "sim" : "não")));
        }
        return geralVigente();
    }

    // --- exemplo ---

    /**
     * Carrega o exemplo (D-126): taxas de referência (CONTEXTO §8.5) se ainda não houver nenhuma, % de repasse da
     * odontologia (§8.6) para as categorias desse código que ainda não têm, e a configuração geral padrão se ninguém
     * salvou. Vigência: hoje. Nada que já existe é alterado.
     */
    @Transactional
    public ExemplosFinanceiroResponse carregarExemplo(UsuarioAutenticado ator) {
        exigirConfiguracao(ator);
        LocalDate hoje = hoje();
        Instant agora = agora();
        int taxas = 0;
        if (taxaRepository.count() == 0) {
            JsonNode exemplo = jsonMapper.readTree(TermoService.lerExemplo("exemplos/financeiro/taxas.json"));
            String provedor = exemplo.get("provedor").asString();
            for (JsonNode t : exemplo.get("taxas")) {
                taxaRepository.save(new ConfiguracaoTaxa(
                        FormaPagamento.valueOf(t.get("forma").asString()),
                        t.get("parcelas").asInt(),
                        new BigDecimal(t.get("percentual").asString()),
                        new BigDecimal(t.get("valorFixo").asString()),
                        provedor,
                        hoje,
                        ator.id(),
                        agora));
                taxas++;
            }
        }
        int repasses = 0;
        Set<UUID> comRepasse = new HashSet<>();
        repasseRepository.findAll().forEach(r -> comRepasse.add(r.getCategoriaId()));
        Map<String, CategoriaProcedimento> odontologia = new LinkedHashMap<>();
        categoriaRepository
                .findAllByAreaAtuacaoOrderByNomeAsc(AreaAtuacao.ODONTOLOGIA)
                .forEach(c -> odontologia.put(c.getCodigo(), c));
        for (JsonNode r :
                jsonMapper.readTree(TermoService.lerExemplo("exemplos/financeiro/repasses-odontologia.json"))) {
            CategoriaProcedimento c = odontologia.get(r.get("codigo").asString());
            if (c != null && !comRepasse.contains(c.getId())) {
                repasseRepository.save(new ConfiguracaoRepasse(
                        c.getId(),
                        new BigDecimal(r.get("percentualProfissional").asString()),
                        hoje,
                        ator.id(),
                        agora));
                repasses++;
            }
        }
        boolean geral = false;
        if (geralRepository.count() == 0) {
            geralRepository.save(new ConfiguracaoFinanceira(
                    LIMITE_DESCONTO_PADRAO,
                    ModoCalculo.GARANTIR_LIQUIDO,
                    MomentoRepasseCarne.CONFORME_PAGAMENTO,
                    JUROS_CARNE_PADRAO,
                    ator.id(),
                    agora));
            geral = true;
        }
        auditoriaService.registrar(new RegistroAuditoria(
                ator.id(),
                AcaoAuditoria.CONFIGURACAO_FINANCEIRA_EXEMPLOS_CARREGADOS,
                ENTIDADE,
                null,
                taxas + " taxas, " + repasses + " repasses" + (geral ? ", configuração geral" : "")));
        return new ExemplosFinanceiroResponse(taxas, repasses, geral);
    }

    // --- apoio ---

    /**
     * Situação de cada linha (D-126): por chave, da vigência mais recente para a mais antiga (empate: a gravada por
     * último primeiro). Repetir a data = correção (a anterior fica SUBSTITUIDA); datas futuras = AGENDADA; a
     * primeira até hoje = VIGENTE; o resto = ANTERIOR.
     */
    <T> Map<UUID, SituacaoVigencia> situacoes(
            List<T> ordenadas, Function<T, String> chave, Function<T, LocalDate> vigencia, Function<T, UUID> id) {
        LocalDate hoje = hoje();
        Map<String, Set<LocalDate>> datasVistas = new LinkedHashMap<>();
        Set<String> comVigente = new HashSet<>();
        Map<UUID, SituacaoVigencia> resultado = new LinkedHashMap<>();
        for (T linha : ordenadas) {
            String k = chave.apply(linha);
            LocalDate data = vigencia.apply(linha);
            Set<LocalDate> vistas = datasVistas.computeIfAbsent(k, x -> new HashSet<>());
            SituacaoVigencia s;
            if (!vistas.add(data)) {
                s = SituacaoVigencia.SUBSTITUIDA;
            } else if (data.isAfter(hoje)) {
                s = SituacaoVigencia.AGENDADA;
            } else if (comVigente.add(k)) {
                s = SituacaoVigencia.VIGENTE;
            } else {
                s = SituacaoVigencia.ANTERIOR;
            }
            resultado.put(id.apply(linha), s);
        }
        return resultado;
    }

    private void exigirVigenciaSemRetroagir(LocalDate inicio) {
        if (inicio.isBefore(hoje())) {
            throw new RegraNegocioException("A vigência começa hoje ou numa data futura (não altera o passado).");
        }
    }

    private Map<UUID, String> nomes(Set<UUID> ids) {
        List<Usuario> usuarios = new ArrayList<>(usuarioRepository.findAllById(ids));
        return usuarios.stream().collect(Collectors.toMap(Usuario::getId, Usuario::getNomeCompleto, (a, b) -> a));
    }

    /** MASTER e DEV configuram (D-126). */
    private static void exigirConfiguracao(UsuarioAutenticado ator) {
        if (!ator.eh(Perfil.MASTER) && !ator.eh(Perfil.DEV)) {
            throw new AccessDeniedException("Só o MASTER e o DEV configuram o financeiro");
        }
    }

    /** A recepção também lê taxas e configurações gerais (orçar e cobrar). */
    private static void exigirLeitura(UsuarioAutenticado ator) {
        if (!ator.eh(Perfil.MASTER) && !ator.eh(Perfil.DEV) && !ator.eh(Perfil.ADMIN)) {
            throw new AccessDeniedException("Sem acesso às configurações do financeiro");
        }
    }

    private LocalDate hoje() {
        return LocalDate.now(clock.withZone(agenda.fuso()));
    }

    private Instant agora() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }
}
