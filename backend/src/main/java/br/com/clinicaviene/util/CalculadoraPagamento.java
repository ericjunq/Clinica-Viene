package br.com.clinicaviene.util;

import br.com.clinicaviene.enums.ModoCalculo;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Calculadora do valor cobrado e das parcelas (CONTEXTO §8.3, D-010, D-129). Dinheiro com 2 casas, arredondamento
 * {@code HALF_EVEN}; a soma das parcelas é sempre exatamente o valor cobrado.
 *
 * <ul>
 *   <li>{@link ModoCalculo#GARANTIR_LIQUIDO}: {@code cobrado = (base + fixo) / (1 − taxa%)} — a clínica recebe a base.
 *   <li>{@link ModoCalculo#ACRESCIMO_SIMPLES}: {@code cobrado = base × (1 + taxa%) + fixo}.
 * </ul>
 *
 * Parcelas: {@code cobrado / n} truncado no centavo; os centavos que sobram vão um em cada, nas primeiras parcelas.
 * Carnê próprio (boleto por parcela — D-035/D-126): a taxa do boleto vale para cada boleto (o valor fixo entra uma vez
 * por boleto) e, com juros mensais acima de zero, as parcelas seguem a tabela Price (todas iguais) sobre o valor com a
 * taxa.
 */
public final class CalculadoraPagamento {

    private static final BigDecimal CEM = new BigDecimal("100");
    private static final BigDecimal CENTAVO = new BigDecimal("0.01");
    private static final MathContext PRECISAO = new MathContext(34, RoundingMode.HALF_EVEN);

    private CalculadoraPagamento() {}

    /**
     * @param base o que a clínica quer receber (valor final dos itens, já com desconto)
     * @param valorCobrado o que o paciente paga no total
     * @param valorTaxa a parte da operadora/banco ({@code cobrado − base − juros})
     * @param valorJuros juros do carnê próprio (zero nas outras formas)
     * @param parcelas valores das parcelas, na ordem (somam o valor cobrado)
     */
    public record Resultado(
            BigDecimal base,
            BigDecimal valorCobrado,
            BigDecimal valorTaxa,
            BigDecimal valorJuros,
            List<BigDecimal> parcelas) {}

    /** Pagamento pela operadora (PIX, débito, dinheiro, boleto à vista, crédito em 1x a 12x). */
    public static Resultado calcular(
            BigDecimal base, BigDecimal percentualTaxa, BigDecimal valorFixo, int numeroParcelas, ModoCalculo modo) {
        exigirEntrada(base, percentualTaxa, valorFixo, numeroParcelas);
        BigDecimal b = dinheiro(base);
        BigDecimal cobrado = comTaxa(b, percentualTaxa, dinheiro(valorFixo), modo);
        return new Resultado(
                b, cobrado, cobrado.subtract(b), dinheiro(BigDecimal.ZERO), dividir(cobrado, numeroParcelas));
    }

    /** Carnê próprio: um boleto por parcela, com juros mensais opcionais (0% = divisão simples). */
    public static Resultado carne(
            BigDecimal base,
            BigDecimal percentualTaxa,
            BigDecimal valorFixoPorBoleto,
            int numeroParcelas,
            ModoCalculo modo,
            BigDecimal jurosMensalPercentual) {
        exigirEntrada(base, percentualTaxa, valorFixoPorBoleto, numeroParcelas);
        if (jurosMensalPercentual == null || jurosMensalPercentual.signum() < 0) {
            throw new IllegalArgumentException("Juros mensais inválidos");
        }
        BigDecimal b = dinheiro(base);
        BigDecimal fixoTotal = dinheiro(valorFixoPorBoleto).multiply(BigDecimal.valueOf(numeroParcelas));
        BigDecimal semJuros = comTaxa(b, percentualTaxa, fixoTotal, modo);
        if (jurosMensalPercentual.signum() == 0) {
            return new Resultado(
                    b, semJuros, semJuros.subtract(b), dinheiro(BigDecimal.ZERO), dividir(semJuros, numeroParcelas));
        }
        BigDecimal parcela = price(semJuros, jurosMensalPercentual, numeroParcelas);
        BigDecimal cobrado = parcela.multiply(BigDecimal.valueOf(numeroParcelas));
        List<BigDecimal> parcelas = new ArrayList<>(numeroParcelas);
        for (int i = 0; i < numeroParcelas; i++) {
            parcelas.add(parcela);
        }
        return new Resultado(b, cobrado, semJuros.subtract(b), cobrado.subtract(semJuros), List.copyOf(parcelas));
    }

    /** Divide o valor em {@code n} parcelas; os centavos que sobram vão para as primeiras. */
    public static List<BigDecimal> dividir(BigDecimal valor, int n) {
        if (n < 1) {
            throw new IllegalArgumentException("Número de parcelas inválido");
        }
        BigDecimal total = dinheiro(valor);
        BigDecimal piso = total.divide(BigDecimal.valueOf(n), 2, RoundingMode.DOWN);
        int sobra = total.subtract(piso.multiply(BigDecimal.valueOf(n)))
                .movePointRight(2)
                .intValueExact();
        List<BigDecimal> parcelas = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            parcelas.add(i < sobra ? piso.add(CENTAVO) : piso);
        }
        return List.copyOf(parcelas);
    }

    private static BigDecimal comTaxa(BigDecimal base, BigDecimal percentual, BigDecimal fixo, ModoCalculo modo) {
        return switch (modo) {
            case GARANTIR_LIQUIDO ->
                base.add(fixo).multiply(CEM).divide(CEM.subtract(percentual), 2, RoundingMode.HALF_EVEN);
            case ACRESCIMO_SIMPLES ->
                base.multiply(CEM.add(percentual))
                        .divide(CEM, 2, RoundingMode.HALF_EVEN)
                        .add(fixo);
        };
    }

    /** Parcela da tabela Price: {@code PV × i / (1 − (1 + i)^−n)}, arredondada no centavo. */
    private static BigDecimal price(BigDecimal valor, BigDecimal jurosMensalPercentual, int n) {
        BigDecimal i = jurosMensalPercentual.divide(CEM, PRECISAO);
        BigDecimal fator = BigDecimal.ONE.add(i).pow(n, PRECISAO);
        BigDecimal desconto = BigDecimal.ONE.subtract(BigDecimal.ONE.divide(fator, PRECISAO));
        return valor.multiply(i).divide(desconto, 2, RoundingMode.HALF_EVEN);
    }

    private static void exigirEntrada(BigDecimal base, BigDecimal percentual, BigDecimal fixo, int n) {
        if (base == null || base.signum() < 0) {
            throw new IllegalArgumentException("Valor base inválido");
        }
        if (percentual == null || percentual.signum() < 0 || percentual.compareTo(CEM) >= 0) {
            throw new IllegalArgumentException("Taxa inválida (0% até menos de 100%)");
        }
        if (fixo == null || fixo.signum() < 0) {
            throw new IllegalArgumentException("Valor fixo inválido");
        }
        if (n < 1) {
            throw new IllegalArgumentException("Número de parcelas inválido");
        }
    }

    private static BigDecimal dinheiro(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_EVEN);
    }
}
