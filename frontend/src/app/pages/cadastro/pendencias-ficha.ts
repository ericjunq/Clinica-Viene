import { FormularioCadastro, RespostaAnamnese } from '../../core/models/cadastro.model';
import { pendentes } from './anamnese-form.component';

/**
 * O que ainda falta para o paciente conferir a ficha (Melhorias): dados incompletos, perguntas obrigatórias sem
 * resposta e a política de privacidade (não publicada pela clínica ou não marcada). Vazio = pode conferir.
 */
export function pendenciasDaFicha(
  formulario: FormularioCadastro,
  dadosValidos: boolean,
  respostas: Record<string, RespostaAnamnese>,
  decisoes: Record<string, boolean>,
): string[] {
  const lista: string[] = [];
  if (!dadosValidos) {
    lista.push('Complete ou corrija os campos de "Seus dados".');
  }
  const semResposta = pendentes(formulario.anamnese.perguntas, respostas).length;
  if (semResposta) {
    lista.push(
      semResposta === 1
        ? 'Há 1 pergunta obrigatória da ficha de saúde sem resposta.'
        : `Há ${semResposta} perguntas obrigatórias da ficha de saúde sem resposta.`,
    );
  }
  const obrigatorios = formulario.termos.filter((t) => t.obrigatorio);
  if (!obrigatorios.length) {
    lista.push(
      'A clínica ainda não publicou a política de privacidade: avise a recepção antes de continuar.',
    );
  } else if (!obrigatorios.every((t) => decisoes[t.id])) {
    lista.push('Marque que leu a política de privacidade (em "Privacidade").');
  }
  return lista;
}
