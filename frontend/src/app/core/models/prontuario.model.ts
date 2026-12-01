import { AreaAtuacao } from './usuario.model';

/** O que o registro de atendimento pede numa área (D-116, D-120). */
export interface CamposProntuario {
  queixa: boolean;
  evolucao: boolean;
  conduta: boolean;
  procedimentos: boolean;
  denteRegiao: boolean;
  encaminhamento: boolean;
  sigiloReforcado: boolean;
  emergenciaPermitida: boolean;
}

export interface ConfiguracaoProntuario {
  id: string | null;
  area: AreaAtuacao;
  /** false: o MASTER ainda não configurou; vale o padrão (só evolução) */
  configurada: boolean;
  campos: CamposProntuario;
  textoSigilo: string;
  atualizadaEm: string | null;
}

/** Campos do registro, na ordem da tela. */
export const CAMPOS_REGISTRO: { chave: keyof CamposProntuario; rotulo: string; dica?: string }[] = [
  { chave: 'queixa', rotulo: 'Queixa / motivo do atendimento' },
  { chave: 'evolucao', rotulo: 'Resumo / evolução da sessão' },
  { chave: 'conduta', rotulo: 'Conduta / plano' },
  { chave: 'procedimentos', rotulo: 'Procedimentos realizados', dica: 'categoria + descrição' },
  { chave: 'denteRegiao', rotulo: 'Dente / região', dica: 'dentro de cada procedimento' },
  { chave: 'encaminhamento', rotulo: 'Encaminhamento' },
];

/** O que impede salvar (a mesma regra é conferida no backend). */
export function problemasDaConfiguracao(c: CamposProntuario): string[] {
  const problemas: string[] = [];
  if (!(c.queixa || c.evolucao || c.conduta || c.procedimentos || c.encaminhamento)) {
    problemas.push('Ligue pelo menos um campo do registro de atendimento.');
  }
  if (c.denteRegiao && !c.procedimentos) {
    problemas.push('Dente/região faz parte do procedimento: ligue também os procedimentos.');
  }
  return problemas;
}
