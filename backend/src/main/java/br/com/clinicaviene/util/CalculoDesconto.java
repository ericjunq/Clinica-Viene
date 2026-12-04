package br.com.clinicaviene.util;

import br.com.clinicaviene.enums.TipoDesconto;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Desconto de um item do orçamento (CONTEXTO §8.3, D-126, D-128). Cálculo puro, testado sem banco. Dinheiro sempre
 * {@link BigDecimal} com 2 casas e arredondamento {@code HALF_EVEN}.
 */
public final class CalculoDesconto {

    private static final BigDecimal CEM = new BigDecimal("100");

    private CalculoDesconto() {}

    /**
     * @param valorDesconto em reais
     * @param percentualEfetivo desconto ÷ valor × 100 (4 casas) — comparado com o limite
     * @param parteProfissional valor do procedimento × % do profissional (D-012: sobre o valor cheio); {@code null} se
     *     a categoria ainda não tem repasse configurado
     * @param parteClinica valor final − parte do profissional; {@code null} junto com a anterior
     * @param exigeAprovacao acima do limite, ou a parte da clínica ficaria negativa
     */
    public record Resultado(
            BigDecimal valorDesconto,
            BigDecimal valorFinal,
            BigDecimal percentualEfetivo,
            BigDecimal parteProfissional,
            BigDecimal parteClinica,
            boolean exigeAprovacao) {}

    /**
     * @param tipo {@code null} = sem desconto
     * @param informado o % (tipo PERCENTUAL) ou o valor em reais (tipo VALOR)
     * @param limitePercentual desconto até este % não precisa de aprovação (D-126)
     * @param percentualProfissional % de repasse vigente da categoria, ou {@code null}
     */
    public static Resultado calcular(
            BigDecimal valorProcedimento,
            TipoDesconto tipo,
            BigDecimal informado,
            BigDecimal limitePercentual,
            BigDecimal percentualProfissional) {
        if (valorProcedimento == null || valorProcedimento.signum() <= 0) {
            throw new RegraNegocioException("O valor do procedimento precisa ser maior que zero.");
        }
        BigDecimal valor = valorProcedimento.setScale(2, RoundingMode.HALF_EVEN);
        BigDecimal desconto = BigDecimal.ZERO.setScale(2);
        if (tipo != null) {
            if (informado == null || informado.signum() < 0) {
                throw new RegraNegocioException("Informe o desconto.");
            }
            desconto = switch (tipo) {
                case PERCENTUAL -> {
                    if (informado.compareTo(CEM) > 0) {
                        throw new RegraNegocioException("O desconto não pode passar de 100%.");
                    }
                    yield valor.multiply(informado).divide(CEM, 2, RoundingMode.HALF_EVEN);
                }
                case VALOR -> {
                    BigDecimal v = informado.setScale(2, RoundingMode.HALF_EVEN);
                    if (v.compareTo(valor) > 0) {
                        throw new RegraNegocioException("O desconto não pode passar do valor do procedimento.");
                    }
                    yield v;
                }
            };
        }
        BigDecimal valorFinal = valor.subtract(desconto);
        BigDecimal percentualEfetivo = desconto.multiply(CEM).divide(valor, 4, RoundingMode.HALF_EVEN);
        BigDecimal parteProfissional = null;
        BigDecimal parteClinica = null;
        if (percentualProfissional != null) {
            parteProfissional = valor.multiply(percentualProfissional).divide(CEM, 2, RoundingMode.HALF_EVEN);
            parteClinica = valorFinal.subtract(parteProfissional);
        }
        boolean exige = desconto.signum() > 0
                && (percentualEfetivo.compareTo(limitePercentual) > 0
                        || (parteClinica != null && parteClinica.signum() < 0));
        return new Resultado(desconto, valorFinal, percentualEfetivo, parteProfissional, parteClinica, exige);
    }
}
