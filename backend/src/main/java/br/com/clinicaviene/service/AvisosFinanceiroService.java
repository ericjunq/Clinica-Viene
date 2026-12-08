package br.com.clinicaviene.service;

import br.com.clinicaviene.dto.AvisoAgendaDto;
import br.com.clinicaviene.entity.ItemOrcamento;
import br.com.clinicaviene.entity.Orcamento;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.enums.SituacaoDesconto;
import br.com.clinicaviene.enums.StatusUsuario;
import br.com.clinicaviene.repository.CategoriaProcedimentoRepository;
import br.com.clinicaviene.repository.OrcamentoRepository;
import br.com.clinicaviene.repository.PacienteRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Avisos em tempo real dos descontos (D-128), depois do commit: desconto acima do limite → todos os MASTER ativos;
 * decisão do MASTER → quem pediu. Textos montados aqui (os eventos levam só ids — D-108). Sem dado clínico.
 */
@Service
@RequiredArgsConstructor
public class AvisosFinanceiroService {

    private final SimpMessagingTemplate mensagens;
    private final OrcamentoRepository orcamentoRepository;
    private final PacienteRepository pacienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final CategoriaProcedimentoRepository categoriaRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void descontoAguardando(OrcamentoService.DescontoAguardando evento) {
        orcamentoRepository.comItens(evento.orcamentoId()).ifPresent(o -> {
            ItemOrcamento i = o.item(evento.itemId());
            String texto = nome(i.getDescontoPedidoPor()) + " pediu desconto de " + reais(i.getValorDesconto()) + " ("
                    + percentual(i) + ") em " + categoria(i) + " para " + paciente(o)
                    + ". Aprove ou recuse em Financeiro.";
            usuarioRepository
                    .findAllByPerfilAndStatusOrderByNomeCompletoAsc(Perfil.MASTER, StatusUsuario.ATIVO)
                    .forEach(m -> avisar(m.getId(), AvisoAgendaDto.DESCONTO_AGUARDANDO, o.getId(), texto));
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void descontoDecidido(OrcamentoService.DescontoDecidido evento) {
        orcamentoRepository.comItens(evento.orcamentoId()).ifPresent(o -> {
            ItemOrcamento i = o.item(evento.itemId());
            if (i.getDescontoPedidoPor() == null) {
                return;
            }
            boolean aprovado = i.getDescontoSituacao() == SituacaoDesconto.APROVADO;
            String texto = nome(i.getDescontoDecididoPor()) + (aprovado ? " aprovou" : " recusou") + " o desconto de "
                    + reais(i.getValorDesconto()) + " em " + categoria(i) + " para " + paciente(o)
                    + (i.getDescontoResposta() == null ? "." : ". " + i.getDescontoResposta());
            avisar(i.getDescontoPedidoPor(), AvisoAgendaDto.DESCONTO_DECIDIDO, o.getId(), texto);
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

    private String paciente(Orcamento o) {
        return pacienteRepository
                .findById(o.getPacienteId())
                .map(p -> p.getNomeCompleto())
                .orElse("o paciente");
    }

    private String categoria(ItemOrcamento i) {
        return categoriaRepository
                .findById(i.getCategoriaId())
                .map(c -> c.getNome())
                .orElse("procedimento");
    }

    private static String reais(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(Locale.of("pt", "BR")).format(valor);
    }

    private static String percentual(ItemOrcamento i) {
        BigDecimal pct = i.getValorDesconto()
                .multiply(new BigDecimal("100"))
                .divide(i.getValorProcedimento(), 2, RoundingMode.HALF_EVEN)
                .stripTrailingZeros();
        return pct.toPlainString().replace('.', ',') + "%";
    }
}
