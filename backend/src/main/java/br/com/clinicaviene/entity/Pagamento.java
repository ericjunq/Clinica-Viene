package br.com.clinicaviene.entity;

import br.com.clinicaviene.enums.FormaPagamento;
import br.com.clinicaviene.enums.ModoCalculo;
import br.com.clinicaviene.enums.SituacaoPagamento;
import br.com.clinicaviene.enums.SituacaoParcela;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.util.CalculadoraPagamento;
import br.com.clinicaviene.util.IdUtils;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Pagamento de (parte de) um orçamento fechado (CONTEXTO §8.1–8.4, D-130). Guarda o snapshot da taxa, do modo de
 * cálculo e dos juros usados — nunca é recalculado. PIX, dinheiro, débito e crédito nascem quitados (no crédito a
 * operadora assume o parcelamento); boleto à vista e carnê têm parcelas com vencimento mensal.
 */
@Entity
@Table(name = "pagamento")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Pagamento {

    /** Valores e taxa usados no registro (o snapshot). */
    public record Snapshot(
            FormaPagamento forma,
            int numeroParcelas,
            CalculadoraPagamento.Resultado calculo,
            ConfiguracaoTaxa taxa,
            ModoCalculo modoCalculo,
            BigDecimal jurosCarneMensal) {}

    /** Quanto de um recebimento foi para cada parcela. */
    public record Aplicacao(Parcela parcela, BigDecimal valor) {}

    @Id
    private UUID id;

    @Column(name = "orcamento_id", nullable = false, updatable = false)
    private UUID orcamentoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 15)
    private FormaPagamento forma;

    @Column(name = "numero_parcelas", nullable = false, updatable = false)
    private short numeroParcelas;

    @Column(nullable = false, updatable = false)
    private boolean carne;

    @Column(nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal base;

    @Column(name = "valor_cobrado", nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal valorCobrado;

    @Column(name = "valor_taxa", nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal valorTaxa;

    @Column(name = "valor_juros", nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal valorJuros;

    @Column(name = "valor_recebido", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorRecebido;

    @Column(name = "taxa_id", nullable = false, updatable = false)
    private UUID taxaId;

    @Column(name = "taxa_percentual", nullable = false, updatable = false, precision = 7, scale = 4)
    private BigDecimal taxaPercentual;

    @Column(name = "taxa_valor_fixo", nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal taxaValorFixo;

    @Column(name = "taxa_provedor", updatable = false, length = 100)
    private String taxaProvedor;

    @Enumerated(EnumType.STRING)
    @Column(name = "modo_calculo", nullable = false, updatable = false, length = 20)
    private ModoCalculo modoCalculo;

    @Column(name = "juros_carne_mensal", nullable = false, updatable = false, precision = 7, scale = 4)
    private BigDecimal jurosCarneMensal;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private SituacaoPagamento situacao;

    @Column(name = "registrado_por", nullable = false, updatable = false)
    private UUID registradoPor;

    @Column(name = "registrado_em", nullable = false, updatable = false)
    private Instant registradoEm;

    @Column(name = "cancelado_por")
    private UUID canceladoPor;

    @Column(name = "cancelado_em")
    private Instant canceladoEm;

    @Column(name = "motivo_cancelamento", length = 300)
    private String motivoCancelamento;

    @Version
    @Column(nullable = false)
    private long versao;

    @OneToMany(mappedBy = "pagamento", cascade = CascadeType.ALL)
    @OrderBy("numero")
    private List<Parcela> parcelas = new ArrayList<>();

    /**
     * @param primeiroVencimento obrigatório no boleto (à vista ou carnê); as outras parcelas vencem nos meses seguintes
     *     (mesmo dia ou o último do mês)
     */
    public Pagamento(UUID orcamentoId, Snapshot s, LocalDate primeiroVencimento, UUID por, Instant agora) {
        this.id = IdUtils.novoId();
        this.orcamentoId = orcamentoId;
        this.forma = s.forma();
        this.numeroParcelas = (short) s.numeroParcelas();
        this.carne = s.forma() == FormaPagamento.BOLETO && s.numeroParcelas() > 1;
        this.base = s.calculo().base();
        this.valorCobrado = s.calculo().valorCobrado();
        this.valorTaxa = s.calculo().valorTaxa();
        this.valorJuros = s.calculo().valorJuros();
        this.taxaId = s.taxa().getId();
        this.taxaPercentual = s.taxa().getPercentual();
        this.taxaValorFixo = s.taxa().getValorFixo();
        this.taxaProvedor = s.taxa().getProvedor();
        this.modoCalculo = s.modoCalculo();
        this.jurosCarneMensal = s.jurosCarneMensal().setScale(4, java.math.RoundingMode.HALF_EVEN);
        this.registradoPor = por;
        this.registradoEm = agora;
        if (temParcelas()) {
            List<BigDecimal> valores = s.calculo().parcelas();
            for (int i = 0; i < valores.size(); i++) {
                parcelas.add(new Parcela(this, i + 1, valores.get(i), primeiroVencimento.plusMonths(i)));
            }
            this.valorRecebido = BigDecimal.ZERO.setScale(2);
            this.situacao = SituacaoPagamento.PENDENTE;
        } else {
            this.valorRecebido = valorCobrado;
            this.situacao = SituacaoPagamento.QUITADO;
        }
    }

    /** Boleto (à vista ou carnê) é acompanhado parcela a parcela; as outras formas são recebidas no registro. */
    public boolean temParcelas() {
        return forma == FormaPagamento.BOLETO;
    }

    public List<Parcela> getParcelas() {
        return Collections.unmodifiableList(parcelas);
    }

    public BigDecimal emAberto() {
        return situacao.ativo() ? valorCobrado.subtract(valorRecebido) : BigDecimal.ZERO.setScale(2);
    }

    /**
     * Recebe um valor do boleto/carnê (D-035): primeiro quita a parcela em aberto mais antiga; o que sobrar abate as
     * últimas parcelas (o carnê termina antes). Sem desconto por adiantar.
     */
    public List<Aplicacao> receber(BigDecimal valor, Instant agora) {
        if (!temParcelas()) {
            throw new RegraNegocioException("Este pagamento já foi recebido no registro.");
        }
        if (situacao != SituacaoPagamento.PENDENTE && situacao != SituacaoPagamento.PARCIAL) {
            throw new RegraNegocioException("Este pagamento não tem valor em aberto.");
        }
        if (valor.signum() <= 0 || valor.compareTo(emAberto()) > 0) {
            throw new RegraNegocioException("O valor recebido deve ser maior que zero e no máximo o valor em aberto.");
        }
        List<Parcela> abertas =
                parcelas.stream().filter(p -> p.saldo().signum() > 0).toList();
        List<Parcela> ordem = new ArrayList<>();
        ordem.add(abertas.getFirst());
        ordem.addAll(abertas.subList(1, abertas.size()).reversed());
        List<Aplicacao> aplicacoes = new ArrayList<>();
        BigDecimal resta = valor;
        for (Parcela p : ordem) {
            if (resta.signum() == 0) {
                break;
            }
            BigDecimal aqui = resta.min(p.saldo());
            p.pagar(aqui, agora);
            aplicacoes.add(new Aplicacao(p, aqui));
            resta = resta.subtract(aqui);
        }
        this.valorRecebido = valorRecebido.add(valor);
        this.situacao =
                valorRecebido.compareTo(valorCobrado) == 0 ? SituacaoPagamento.QUITADO : SituacaoPagamento.PARCIAL;
        return aplicacoes.stream()
                .sorted((a, b) ->
                        Integer.compare(a.parcela().getNumero(), b.parcela().getNumero()))
                .toList();
    }

    /**
     * Cancela com motivo: sem nada recebido → CANCELADO; com valor recebido → ESTORNADO (o valor é devolvido — o
     * lançamento de estorno é gravado pelo serviço). Parcelas em aberto são canceladas. Devolve o valor estornado.
     */
    public BigDecimal cancelar(String motivo, UUID por, Instant agora) {
        if (!situacao.ativo()) {
            throw new RegraNegocioException("Este pagamento já foi cancelado.");
        }
        BigDecimal estornado = valorRecebido;
        this.situacao = estornado.signum() > 0 ? SituacaoPagamento.ESTORNADO : SituacaoPagamento.CANCELADO;
        this.motivoCancelamento = motivo;
        this.canceladoPor = por;
        this.canceladoEm = agora;
        parcelas.forEach(Parcela::cancelar);
        return estornado;
    }

    public long parcelasPagas() {
        return parcelas.stream()
                .filter(p -> p.getSituacao() == SituacaoParcela.PAGA)
                .count();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Pagamento outro && id != null && Objects.equals(id, outro.id);
    }

    @Override
    public int hashCode() {
        return Pagamento.class.hashCode();
    }
}
