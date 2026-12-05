package br.com.clinicaviene.dto;

import java.util.List;

/**
 * O que o paciente vê na página do link antes de assinar (D-137): só os procedimentos, sem anotações clínicas.
 *
 * @param signatario nome de quem assina (paciente, ou responsável legal se menor)
 * @param papel "Paciente" ou "Responsável legal"
 * @param atendidoEm data e hora do atendimento, já na hora da clínica
 */
public record ResumoAssinaturaResponse(
        String pacienteNome,
        String profissionalNome,
        String atendidoEm,
        List<ConteudoRegistro.Procedimento> procedimentos,
        String signatario,
        String papel,
        String declaracao) {}
