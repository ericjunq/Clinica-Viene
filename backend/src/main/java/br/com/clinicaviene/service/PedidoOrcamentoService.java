package br.com.clinicaviene.service;

import br.com.clinicaviene.auth.PacientePermissoes;
import br.com.clinicaviene.dto.ConteudoRegistro;
import br.com.clinicaviene.dto.ItemOrcamentoRequest;
import br.com.clinicaviene.dto.OrcamentoResponse;
import br.com.clinicaviene.dto.PedidoOrcamentoResponse;
import br.com.clinicaviene.dto.ProcedimentosDoRegistroDto;
import br.com.clinicaviene.dto.RegistroAuditoria;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.ItemPedidoOrcamento;
import br.com.clinicaviene.entity.PedidoOrcamento;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AcaoAuditoria;
import br.com.clinicaviene.enums.SituacaoPedidoOrcamento;
import br.com.clinicaviene.exceptions.ConflitoException;
import br.com.clinicaviene.exceptions.RecursoNaoEncontradoException;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.ItemPedidoOrcamentoRepository;
import br.com.clinicaviene.repository.PedidoOrcamentoRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pedido de orçamento do profissional à recepção (D-140). Na consulta, o profissional envia os procedimentos do registro
 * de atendimento — categoria e descrição, como estão no prontuário (não editáveis), sem as anotações clínicas — e, se
 * quiser, o valor de cada um. A recepção (ou o MASTER) é avisada na hora, completa os valores e cria o orçamento.
 */
@Service
@RequiredArgsConstructor
public class PedidoOrcamentoService {

    private static final String ENTIDADE = "PedidoOrcamento";
    private static final ZoneId FUSO_CLINICA = ZoneId.of("America/Bahia");
    private static final int MAX_DESCRICAO_ORCAMENTO = 300;

    private final PedidoOrcamentoRepository pedidoRepository;
    private final ItemPedidoOrcamentoRepository itemRepository;
    private final ProntuarioService prontuarioService;
    private final OrcamentoService orcamentoService;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService;
    private final ApplicationEventPublisher eventos;
    private final Clock clock;

    /** Pedido enviado — a recepção e o MASTER são avisados depois do commit. */
    public record PedidoOrcamentoEnviado(UUID pedidoId) {}

