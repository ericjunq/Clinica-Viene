package br.com.clinicaviene.dto;

import java.time.Instant;

/**
 * Situação do profissional com o paciente (D-122), para a tela oferecer o acesso de emergência. Sem dado clínico.
 *
 * @param vinculado tem vínculo ativo
 * @param emergenciaAte até quando vale o acesso de emergência vigente ({@code null} se não há)
 * @param emergenciaPermitida a área do profissional permite acesso de emergência (D-120)
 * @param duracaoEmergenciaHoras quanto dura um acesso de emergência
 */
public record AcessoClinicoResponse(
        boolean vinculado, Instant emergenciaAte, boolean emergenciaPermitida, long duracaoEmergenciaHoras) {}
