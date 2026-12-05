package br.com.clinicaviene.dto;

import java.time.Instant;

/**
 * Link para o paciente assinar depois (D-137).
 *
 * @param qrCode PNG em data URI, para o paciente ler com o celular
 * @param emailEnviadoPara e-mail (mascarado) que recebeu o link, ou {@code null} se não houve envio
 */
public record LinkAssinaturaResponse(String link, String qrCode, Instant expiraEm, String emailEnviadoPara) {}
