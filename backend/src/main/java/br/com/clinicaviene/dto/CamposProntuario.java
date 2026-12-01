package br.com.clinicaviene.dto;

/**
 * O que o registro de atendimento pede numa área (D-116, D-120): campos pré-definidos ligados/desligados e as duas
 * regras da área. Também é o que cada registro guarda dos campos que valiam na hora (4C).
 *
 * @param queixa queixa/motivo do atendimento
 * @param evolucao resumo/evolução da sessão
 * @param conduta conduta/plano
 * @param procedimentos procedimentos realizados (categoria + descrição)
 * @param denteRegiao dente/região dentro de cada procedimento (exige {@code procedimentos})
 * @param encaminhamento encaminhamento
 * @param sigiloReforcado mostra o aviso de sigilo reforçado ao registrar
 * @param emergenciaPermitida permite o acesso de emergência ao prontuário nesta área (4D)
 */
public record CamposProntuario(
        boolean queixa,
        boolean evolucao,
        boolean conduta,
        boolean procedimentos,
        boolean denteRegiao,
        boolean encaminhamento,
        boolean sigiloReforcado,
        boolean emergenciaPermitida) {

    /** Área ainda não configurada pelo MASTER: só a evolução, sem emergência (o mais restrito). */
    public static final CamposProntuario PADRAO =
            new CamposProntuario(false, true, false, false, false, false, false, false);

    public boolean algumCampo() {
        return queixa || evolucao || conduta || procedimentos || encaminhamento;
    }
}
