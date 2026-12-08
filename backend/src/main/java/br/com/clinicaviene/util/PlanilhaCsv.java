package br.com.clinicaviene.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;

/**
 * Planilha CSV para abrir no Excel/LibreOffice em português (D-142): separador ";", vírgula decimal, linhas com CRLF e
 * UTF-8 com BOM (sem o BOM o Excel mostra os acentos errados). Campos com ";", aspas ou quebra de linha vão entre aspas.
 * Campo que começa com "=", "+", "-" ou "@" ganha um apóstrofo na frente, para a planilha não o executar como fórmula
 * (injeção de fórmula — ex.: um nome cadastrado como "=HYPERLINK(...)").
 */
public final class PlanilhaCsv {

    private static final String BOM = "﻿";

    private final StringBuilder texto = new StringBuilder(BOM);

    public PlanilhaCsv linha(String... campos) {
        for (int i = 0; i < campos.length; i++) {
            if (i > 0) {
                texto.append(';');
            }
            texto.append(campo(campos[i]));
        }
        texto.append("\r\n");
        return this;
    }

    public byte[] bytes() {
        return texto.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** "1234,50" (sem separador de milhar, para a planilha reconhecer como número). */
    public static String numero(BigDecimal valor) {
        return valor == null
                ? ""
                : valor.setScale(2, RoundingMode.HALF_EVEN).toPlainString().replace('.', ',');
    }

    static String campo(String valor) {
        if (valor == null) {
            return "";
        }
        String v = valor;
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0 && !ehNumero(v)) {
            v = "'" + v;
        }
        if (v.contains(";") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    /** Valores negativos gerados por {@link #numero} (ex.: "-100,00") continuam números. */
    private static boolean ehNumero(String v) {
        return v.matches("-\\d+(,\\d+)?");
    }
}
