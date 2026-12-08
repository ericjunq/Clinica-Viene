package br.com.clinicaviene.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.clinicaviene.enums.FormaPagamento;
import br.com.clinicaviene.enums.ModoCalculo;
import br.com.clinicaviene.enums.SituacaoPagamento;
import br.com.clinicaviene.enums.SituacaoParcela;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.util.CalculadoraPagamento;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Pagamento (D-130): parcelas do carnê, adiantamento que abate as últimas, cancelamento e estorno. */
class PagamentoTest {

    private static final Instant AGORA = Instant.parse("2027-01-10T12:00:00Z");
    private static final UUID USUARIO = UUID.randomUUID();

    @Test
    void carneVenceTodoMesNoMesmoDiaOuNoUltimoDoMes() {
        Pagamento p = carne("1000", 4, LocalDate.of(2027, 1, 31));
        assertThat(p.isCarne()).isTrue();
        assertThat(p.getSituacao()).isEqualTo(SituacaoPagamento.PENDENTE);
        assertThat(p.getParcelas())
                .extracting(Parcela::getVencimento)
                .containsExactly(
                        LocalDate.of(2027, 1, 31),
                        LocalDate.of(2027, 2, 28),
                        LocalDate.of(2027, 3, 31),
                        LocalDate.of(2027, 4, 30));
        assertThat(p.getParcelas()).extracting(Parcela::getValor).containsOnly(d("250.00"));
    }

    @Test
    void recebimentoPagaAMaisAntigaEOExcedenteAbateAsUltimas() {
        Pagamento p = carne("1000", 4, LocalDate.of(2027, 2, 10));

        p.receber(d("250"), AGORA);
        assertThat(p.getSituacao()).isEqualTo(SituacaoPagamento.PARCIAL);
        assertThat(pagos(p)).containsExactly(d("250.00"), d("0.00"), d("0.00"), d("0.00"));

        // adiantamento: 250 na 2ª e 150 abatem a última
        List<Pagamento.Aplicacao> aplicacoes = p.receber(d("400"), AGORA);
        assertThat(aplicacoes).extracting(a -> (int) a.parcela().getNumero()).containsExactly(2, 4);
        assertThat(pagos(p)).containsExactly(d("250.00"), d("250.00"), d("0.00"), d("150.00"));
        assertThat(p.emAberto()).isEqualTo(d("350.00"));

        assertThatThrownBy(() -> p.receber(d("350.01"), AGORA)).isInstanceOf(RegraNegocioException.class);
        p.receber(d("350"), AGORA);
        assertThat(p.getSituacao()).isEqualTo(SituacaoPagamento.QUITADO);
        assertThat(p.getParcelas()).extracting(Parcela::getSituacao).containsOnly(SituacaoParcela.PAGA);
        assertThat(p.parcelasPagas()).isEqualTo(4);
        assertThatThrownBy(() -> p.receber(d("1"), AGORA)).isInstanceOf(RegraNegocioException.class);
    }

    @Test
    void parcelaPendenteVencidaApareceAtrasada() {
        Pagamento p = carne("300", 3, LocalDate.of(2027, 1, 10));
        Parcela primeira = p.getParcelas().getFirst();
        assertThat(primeira.situacaoEm(LocalDate.of(2027, 1, 10))).isEqualTo(SituacaoParcela.PENDENTE);
        assertThat(primeira.situacaoEm(LocalDate.of(2027, 1, 11))).isEqualTo(SituacaoParcela.ATRASADA);
    }

    @Test
    void cartaoNasceQuitadoECancelarViraEstorno() {
        CalculadoraPagamento.Resultado r = CalculadoraPagamento.calcular(
                d("1000"), new BigDecimal("6.1200"), d("0"), 3, ModoCalculo.GARANTIR_LIQUIDO);
        Pagamento p =
                new Pagamento(UUID.randomUUID(), snapshot(FormaPagamento.CREDITO, 3, r, "6.12"), null, USUARIO, AGORA);
        assertThat(p.getSituacao()).isEqualTo(SituacaoPagamento.QUITADO);
        assertThat(p.getValorRecebido()).isEqualTo(d("1065.19"));
        assertThat(p.getParcelas()).isEmpty();
        assertThatThrownBy(() -> p.receber(d("1"), AGORA)).isInstanceOf(RegraNegocioException.class);

        assertThat(p.cancelar("Lançado errado", USUARIO, AGORA)).isEqualTo(d("1065.19"));
        assertThat(p.getSituacao()).isEqualTo(SituacaoPagamento.ESTORNADO);
        assertThat(p.emAberto()).isEqualTo(d("0.00"));
        assertThatThrownBy(() -> p.cancelar("De novo", USUARIO, AGORA)).isInstanceOf(RegraNegocioException.class);
    }

    @Test
    void boletoSemNadaRecebidoFicaCanceladoComAsParcelas() {
        Pagamento p = carne("200", 2, LocalDate.of(2027, 2, 1));
        assertThat(p.cancelar("Paciente vai pagar no PIX", USUARIO, AGORA)).isEqualTo(d("0.00"));
        assertThat(p.getSituacao()).isEqualTo(SituacaoPagamento.CANCELADO);
        assertThat(p.getParcelas()).extracting(Parcela::getSituacao).containsOnly(SituacaoParcela.CANCELADA);
    }

    // --- apoio ---

    private static Pagamento carne(String base, int n, LocalDate primeiro) {
        CalculadoraPagamento.Resultado r = CalculadoraPagamento.carne(
                d(base), new BigDecimal("0.0000"), d("0"), n, ModoCalculo.GARANTIR_LIQUIDO, BigDecimal.ZERO);
        return new Pagamento(UUID.randomUUID(), snapshot(FormaPagamento.BOLETO, n, r, "0"), primeiro, USUARIO, AGORA);
    }

    private static Pagamento.Snapshot snapshot(
            FormaPagamento forma, int n, CalculadoraPagamento.Resultado r, String pct) {
        ConfiguracaoTaxa taxa = new ConfiguracaoTaxa(
                forma,
                forma == FormaPagamento.CREDITO ? n : 1,
                new BigDecimal(pct),
                d("0"),
                "Teste",
                LocalDate.of(2027, 1, 1),
                USUARIO,
                AGORA);
        return new Pagamento.Snapshot(forma, n, r, taxa, ModoCalculo.GARANTIR_LIQUIDO, BigDecimal.ZERO);
    }

    private static List<BigDecimal> pagos(Pagamento p) {
        return p.getParcelas().stream().map(Parcela::getValorPago).toList();
    }

    private static BigDecimal d(String v) {
        return new BigDecimal(v).setScale(2, java.math.RoundingMode.HALF_EVEN);
    }
}
