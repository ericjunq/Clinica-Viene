package br.com.clinicaviene.service;

import br.com.clinicaviene.auth.PacientePermissoes;
import br.com.clinicaviene.config.AgendaProperties;
import br.com.clinicaviene.dto.ItemOrcamentoRequest;
import br.com.clinicaviene.dto.OrcamentoResponse;
import br.com.clinicaviene.dto.RegistroAuditoria;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.CategoriaProcedimento;
import br.com.clinicaviene.entity.ConfiguracaoRepasse;
import br.com.clinicaviene.entity.ItemOrcamento;
import br.com.clinicaviene.entity.Orcamento;
import br.com.clinicaviene.entity.Paciente;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AcaoAuditoria;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.enums.SituacaoDesconto;
import br.com.clinicaviene.enums.TipoDesconto;
import br.com.clinicaviene.exceptions.PacienteNaoEncontradoException;
import br.com.clinicaviene.exceptions.RecursoNaoEncontradoException;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.CategoriaProcedimentoRepository;
import br.com.clinicaviene.repository.OrcamentoRepository;
import br.com.clinicaviene.repository.PacienteRepository;
import br.com.clinicaviene.repository.PagamentoRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import br.com.clinicaviene.util.CalculoDesconto;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orçamentos (CONTEXTO §8.1, D-128): a recepção (ADMIN) e o MASTER montam o orçamento do paciente com itens
 * (categoria da área do profissional, profissional, valor) e desconto com motivo. Desconto acima do limite (D-126) —
 * ou que deixaria a parte da clínica negativa — espera a aprovação do MASTER (o desconto dado pelo próprio MASTER já
 * nasce aprovado). Fechar exige tudo liberado; fechado não muda mais. Tudo auditado.
 */
@Service
@RequiredArgsConstructor
public class OrcamentoService {

    private static final String ENTIDADE = "Orcamento";

    /** Eventos para os avisos em tempo real (só ids — os eventos ficam guardados, D-108). */
    public record DescontoAguardando(UUID orcamentoId, UUID itemId) {}

    public record DescontoDecidido(UUID orcamentoId, UUID itemId) {}

    private final OrcamentoRepository orcamentoRepository;
    private final PagamentoRepository pagamentoRepository;
    private final PacienteRepository pacienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final CategoriaProcedimentoRepository categoriaRepository;
    private final CategoriaProcedimentoService categoriaService;
    private final DisponibilidadeService disponibilidadeService;
    private final ConfiguracaoFinanceiraService configuracaoFinanceira;
    private final AuditoriaService auditoriaService;
    private final AgendaProperties agenda;
    private final ApplicationEventPublisher eventos;
    private final Clock clock;

