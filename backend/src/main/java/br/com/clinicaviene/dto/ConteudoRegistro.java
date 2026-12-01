package br.com.clinicaviene.dto;

import java.util.List;
import java.util.UUID;

/**
 * O que fica cifrado no registro de atendimento (D-121): os campos da área que valiam na hora e o que foi escrito.
 * A categoria do procedimento é copiada (código e nome), para o registro não depender de mudanças posteriores.
 */
public record ConteudoRegistro(
        CamposProntuario campos,
        String queixa,
        String evolucao,
        String conduta,
        String encaminhamento,
        List<Procedimento> procedimentos) {

    public record Procedimento(
            UUID categoriaId, String categoriaCodigo, String categoriaNome, String descricao, String denteRegiao) {}
}
