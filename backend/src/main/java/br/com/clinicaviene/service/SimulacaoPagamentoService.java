package br.com.clinicaviene.service;

import br.com.clinicaviene.auth.PacientePermissoes;
import br.com.clinicaviene.dto.ConfiguracaoFinanceiraResponse;
import br.com.clinicaviene.dto.OrcamentoResponse;
import br.com.clinicaviene.dto.SimulacaoPagamentoResponse;
import br.com.clinicaviene.dto.SimulacaoPagamentoResponse.Opcao;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.ConfiguracaoTaxa;
import br.com.clinicaviene.enums.FormaPagamento;
import br.com.clinicaviene.enums.SituacaoOrcamento;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.util.CalculadoraPagamento;
import br.com.clinicaviene.util.CalculadoraPagamento.Resultado;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Simulação do pagamento (CONTEXTO §8.3, D-129): mostra ao paciente, antes de cobrar, o total, a taxa e as parcelas
 * de cada forma com taxa vigente hoje, no modo de cálculo configurado. Nada é gravado: o pagamento (etapa 4) guarda o
 * snapshot do que usou.
 */
@Service
@RequiredArgsConstructor
public class SimulacaoPagamentoService {

    /** Carnê próprio: até 12 boletos mensais (D-035/D-126). */
    static final int MAXIMO_PARCELAS_CARNE = 12;

    private static final BigDecimal LIMITE_VALOR = new BigDecimal("9999999999.99");
    private static final List<FormaPagamento> ORDEM = List.of(
            FormaPagamento.PIX,
            FormaPagamento.DINHEIRO,
            FormaPagamento.DEBITO,
            FormaPagamento.CREDITO,
            FormaPagamento.BOLETO);

    private final ConfiguracaoFinanceiraService configuracaoFinanceira;
    private final OrcamentoService orcamentoService;

    /** Calculadora avulsa: simula um valor qualquer (recepção e MASTER). */
    @Transactional(readOnly = true)
    public SimulacaoPagamentoResponse simular(BigDecimal valor, UsuarioAutenticado ator) {
        exigirRecepcao(ator);
        if (valor == null
                || valor.signum() <= 0
                || valor.stripTrailingZeros().scale() > 2
                || valor.compareTo(LIMITE_VALOR) > 0) {
            throw new RegraNegocioException("Informe um valor maior que zero, com até 2 casas decimais.");
        }
        return montar(null, valor.setScale(2, RoundingMode.UNNECESSARY), false);
    }

    /** Simulação do total de um orçamento (a consulta do orçamento fica na auditoria). */
    @Transactional
    public SimulacaoPagamentoResponse simularOrcamento(UUID orcamentoId, UsuarioAutenticado ator) {
        exigirRecepcao(ator);
        OrcamentoResponse o = orcamentoService.buscar(orcamentoId, ator);
        if (o.situacao() == SituacaoOrcamento.CANCELADO) {
            throw new RegraNegocioException("Orçamento cancelado não tem simulação de pagamento.");
        }
        if (o.itens().isEmpty()) {
            throw new RegraNegocioException("Inclua ao menos um procedimento para simular o pagamento.");
        }
        return montar(o.id(), o.totalFinal(), o.aguardandoAprovacao());
    }

    private SimulacaoPagamentoResponse montar(UUID orcamentoId, BigDecimal base, boolean aguardando) {
        ConfiguracaoFinanceiraResponse geral = configuracaoFinanceira.geralVigente();
        List<ConfiguracaoTaxa> taxas = configuracaoFinanceira.taxasVigentesHoje();
        List<Opcao> opcoes = new ArrayList<>();
        for (FormaPagamento forma : ORDEM) {
            taxas.stream()
                    .filter(t -> t.getForma() == forma)
                    .sorted((a, b) -> Integer.compare(a.getParcelas(), b.getParcelas()))
                    .forEach(t -> opcoes.add(opcao(
                            t,
                            false,
                            t.getParcelas(),
                            CalculadoraPagamento.calcular(
                                    base, t.getPercentual(), t.getValorFixo(), t.getParcelas(), geral.modoCalculo()))));
        }
        // carnê: a taxa do boleto à vista vale para cada boleto
        taxas.stream()
                .filter(t -> t.getForma() == FormaPagamento.BOLETO && t.getParcelas() == 1)
                .findFirst()
                .ifPresent(boleto -> {
                    for (int n = 2; n <= MAXIMO_PARCELAS_CARNE; n++) {
                        opcoes.add(opcao(
                                boleto,
                                true,
                                n,
                                CalculadoraPagamento.carne(
                                        base,
                                        boleto.getPercentual(),
                                        boleto.getValorFixo(),
                                        n,
                                        geral.modoCalculo(),
                                        geral.jurosCarneMensal())));
                    }
                });
        return new SimulacaoPagamentoResponse(
                orcamentoId,
                base.setScale(2, RoundingMode.HALF_EVEN),
                geral.modoCalculo(),
                geral.jurosCarneMensal(),
                aguardando,
                List.copyOf(opcoes));
    }

    private static Opcao opcao(ConfiguracaoTaxa t, boolean carne, int n, Resultado r) {
        return new Opcao(
                t.getForma(),
                n,
                carne,
                t.getPercentual(),
                t.getValorFixo(),
                r.valorCobrado(),
                r.valorTaxa(),
                r.valorJuros(),
                r.parcelas());
    }

    private static void exigirRecepcao(UsuarioAutenticado ator) {
        if (!PacientePermissoes.gerenciaCadastro(ator.perfil())) {
            throw new AccessDeniedException("Só a recepção e o MASTER simulam pagamentos");
        }
    }
}
