package br.com.clinicaviene.dto;


/** O DEV cria o MASTER pedido, definindo a senha provisória (trocada no primeiro acesso). */
/** {@code senhaProvisoria}: obrigatória no pedido de novo MASTER; ignorada na promoção (o usuário já tem senha). */
public record AtenderSolicitacaoMasterRequest(String senhaProvisoria) {

    @Override
    public String toString() {
        return "AtenderSolicitacaoMasterRequest[***]";
    }
}