    @Transactional
    public OrcamentoResponse criar(UUID pacienteId, String observacao, UsuarioAutenticado ator) {
        exigirRecepcao(ator);
        if (!pacienteRepository.existsById(pacienteId)) {
            throw new PacienteNaoEncontradoException();
        }
        Orcamento o = orcamentoRepository.save(new Orcamento(pacienteId, texto(observacao), ator.id(), agora()));
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.ORCAMENTO_CRIADO, ENTIDADE, o.getId()));
        return resposta(o, ator);
    }

    /** Orçamentos do paciente (consulta registrada na auditoria: dado pessoal/financeiro). */
    @Transactional
    public List<OrcamentoResponse> doPaciente(UUID pacienteId, UsuarioAutenticado ator) {
        exigirRecepcao(ator);
        if (!pacienteRepository.existsById(pacienteId)) {
            throw new PacienteNaoEncontradoException();
        }
        List<Orcamento> lista = orcamentoRepository.findByPacienteIdOrderByCriadoEmDesc(pacienteId);
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.ORCAMENTOS_CONSULTADOS, "Paciente", pacienteId));
        return respostas(lista, ator);
    }

    @Transactional
    public OrcamentoResponse buscar(UUID id, UsuarioAutenticado ator) {
        exigirRecepcao(ator);
        Orcamento o = orcamento(id);
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.ORCAMENTOS_CONSULTADOS, ENTIDADE, id));
        return resposta(o, ator);
    }

    @Transactional
    public OrcamentoResponse alterarObservacao(UUID id, String observacao, UsuarioAutenticado ator) {
        exigirRecepcao(ator);
        Orcamento o = orcamento(id);
        o.alterarObservacao(texto(observacao), agora());
        auditar(ator, AcaoAuditoria.ORCAMENTO_ALTERADO, o, "observação");
        return resposta(o, ator);
    }

    @Transactional
    public OrcamentoResponse adicionarItem(UUID id, ItemOrcamentoRequest pedido, UsuarioAutenticado ator) {
        exigirRecepcao(ator);
        Orcamento o = orcamento(id);
        o.exigirAberto();
        ItemOrcamento item = o.adicionarItem(dados(pedido, ator), agora());
        orcamentoRepository.flush();
        auditar(ator, AcaoAuditoria.ORCAMENTO_ALTERADO, o, "item incluído " + item.getId());
        avisarSeAguarda(o, item);
        return resposta(o, ator);
    }

    @Transactional
    public OrcamentoResponse alterarItem(UUID id, UUID itemId, ItemOrcamentoRequest pedido, UsuarioAutenticado ator) {
        exigirRecepcao(ator);
        Orcamento o = orcamento(id);
        o.exigirAberto();
        ItemOrcamento item = o.item(itemId);
        item.alterar(dados(pedido, ator), agora());
        orcamentoRepository.flush();
        auditar(ator, AcaoAuditoria.ORCAMENTO_ALTERADO, o, "item alterado " + itemId);
        avisarSeAguarda(o, item);
        return resposta(o, ator);
    }

    @Transactional
    public OrcamentoResponse removerItem(UUID id, UUID itemId, UsuarioAutenticado ator) {
        exigirRecepcao(ator);
        Orcamento o = orcamento(id);
        o.removerItem(itemId, agora());
        orcamentoRepository.flush();
        auditar(ator, AcaoAuditoria.ORCAMENTO_ALTERADO, o, "item removido " + itemId);
        return resposta(o, ator);
    }

    /** Só o MASTER decide um desconto que aguarda (D-126, D-128). */
    @Transactional
    public OrcamentoResponse decidirDesconto(
            UUID id, UUID itemId, boolean aprovado, String resposta, UsuarioAutenticado ator) {
        if (!ator.eh(Perfil.MASTER)) {
            throw new AccessDeniedException("Só o MASTER aprova ou recusa descontos acima do limite");
        }
        Orcamento o = orcamento(id);
        o.item(itemId).decidirDesconto(aprovado, texto(resposta), ator.id(), agora());
        orcamentoRepository.flush();
        auditoriaService.registrar(new RegistroAuditoria(
                ator.id(),
                aprovado ? AcaoAuditoria.DESCONTO_APROVADO : AcaoAuditoria.DESCONTO_RECUSADO,
                ENTIDADE,
                id.toString(),
                "item " + itemId));
        eventos.publishEvent(new DescontoDecidido(id, itemId));
        return resposta(o, ator);
    }

    /** O paciente aceitou: o orçamento não muda mais (segue para os pagamentos). */
    @Transactional
    public OrcamentoResponse fechar(UUID id, UsuarioAutenticado ator) {
        exigirRecepcao(ator);
        Orcamento o = orcamento(id);
        o.fechar(ator.id(), agora());
        auditar(ator, AcaoAuditoria.ORCAMENTO_FECHADO, o, null);
        return resposta(o, ator);
    }

    @Transactional
    public OrcamentoResponse cancelar(UUID id, String motivo, UsuarioAutenticado ator) {
        exigirRecepcao(ator);
        Orcamento o = orcamento(id);
        if (pagamentoRepository.existsByOrcamentoIdAndSituacaoIn(id, PagamentoService.ATIVOS)) {
            throw new RegraNegocioException(
                    "O orçamento tem pagamento registrado: cancele ou estorne o pagamento antes.");
        }
        o.cancelar(motivo.trim(), ator.id(), agora());
        auditar(ator, AcaoAuditoria.ORCAMENTO_CANCELADO, o, motivo.trim());
        return resposta(o, ator);
    }

    /** Para o MASTER: orçamentos abertos com desconto esperando a decisão dele. */
    @Transactional
    public List<OrcamentoResponse> descontosAguardando(UsuarioAutenticado ator) {
        if (!ator.eh(Perfil.MASTER)) {
            throw new AccessDeniedException("Só o MASTER aprova descontos");
        }
        List<Orcamento> lista = orcamentoRepository.comDescontoAguardando();
        auditoriaService.registrar(RegistroAuditoria.de(ator.id(), AcaoAuditoria.ORCAMENTOS_CONSULTADOS));
        return respostas(lista, ator);
    }

    // --- regras do item ---

    /** Confere e calcula o item: categoria ativa da área do profissional, desconto com motivo, aprovação se precisar. */
    private ItemOrcamento.Dados dados(ItemOrcamentoRequest p, UsuarioAutenticado ator) {
        CategoriaProcedimento categoria = categoriaService.ativa(p.categoriaId());
        Usuario profissional = disponibilidadeService.profissional(p.profissionalId());
        if (categoria.getAreaAtuacao() != profissional.getAreaAtuacao()) {
            throw new RegraNegocioException(
                    "A categoria \"" + categoria.getNome() + "\" não é da área do profissional.");
        }
        TipoDesconto tipo = p.descontoTipo();
        if (tipo != null && (p.desconto() == null || p.desconto().signum() == 0)) {
            tipo = null; // desconto zerado = sem desconto
        }
        String motivo = texto(p.descontoMotivo());
        if (tipo != null && motivo == null) {
            throw new RegraNegocioException("Informe o motivo do desconto.");
        }
        var geral = configuracaoFinanceira.geralVigente();
        BigDecimal percentualProfissional = configuracaoFinanceira
                .repasseVigente(categoria.getId(), hoje())
                .map(ConfiguracaoRepasse::getPercentualProfissional)
                .orElse(null);
        CalculoDesconto.Resultado r = CalculoDesconto.calcular(
                p.valorProcedimento(), tipo, p.desconto(), geral.limiteDescontoPercentual(), percentualProfissional);
        SituacaoDesconto situacao;
        if (tipo == null) {
            situacao = SituacaoDesconto.SEM_DESCONTO;
        } else if (!r.exigeAprovacao()) {
            situacao = SituacaoDesconto.DENTRO_DO_LIMITE;
        } else {
            // o MASTER é quem aprova: o desconto dado por ele já vale (fica registrado quem deu)
            situacao = ator.eh(Perfil.MASTER) ? SituacaoDesconto.APROVADO : SituacaoDesconto.AGUARDANDO_APROVACAO;
        }
        return new ItemOrcamento.Dados(
                categoria.getId(),
                texto(p.descricao()),
                profissional.getId(),
                p.valorProcedimento().setScale(2, java.math.RoundingMode.HALF_EVEN),
                tipo,
                tipo == TipoDesconto.PERCENTUAL ? p.desconto().setScale(4, java.math.RoundingMode.HALF_EVEN) : null,
                tipo == TipoDesconto.VALOR ? p.desconto().setScale(2, java.math.RoundingMode.HALF_EVEN) : null,
                r.valorDesconto(),
                r.valorFinal(),
                tipo == null ? null : motivo,
                situacao,
                tipo == null ? null : ator.id());
    }

    private void avisarSeAguarda(Orcamento o, ItemOrcamento item) {
        if (item.getDescontoSituacao() == SituacaoDesconto.AGUARDANDO_APROVACAO) {
            eventos.publishEvent(new DescontoAguardando(o.getId(), item.getId()));
        }
    }

    // --- respostas ---

    private OrcamentoResponse resposta(Orcamento o, UsuarioAutenticado ator) {
        return respostas(List.of(o), ator).getFirst();
    }

    private List<OrcamentoResponse> respostas(List<Orcamento> lista, UsuarioAutenticado ator) {
        boolean master = ator.eh(Perfil.MASTER);
        Set<UUID> usuarios = new HashSet<>();
        Set<UUID> categorias = new HashSet<>();
        lista.forEach(o -> {
            usuarios.add(o.getCriadoPor());
            o.getItens().forEach(i -> {
                usuarios.add(i.getProfissionalId());
                usuarios.add(i.getDescontoPedidoPor());
                usuarios.add(i.getDescontoDecididoPor());
                categorias.add(i.getCategoriaId());
            });
        });
        usuarios.remove(null);
        Map<UUID, String> nomes =
                porId(usuarioRepository.findAllById(usuarios), Usuario::getId, Usuario::getNomeCompleto);
        Map<UUID, String> nomesCategoria = porId(
                categoriaRepository.findAllById(categorias),
                CategoriaProcedimento::getId,
                CategoriaProcedimento::getNome);
        Map<UUID, String> pacientes = porId(
                pacienteRepository.findAllById(
                        lista.stream().map(Orcamento::getPacienteId).collect(Collectors.toSet())),
                Paciente::getId,
                Paciente::getNomeCompleto);
        LocalDate hoje = hoje();
        BigDecimal limite = configuracaoFinanceira.geralVigente().limiteDescontoPercentual();
        return lista.stream()
                .map(o -> new OrcamentoResponse(
                        o.getId(),
                        o.getPacienteId(),
                        pacientes.get(o.getPacienteId()),
                        o.getSituacao(),
                        o.getObservacao(),
                        o.getItens().stream()
                                .map(i -> item(i, nomes, nomesCategoria, master, hoje, limite))
                                .toList(),
                        o.totalProcedimentos(),
                        o.totalDescontos(),
                        o.totalFinal(),
                        o.getItens().stream()
                                .anyMatch(i -> i.getDescontoSituacao() == SituacaoDesconto.AGUARDANDO_APROVACAO),
                        nomes.get(o.getCriadoPor()),
                        o.getCriadoEm(),
                        o.getFechadoEm(),
                        o.getCanceladoEm(),
                        o.getMotivoCancelamento()))
                .toList();
    }

    private OrcamentoResponse.Item item(
            ItemOrcamento i,
            Map<UUID, String> nomes,
            Map<UUID, String> categorias,
            boolean master,
            LocalDate hoje,
            BigDecimal limite) {
        BigDecimal parteProfissional = null;
        BigDecimal parteClinica = null;
        BigDecimal efetivo = i.getValorDesconto()
                .multiply(new BigDecimal("100"))
                .divide(i.getValorProcedimento(), 4, java.math.RoundingMode.HALF_EVEN);
        if (master) {
            var repasse = configuracaoFinanceira.repasseVigente(i.getCategoriaId(), hoje);
            if (repasse.isPresent()) {
                var r = CalculoDesconto.calcular(
                        i.getValorProcedimento(),
                        i.getValorDesconto().signum() > 0 ? TipoDesconto.VALOR : null,
                        i.getValorDesconto(),
                        limite,
                        repasse.get().getPercentualProfissional());
                parteProfissional = r.parteProfissional();
                parteClinica = r.parteClinica();
            }
        }
        return new OrcamentoResponse.Item(
                i.getId(),
                i.getOrdem(),
                i.getCategoriaId(),
                categorias.get(i.getCategoriaId()),
                i.getDescricao(),
                i.getProfissionalId(),
                nomes.get(i.getProfissionalId()),
                i.getValorProcedimento(),
                i.getDescontoTipo(),
                i.getDescontoPercentual(),
                i.getDescontoInformado(),
                i.getValorDesconto(),
                i.getValorFinal(),
                efetivo,
                i.getDescontoMotivo(),
                i.getDescontoSituacao(),
                nomes.get(i.getDescontoPedidoPor()),
                nomes.get(i.getDescontoDecididoPor()),
                i.getDescontoResposta(),
                parteProfissional,
                parteClinica);
    }

    private static <T> Map<UUID, String> porId(Collection<T> itens, Function<T, UUID> id, Function<T, String> nome) {
        return itens.stream().collect(Collectors.toMap(id, nome, (a, b) -> a));
    }

    // --- apoio ---

    private Orcamento orcamento(UUID id) {
        return orcamentoRepository
                .findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Orçamento não encontrado."));
    }

    private void auditar(UsuarioAutenticado ator, AcaoAuditoria acao, Orcamento o, String detalhe) {
        auditoriaService.registrar(
                new RegistroAuditoria(ator.id(), acao, ENTIDADE, o.getId().toString(), detalhe));
    }

    /** Recepção (ADMIN) e MASTER: quem cuida do cadastro do paciente cuida do orçamento. */
    private static void exigirRecepcao(UsuarioAutenticado ator) {
        if (!PacientePermissoes.gerenciaCadastro(ator.perfil())) {
            throw new AccessDeniedException("Só a recepção e o MASTER cuidam de orçamentos");
        }
    }

    private static String texto(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private LocalDate hoje() {
        return LocalDate.now(clock.withZone(agenda.fuso()));
    }

    private Instant agora() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }
}
