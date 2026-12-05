package br.com.clinicaviene.dto;

import java.util.UUID;

/**
 * Aviso pessoal em tempo real (D-113, D-114): bloqueio feito por outra pessoa, pedido de bloqueio novo, respondido ou
 * cancelado; solicitação de novo MASTER. O texto já vem pronto (hora da clínica); sem dado clínico.
 */
public record AvisoAgendaDto(String tipo, UUID referenciaId, String texto) {

    public static final String HORARIO_BLOQUEADO = "HORARIO_BLOQUEADO";
    public static final String BLOQUEIO_DESFEITO = "BLOQUEIO_DESFEITO";
    public static final String PEDIDO_BLOQUEIO = "PEDIDO_BLOQUEIO";
    public static final String PEDIDO_BLOQUEIO_RESPONDIDO = "PEDIDO_BLOQUEIO_RESPONDIDO";
    public static final String PEDIDO_BLOQUEIO_CANCELADO = "PEDIDO_BLOQUEIO_CANCELADO";
    /** Para o DEV: um MASTER pediu a criação de outro MASTER (D-114). */
    public static final String SOLICITACAO_MASTER = "SOLICITACAO_MASTER";
    /** Para o MASTER que pediu: o DEV atendeu ou recusou. */
    public static final String SOLICITACAO_MASTER_RESPONDIDA = "SOLICITACAO_MASTER_RESPONDIDA";
    /** Para os MASTER: um desconto acima do limite espera aprovação (D-128). */
    public static final String DESCONTO_AGUARDANDO = "DESCONTO_AGUARDANDO";
    /** Para quem pediu: o MASTER aprovou ou recusou o desconto. */
    public static final String DESCONTO_DECIDIDO = "DESCONTO_DECIDIDO";

    /** Um profissional abriu acesso de emergência ao prontuário (D-122) — para o MASTER, sem conteúdo clínico. */
    public static final String ACESSO_EMERGENCIA = "ACESSO_EMERGENCIA";

    /** Para o profissional responsável: um colega abriu acesso de emergência ao prontuário do paciente dele (D-125). */
    public static final String ACESSO_EMERGENCIA_PACIENTE = "ACESSO_EMERGENCIA_PACIENTE";

    /** Para a recepção e o MASTER: um profissional enviou procedimentos para orçamento (D-140); referência = paciente. */
    public static final String PEDIDO_ORCAMENTO = "PEDIDO_ORCAMENTO";
}
