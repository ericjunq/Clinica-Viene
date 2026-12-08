package br.com.clinicaviene.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.clinicaviene.enums.ModoCalculo;
import br.com.clinicaviene.util.CalculadoraPagamento.Resultado;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Calculadora (CONTEXTO §8.3, D-129): exemplos do CONTEXTO, modos, valor fixo, carnê e distribuição de centavos. */
class CalculadoraPagamentoTest {

    private static final BigDecimal ZERO = new BigDecimal("0");

    @Test
    void exemploImplanteCredito3x() {
        Resultado r = CalculadoraPagamento.calcular(d("1000"), d("6.12"), ZERO, 3, ModoCalculo.GARANTIR_LIQUIDO);
        assertThat(r.valorCobrado()).isEqualTo(d("1065.19"));
        assertThat(r.valorTaxa()).isEqualTo(d("65.19"));
        assertThat(r.parcelas()).containsExactly(d("355.07"), d("355.06"), d("355.06"));
    }

    @Test
    void exemploComDescontoDe10PorCento() {
        Resultado r = CalculadoraPagamento.calcular(d("900"), d("6.12"), ZERO, 3, ModoCalculo.GARANTIR_LIQUIDO);
        assertThat(r.valorCobrado()).isEqualTo(d("958.67"));
        assertThat(r.valorTaxa()).isEqualTo(d("58.67"));
        assertThat(r.parcelas()).containsExactly(d("319.56"), d("319.56"), d("319.55"));
    }

    @Test
    void exemploImplanteCredito12x() {
        Resultado r = CalculadoraPagamento.calcular(d("1000"), d("12.40"), ZERO, 12, ModoCalculo.GARANTIR_LIQUIDO);
        assertThat(r.valorCobrado()).isEqualTo(d("1141.55"));
        assertThat(r.valorTaxa()).isEqualTo(d("141.55"));
        List<BigDecimal> esperado = new java.util.ArrayList<>(Collections.nCopies(11, d("95.13")));
        esperado.add(d("95.12"));
        assertThat(r.parcelas()).isEqualTo(esperado);
    }

    @Test
    void acrescimoSimplesSomaPorCima() {
        Resultado r = CalculadoraPagamento.calcular(d("1000"), d("6.12"), ZERO, 3, ModoCalculo.ACRESCIMO_SIMPLES);
        assertThat(r.valorCobrado()).isEqualTo(d("1061.20"));
        assertThat(r.parcelas()).containsExactly(d("353.74"), d("353.73"), d("353.73"));
    }

    @Test
    void valorFixoEntraNaConta() {
        Resultado liquido =
                CalculadoraPagamento.calcular(d("1000"), d("3.15"), d("0.50"), 1, ModoCalculo.GARANTIR_LIQUIDO);
        assertThat(liquido.valorCobrado()).isEqualTo(d("1033.04"));
        Resultado simples =
                CalculadoraPagamento.calcular(d("1000"), d("3.15"), d("0.50"), 1, ModoCalculo.ACRESCIMO_SIMPLES);
        assertThat(simples.valorCobrado()).isEqualTo(d("1032.00"));
    }

    @Test
    void semTaxaCobraABase() {
        Resultado r = CalculadoraPagamento.calcular(d("250.5"), ZERO, ZERO, 1, ModoCalculo.GARANTIR_LIQUIDO);
        assertThat(r.valorCobrado()).isEqualTo(d("250.50"));
        assertThat(r.valorTaxa()).isEqualTo(d("0.00"));
        assertThat(r.parcelas()).containsExactly(d("250.50"));
    }

    @Test
    void carneSemJurosDivideOValorComATaxaDoBoleto() {
        Resultado r = CalculadoraPagamento.carne(d("1000"), d("5"), ZERO, 3, ModoCalculo.GARANTIR_LIQUIDO, ZERO);
        assertThat(r.valorCobrado()).isEqualTo(d("1052.63"));
        assertThat(r.valorJuros()).isEqualTo(d("0.00"));
        assertThat(r.parcelas()).containsExactly(d("350.88"), d("350.88"), d("350.87"));
    }

    @Test
    void carneComJurosUsaParcelasIguaisDaTabelaPrice() {
        Resultado r = CalculadoraPagamento.carne(d("1000"), d("5"), ZERO, 3, ModoCalculo.GARANTIR_LIQUIDO, d("2"));
        assertThat(r.parcelas()).containsExactly(d("365.00"), d("365.00"), d("365.00"));
        assertThat(r.valorCobrado()).isEqualTo(d("1095.00"));
        assertThat(r.valorTaxa()).isEqualTo(d("52.63"));
        assertThat(r.valorJuros()).isEqualTo(d("42.37"));
    }

    @Test
    void carneCobraOValorFixoPorBoleto() {
        // (1000 + 3 × 2,00) / 0,95 = 1058,95
        Resultado r = CalculadoraPagamento.carne(d("1000"), d("5"), d("2"), 3, ModoCalculo.GARANTIR_LIQUIDO, ZERO);
        assertThat(r.valorCobrado()).isEqualTo(d("1058.95"));
    }

    @ParameterizedTest(name = "{0} em {1}x")
    @CsvSource({"0.01, 3", "0.05, 12", "1000.00, 7", "958.67, 3", "1234.56, 11", "99999.99, 12"})
    void parcelasSomamExatamenteOValor(String valor, int n) {
        List<BigDecimal> parcelas = CalculadoraPagamento.dividir(d(valor), n);
        assertThat(parcelas).hasSize(n);
        assertThat(parcelas.stream().reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualTo(d(valor));
        // a diferença entre a maior e a menor é no máximo um centavo, e as maiores vêm primeiro
        assertThat(parcelas.getFirst().subtract(parcelas.getLast())).isBetween(d("0.00"), d("0.01"));
        assertThat(parcelas).isSortedAccordingTo(java.util.Comparator.reverseOrder());
    }

    @Test
    void recusaEntradasInvalidas() {
        assertThatThrownBy(
                        () -> CalculadoraPagamento.calcular(d("100"), d("100"), ZERO, 1, ModoCalculo.GARANTIR_LIQUIDO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CalculadoraPagamento.calcular(d("-1"), ZERO, ZERO, 1, ModoCalculo.GARANTIR_LIQUIDO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CalculadoraPagamento.calcular(d("100"), ZERO, ZERO, 0, ModoCalculo.GARANTIR_LIQUIDO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() ->
                        CalculadoraPagamento.carne(d("100"), ZERO, ZERO, 2, ModoCalculo.GARANTIR_LIQUIDO, d("-1")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static BigDecimal d(String v) {
        return new BigDecimal(v).setScale(2, java.math.RoundingMode.HALF_EVEN);
    }
}
