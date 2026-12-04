package br.com.clinicaviene.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.clinicaviene.enums.TipoDesconto;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CalculoDescontoTest {

    private static final BigDecimal LIMITE = new BigDecimal("10");

    private static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    @Test
    void semDesconto() {
        var r = CalculoDesconto.calcular(d("1000"), null, null, LIMITE, d("60"));
        assertThat(r.valorDesconto()).isEqualByComparingTo("0");
        assertThat(r.valorFinal()).isEqualByComparingTo("1000.00");
        assertThat(r.exigeAprovacao()).isFalse();
    }

    @Test
    void exemploDoContextoDezPorCentoComRepasseSobreOValorCheio() {
        // CONTEXTO §8.3: implante R$ 1.000 com 10% → base 900; profissional 60% de 1.000 = 600; clínica 300
        var r = CalculoDesconto.calcular(d("1000"), TipoDesconto.PERCENTUAL, d("10"), LIMITE, d("60"));
        assertThat(r.valorDesconto()).isEqualByComparingTo("100.00");
        assertThat(r.valorFinal()).isEqualByComparingTo("900.00");
        assertThat(r.parteProfissional()).isEqualByComparingTo("600.00");
        assertThat(r.parteClinica()).isEqualByComparingTo("300.00");
        assertThat(r.exigeAprovacao()).isFalse();
    }

    @Test
    void acimaDoLimitePrecisaDeAprovacao() {
        var r = CalculoDesconto.calcular(d("1000"), TipoDesconto.VALOR, d("150"), LIMITE, null);
        assertThat(r.percentualEfetivo()).isEqualByComparingTo("15");
        assertThat(r.exigeAprovacao()).isTrue();
        assertThat(r.parteClinica()).isNull();
    }

    @Test
    void clinicaNoPrejuizoPrecisaDeAprovacaoMesmoDentroDoLimite() {
        // profissional 95%: com 8% de desconto a clínica ficaria com 920 − 950 = −30
        var r = CalculoDesconto.calcular(d("1000"), TipoDesconto.PERCENTUAL, d("8"), LIMITE, d("95"));
        assertThat(r.parteClinica()).isEqualByComparingTo("-30.00");
        assertThat(r.exigeAprovacao()).isTrue();
    }

    @Test
    void arredondaMeioParaOParEEmDuasCasas() {
        // 33,33% de 100,01 = 33,333333 → 33,33
        var r = CalculoDesconto.calcular(d("100.01"), TipoDesconto.PERCENTUAL, d("33.33"), d("50"), null);
        assertThat(r.valorDesconto()).isEqualByComparingTo("33.33");
        assertThat(r.valorFinal()).isEqualByComparingTo("66.68");
    }

    @Test
    void recusaValoresInvalidos() {
        assertThatThrownBy(() -> CalculoDesconto.calcular(d("0"), null, null, LIMITE, null))
                .isInstanceOf(RegraNegocioException.class);
        assertThatThrownBy(() -> CalculoDesconto.calcular(d("100"), TipoDesconto.VALOR, d("100.01"), LIMITE, null))
                .isInstanceOf(RegraNegocioException.class);
        assertThatThrownBy(() -> CalculoDesconto.calcular(d("100"), TipoDesconto.PERCENTUAL, d("101"), LIMITE, null))
                .isInstanceOf(RegraNegocioException.class);
    }
}
