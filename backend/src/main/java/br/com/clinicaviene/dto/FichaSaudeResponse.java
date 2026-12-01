package br.com.clinicaviene.dto;

import java.time.Instant;
import java.util.List;

/**
 * Ficha de saúde completa, só para o profissional vinculado (D-088, D-118). {@code alertas}: respostas que pedem
 * atenção (alergias, anticoagulantes...), para o topo da tela.
 */
public record FichaSaudeResponse(
        FichaSaudeResumoResponse resumo,
        List<Item> alertas,
        List<Secao> secoes,
        String acompanhante,
        List<Revisao> revisoes) {

    public record Item(String pergunta, String resposta, boolean alerta) {}

    public record Secao(String nome, List<Item> itens) {}

    public record Revisao(String profissionalNome, Instant revisadaEm) {}

    @Override
    public String toString() {
        return "FichaSaudeResponse[" + resumo.id() + "]";
    }
}