    /** O profissional autor do registro envia os procedimentos (um pedido por registro). */
    @Transactional
    public PedidoOrcamentoResponse enviar(UUID registroId, List<BigDecimal> valores, UsuarioAutenticado ator) {
        ProcedimentosDoRegistroDto dados = prontuarioService.procedimentosParaRecepcao(registroId, ator);
        List<ConteudoRegistro.Procedimento> procedimentos = dados.procedimentos();
        List<BigDecimal> sugeridos = valores == null ? List.of() : valores;
        if (sugeridos.size() > procedimentos.size()) {
            throw new RegraNegocioException("Há mais valores do que procedimentos no registro.");
        }
        if (pedidoRepository.existsByRegistroId(registroId)) {
            throw new ConflitoException("Os procedimentos deste atendimento já foram enviados à recepção.");
        }
        Instant agora = agora();
        PedidoOrcamento pedido = new PedidoOrcamento(dados.pacienteId(), ator.id(), registroId, agora);
        try {
            pedidoRepository.saveAndFlush(pedido);
        } catch (DataIntegrityViolationException corrida) {
            throw new ConflitoException("Os procedimentos deste atendimento já foram enviados à recepção.");
        }
        List<ItemPedidoOrcamento> itens = new ArrayList<>();
        for (int i = 0; i < procedimentos.size(); i++) {
            ConteudoRegistro.Procedimento p = procedimentos.get(i);
            BigDecimal valor = i < sugeridos.size() ? sugeridos.get(i) : null;
            itens.add(new ItemPedidoOrcamento(
                    pedido.getId(), (short) (i + 1), p.categoriaId(), p.categoriaNome(), p.descricao(), valor));
        }
        itemRepository.saveAll(itens);
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.PEDIDO_ORCAMENTO_ENVIADO, ENTIDADE, pedido.getId()));
        eventos.publishEvent(new PedidoOrcamentoEnviado(pedido.getId()));
        return resposta(pedido, itens, nome(ator.id()));
    }

    /** Pedidos esperando a recepção, do paciente. Auditado. */
    @Transactional
    public List<PedidoOrcamentoResponse> pendentesDoPaciente(UUID pacienteId, UsuarioAutenticado ator) {
        exigirRecepcao(ator);
        List<PedidoOrcamento> pedidos = pedidoRepository.findByPacienteIdAndSituacaoOrderByEnviadoEmAsc(
                pacienteId, SituacaoPedidoOrcamento.PENDENTE);
        auditoriaService.registrar(RegistroAuditoria.sobre(
                ator.id(), AcaoAuditoria.PEDIDOS_ORCAMENTO_CONSULTADOS, "Paciente", pacienteId));
        Map<UUID, List<ItemPedidoOrcamento>> itens = itemRepository
                .findByPedidoIdInOrderByPedidoIdAscOrdemAsc(
                        pedidos.stream().map(PedidoOrcamento::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(ItemPedidoOrcamento::getPedidoId));
        Map<UUID, String> nomes = usuarioRepository
                .findAllById(
                        pedidos.stream().map(PedidoOrcamento::getProfissionalId).collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(Usuario::getId, Usuario::getNomeCompleto));
        return pedidos.stream()
                .map(p -> resposta(p, itens.getOrDefault(p.getId(), List.of()), nomes.get(p.getProfissionalId())))
                .toList();
    }

    /** A recepção cria o orçamento (aberto) com os itens do pedido e os valores finais. */
    @Transactional
    public OrcamentoResponse atender(UUID pedidoId, List<BigDecimal> valores, UsuarioAutenticado ator) {
        exigirRecepcao(ator);
        PedidoOrcamento pedido = pedidoRepository
                .findById(pedidoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pedido de orçamento não encontrado."));
        if (pedido.getSituacao() != SituacaoPedidoOrcamento.PENDENTE) {
            throw new ConflitoException("Este pedido já virou orçamento.");
        }
        List<ItemPedidoOrcamento> itens = itemRepository.findByPedidoIdInOrderByPedidoIdAscOrdemAsc(List.of(pedidoId));
        if (valores.size() != itens.size()) {
            throw new RegraNegocioException("Informe o valor de cada procedimento do pedido.");
        }
        String observacao = "Pedido de " + nome(pedido.getProfissionalId()) + " em "
                + DateTimeFormatter.ofPattern("dd/MM/yyyy")
                        .format(pedido.getEnviadoEm().atZone(FUSO_CLINICA));
        OrcamentoResponse orcamento = orcamentoService.criar(pedido.getPacienteId(), observacao, ator);
        for (int i = 0; i < itens.size(); i++) {
            ItemPedidoOrcamento item = itens.get(i);
            orcamento = orcamentoService.adicionarItem(
                    orcamento.id(),
                    new ItemOrcamentoRequest(
                            item.getCategoriaId(),
                            descricaoParaOrcamento(item.getDescricao()),
                            pedido.getProfissionalId(),
                            valores.get(i),
                            null,
                            null,
                            null),
                    ator);
        }
        pedido.atender(orcamento.id(), ator.id(), agora());
        auditoriaService.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.PEDIDO_ORCAMENTO_ATENDIDO, ENTIDADE, pedidoId));
        return orcamento;
    }

    private static String descricaoParaOrcamento(String descricao) {
        return descricao.length() <= MAX_DESCRICAO_ORCAMENTO
                ? descricao
                : descricao.substring(0, MAX_DESCRICAO_ORCAMENTO - 1) + "…";
    }

    private PedidoOrcamentoResponse resposta(
            PedidoOrcamento p, List<ItemPedidoOrcamento> itens, String profissionalNome) {
        return new PedidoOrcamentoResponse(
                p.getId(),
                p.getPacienteId(),
                p.getProfissionalId(),
                profissionalNome,
                p.getEnviadoEm(),
                p.getSituacao(),
                p.getOrcamentoId(),
                itens.stream()
                        .map(i -> new PedidoOrcamentoResponse.Item(
                                i.getId(),
                                i.getOrdem(),
                                i.getCategoriaId(),
                                i.getCategoriaNome(),
                                i.getDescricao(),
                                i.getValorSugerido()))
                        .toList());
    }

    private String nome(UUID usuarioId) {
        return usuarioRepository
                .findById(usuarioId)
                .map(Usuario::getNomeCompleto)
                .orElse("Profissional");
    }

    private static void exigirRecepcao(UsuarioAutenticado ator) {
        if (!PacientePermissoes.gerenciaCadastro(ator.perfil())) {
            throw new AccessDeniedException("Só a recepção e o MASTER cuidam dos pedidos de orçamento");
        }
    }

    private Instant agora() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }
}
