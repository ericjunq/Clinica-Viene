import { AreaAtuacao } from './usuario.model';

/** Ficha de saúde (anamnese) na lista do profissional vinculado (D-118): sem respostas. */
export interface FichaSaudeResumo {
  id: string;
  pacienteId: string;
  pacienteNome: string | null;
  pacienteIdade: number | null;
  modeloTitulo: string;
  areaAtuacao: AreaAtuacao;
  assinadaEm: string;
  origem: string;
  peloResponsavel: boolean;
  validadeMeses: number;
  validaAte: string;
  vencida: boolean;
  quantidadeAlertas: number;
  ultimaRevisaoEm: string | null;
  /** A ficha que vale agora; as anteriores ficam como histórico. */
  maisRecente: boolean;
}

export interface ItemFichaSaude {
  pergunta: string;
  resposta: string;
  alerta: boolean;
}

/** Ficha completa — só para o profissional vinculado ao paciente (D-088). */
export interface FichaSaude {
  resumo: FichaSaudeResumo;
  alertas: ItemFichaSaude[];
  secoes: { nome: string; itens: ItemFichaSaude[] }[];
  acompanhante: string | null;
  revisoes: { profissionalNome: string | null; revisadaEm: string }[];
}
