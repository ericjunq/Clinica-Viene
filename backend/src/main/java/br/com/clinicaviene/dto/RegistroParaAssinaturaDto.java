package br.com.clinicaviene.dto;

import br.com.clinicaviene.entity.Paciente;
import br.com.clinicaviene.entity.RegistroAtendimento;
import br.com.clinicaviene.entity.Usuario;

/** O que a assinatura do paciente precisa do registro (já conferido o acesso pelo ProntuarioService — D-136). */
public record RegistroParaAssinaturaDto(
        RegistroAtendimento registro, ConteudoRegistro conteudo, Usuario profissional, Paciente paciente) {}
