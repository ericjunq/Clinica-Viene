package br.com.clinicaviene.exceptions;

/** Conflito com o estado atual (ex.: duas gravações iguais ao mesmo tempo, barradas pelo banco) → HTTP 409. */
public class ConflitoException extends RuntimeException {

    public ConflitoException(String mensagem) {
        super(mensagem);
    }
}
