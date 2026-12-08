package br.com.clinicaviene.entity;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.clinicaviene.enums.MomentoRepasse;
import br.com.clinicaviene.enums.SituacaoRepasse;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Repasse (D-131): valor cheio × % × fração do pagamento, liberação conforme o momento, acerto e estorno. */
class RepasseTest {

    private static final Instant AGORA = Instant.parse("2027-01-10T12:00:00Z");

    @Test
    void valorCheioVezesPercentualNaFracaoDoPagamento() {
        // procedimento de 1000 com desconto (orçamento de 900), profissional 60%: a clínica arca com o desconto
        assertThat(repasse("400", MomentoRepasse.IMEDIATO).getValor()).isEqualTo(d("266.67"));
        assertThat(repasse("500", MomentoRepasse.IMEDIATO).getValor()).isEqualTo(d("333.33"));
        assertThat(repasse("900", MomentoRepasse.IMEDIATO).getValor()).isEqualTo(d("600.00"));
        assertThat(Repasse.calcular(d("1000"), null, d("900"), d("900"))).isEqualTo(d("0.00"));
    }

    @Test
    void imediatoENaContratacaoJaNascemLiberados() {
        assertThat(repasse("400", MomentoRepasse.IMEDIATO).getValorLiberado()).isEqualTo(d("266.67"));
        assertThat(repasse("500", MomentoRepasse.NA_CONTRATACAO).getValorLiberado())
                .isEqualTo(d("333.33"));
    }

    @Test
    void conformePagamentoLiberaNaProporcaoDoRecebido() {
        Repasse r = repasse("500", MomentoRepasse.CONFORME_PAGAMENTO);
        assertThat(r.getValorLiberado()).isEqualTo(d("0.00"));
        r.acompanharRecebimento(d("250"), d("500"), AGORA);
        assertThat(r.getValorLiberado()).isEqualTo(d("166.66"));
        r.acompanharRecebimento(d("500"), d("500"), AGORA);
        assertThat(r.getValorLiberado()).isEqualTo(d("333.33"));
    }

    @Test
    void estornoDepoisDoAcertoViraCreditoDaClinica() {
        Repasse r = repasse("400", MomentoRepasse.IMEDIATO);
        r.acertar(AGORA);
        assertThat(r.saldo()).isEqualTo(d("0.00"));
        r.cancelar(AGORA);
        assertThat(r.getSituacao()).isEqualTo(SituacaoRepasse.CANCELADO);
        assertThat(r.saldo()).isEqualTo(d("-266.67"));
        // cancelado não volta a liberar
        r.acompanharRecebimento(d("400"), d("400"), AGORA);
        assertThat(r.getValorLiberado()).isEqualTo(d("0.00"));
    }

    private static Repasse repasse(String base, MomentoRepasse momento) {
        return new Repasse(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                d("1000"),
                new BigDecimal("60"),
                d(base),
                d("900"),
                momento,
                AGORA);
    }

    private static BigDecimal d(String v) {
        return new BigDecimal(v).setScale(2, RoundingMode.HALF_EVEN);
    }
}
