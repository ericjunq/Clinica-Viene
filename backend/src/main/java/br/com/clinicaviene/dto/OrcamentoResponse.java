package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.SituacaoDesconto;
import br.com.clinicaviene.enums.SituacaoOrcamento;
import br.com.clinicaviene.enums.TipoDesconto;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Orçamento com itens e totais (D-128). {@code parteProfissional}/{@code parteClinica} (repasse) só aparecem para o
 * MASTER — o % de repasse é configuração dele (D-126).
 */
public record OrcamentoResponse(
        UUID id,
        UUID pacienteId,
        String pacienteNome,
        SituacaoOrcamento situacao,
        String observacao,
        List<Item> itens,
        BigDecimal totalProcedimentos,
        BigDecimal totalDescontos,
        BigDecimal totalFinal,
        boolean aguardandoAprovacao,
        String criadoPor,
        Instant criadoEm,
        Instant fechadoEm,
        Instant canceladoEm,
        String motivoCancelamento) {

    public record Item(
            UUID id,
            int ordem,
            UUID categoriaId,
            String categoriaNome,
            String descricao,
            UUID profissionalId,
            String profissionalNome,
            BigDecimal valorProcedimento,
            TipoDesconto descontoTipo,
            BigDecimal descontoPercentual,
            BigDecimal descontoInformado,
            BigDecimal valorDesconto,
            BigDecimal valorFinal,
            BigDecimal percentualDescontoEfetivo,
            String descontoMotivo,
            SituacaoDesconto descontoSituacao,
            String descontoPedidoPor,
            String descontoDecididoPor,
            String descontoResposta,
            BigDecimal parteProfissional,
            BigDecimal parteClinica) {}
}
