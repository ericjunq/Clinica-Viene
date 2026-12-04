package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.FormaPagamento;
import br.com.clinicaviene.enums.MomentoRepasse;
import br.com.clinicaviene.enums.SituacaoRepasse;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Repasses (D-131): resumo por profissional e o detalhe de um profissional (repasses e acertos). Só o MASTER. */
public final class RepassesResponse {

    private RepassesResponse() {}

    /**
     * @param devido soma dos repasses ativos
     * @param liberado parte liberada (o paciente pagou ou o carnê foi contratado — conforme a configuração)
     * @param pago já acertado com o profissional (inclui o de repasses depois cancelados)
     * @param aPagar liberado ainda não acertado (negativo = a clínica tem crédito por estorno)
     * @param aguardando devido que ainda não foi liberado (boletos/carnês a receber)
     */
    public record Resumo(
            UUID profissionalId,
            String profissionalNome,
            BigDecimal devido,
            BigDecimal liberado,
            BigDecimal pago,
            BigDecimal aPagar,
            BigDecimal aguardando) {}

    public record Item(
            UUID id,
            UUID orcamentoId,
            String pacienteNome,
            String categoriaNome,
            String descricao,
            FormaPagamento forma,
            int numeroParcelas,
            BigDecimal valorProcedimento,
            BigDecimal percentualProfissional,
            BigDecimal valor,
            MomentoRepasse momento,
            BigDecimal valorLiberado,
            BigDecimal valorPago,
            SituacaoRepasse situacao,
            Instant criadoEm) {}

    public record Acerto(UUID id, BigDecimal valor, String observacao, String registradoPor, Instant registradoEm) {}

    public record DoProfissional(Resumo resumo, List<Item> repasses, List<Acerto> acertos) {}
}
