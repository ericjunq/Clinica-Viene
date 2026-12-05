package br.com.clinicaviene.exceptions;

/** Link de assinatura do procedimento inválido, expirado, já usado, cancelado ou bloqueado por CPF errado (D-137). */
public class LinkAssinaturaInvalidoException extends RecursoNaoEncontradoException {

    public LinkAssinaturaInvalidoException() {
        super("Este link para assinar é inválido, expirou ou já foi usado. Peça um novo à clínica.");
    }
}
