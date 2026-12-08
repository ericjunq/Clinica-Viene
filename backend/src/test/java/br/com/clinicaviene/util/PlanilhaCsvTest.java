package br.com.clinicaviene.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** Planilha CSV do relatório (D-142). */
class PlanilhaCsvTest {

    @Test
    void comecaComBomSeparaPorPontoEVirgulaETerminaComCrlf() {
        String texto = new String(new PlanilhaCsv().linha("Recebido", "1234,50").bytes(), StandardCharsets.UTF_8);
        assertThat(texto).isEqualTo("﻿Recebido;1234,50\r\n");
    }

    @Test
    void numeroComVirgulaDecimalSemMilhar() {
        assertThat(PlanilhaCsv.numero(new BigDecimal("1234.5"))).isEqualTo("1234,50");
        assertThat(PlanilhaCsv.numero(new BigDecimal("-100"))).isEqualTo("-100,00");
        assertThat(PlanilhaCsv.numero(null)).isEmpty();
    }

    @Test
    void campoComSeparadorOuAspasVaiEntreAspas() {
        assertThat(PlanilhaCsv.campo("Silva; Ana")).isEqualTo("\"Silva; Ana\"");
        assertThat(PlanilhaCsv.campo("Ana \"Dra\"")).isEqualTo("\"Ana \"\"Dra\"\"\"");
    }

    @Test
    void formulaNaoEExecutadaMasNumeroNegativoContinuaNumero() {
        assertThat(PlanilhaCsv.campo("=HYPERLINK(\"x\")")).isEqualTo("\"'=HYPERLINK(\"\"x\"\")\"");
        assertThat(PlanilhaCsv.campo("@SUM(A1)")).isEqualTo("'@SUM(A1)");
        assertThat(PlanilhaCsv.campo("-100,00")).isEqualTo("-100,00");
    }
}
