package br.com.clinicaviene.dto;

/** Link para o paciente assinar depois (D-137): {@code enviarEmail} = mandar também por e-mail a quem assina. */
public record NovoLinkAssinaturaRequest(Boolean enviarEmail) {

    public boolean enviar() {
        return Boolean.TRUE.equals(enviarEmail);
    }
}
