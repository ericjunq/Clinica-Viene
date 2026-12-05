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

// --- prontuário do paciente (D-121, D-122) ---

export type AlertaFicha = 'SEM_FICHA' | 'FICHA_VENCIDA' | 'FICHA_NAO_REVISADA';

export const TEXTO_ALERTA_FICHA: Record<AlertaFicha, string> = {
  SEM_FICHA: 'O paciente não tem ficha de saúde assinada.',
  FICHA_VENCIDA: 'A ficha de saúde do paciente está vencida.',
  FICHA_NAO_REVISADA: 'A ficha de saúde mais recente ainda não foi revisada com o paciente.',
};

/** Códigos de categoria que pedem a ficha de saúde em dia (D-118, D-121). */
export const CATEGORIAS_INVASIVAS = ['CIRURGIA', 'IMPLANTE'];

export interface ProcedimentoRegistro {
  categoriaId: string;
  categoriaCodigo: string;
  categoriaNome: string;
  descricao: string;
  denteRegiao: string | null;
}

export interface ConteudoRegistro {
  campos: CamposProntuario;
  queixa: string | null;
  evolucao: string | null;
  conduta: string | null;
  encaminhamento: string | null;
  procedimentos: ProcedimentoRegistro[];
}

export interface AdendoRegistro {
  id: string;
  profissionalNome: string;
  texto: string;
  criadoEm: string;
  integro: boolean;
}

export interface RegistroAtendimento {
  id: string;
  area: AreaAtuacao;
  profissionalNome: string;
  agendamentoId: string | null;
  atendidoEm: string;
  assinadoEm: string;
  alertaFicha: AlertaFicha | null;
  /** registro de outra área: só se sabe que houve atendimento */
  restrito: boolean;
  conteudo: ConteudoRegistro | null;
  integro: boolean;
  meu: boolean;
  adendos: AdendoRegistro[];
  /** tem procedimentos: o paciente (ou o responsável) assina (D-136) */
  pedeAssinaturaPaciente: boolean;
  /** null enquanto o paciente não assinou */
  assinaturaPaciente: AssinaturaPaciente | null;
  /** os procedimentos já foram enviados à recepção para orçamento (D-140) */
  enviadoARecepcao: boolean;
}

export interface AssinaturaPaciente {
  nomeSignatario: string;
  tipoSignatario: 'PACIENTE' | 'RESPONSAVEL_LEGAL';
  metodo: 'DESENHO' | 'NOME_DIGITADO';
  assinadoEm: string;
}

/** Link para o paciente assinar depois (D-137). */
export interface LinkAssinatura {
  link: string;
  qrCode: string;
  expiraEm: string;
  emailEnviadoPara: string | null;
}

/** Mesma declaração do PDF (o backend é quem grava o texto). */
export const DECLARACAO_PROCEDIMENTO =
  'Declaro que os procedimentos descritos acima foram realizados nesta data e que recebi as explicações e ' +
  'orientações do profissional.';

export interface Prontuario {
  pacienteId: string;
  pacienteNome: string;
  pacienteIdade: number | null;
  alertaFicha: AlertaFicha | null;
  configuracao: ConfiguracaoProntuario;
  registros: RegistroAtendimento[];
}

export interface NovoRegistro {
  agendamentoId: string | null;
  queixa: string | null;
  evolucao: string | null;
  conduta: string | null;
  encaminhamento: string | null;
  procedimentos: { categoriaId: string; descricao: string; denteRegiao: string | null }[];
  cienteAlertaFicha: boolean | null;
}

export interface AcessoClinico {
  vinculado: boolean;
  emergenciaAte: string | null;
  emergenciaPermitida: boolean;
  duracaoEmergenciaHoras: number;
}

export type SituacaoConferencia = 'CONFERIDO' | 'QUESTIONADO';

export interface AcessoEmergencia {
  id: string;
  pacienteId: string;
  pacienteNome: string | null;
  profissionalId: string;
  profissionalNome: string | null;
  inicio: string;
  fim: string;
  vigente: boolean;
  /** motivo administrativo — só na lista do MASTER (D-125) */
  justificativa: string | null;
  conferencia: {
    situacao: SituacaoConferencia;
    comentario: string | null;
    conferidoPorNome: string | null;
    conferidoEm: string;
  } | null;
  /** quando e o que foi aberto com o acesso (sem conteúdo clínico) */
  usos: { quando: string; recurso: string }[];
}

/** Procedimento em edição na tela (a categoria vem da lista da área). */
export interface ProcedimentoEdicao {
  categoriaId: string;
  descricao: string;
  denteRegiao: string;
}

/** Itens da consulta viram procedimentos pré-preenchidos (D-116). */
export function procedimentosDaConsulta(
  itens: { categoriaId: string; descricao: string | null }[],
): ProcedimentoEdicao[] {
  return itens.map((i) => ({
    categoriaId: i.categoriaId,
    descricao: i.descricao ?? '',
    denteRegiao: '',
  }));
}

/**
 * Precisa confirmar ciência antes de registrar? Só quando há cirurgia/implante e a ficha de saúde falta, venceu ou
 * não foi revisada (o backend confere de novo).
 */
export function precisaCiencia(
  procedimentos: ProcedimentoEdicao[],
  codigoDaCategoria: (id: string) => string | undefined,
  alerta: AlertaFicha | null,
): boolean {
  return (
    alerta !== null &&
    procedimentos.some((p) => CATEGORIAS_INVASIVAS.includes(codigoDaCategoria(p.categoriaId) ?? ''))
  );
}

/** Monta o pedido: só os campos ligados; texto vazio vira null; procedimentos sem categoria ficam de fora. */
export function montarRegistro(
  campos: CamposProntuario,
  texto: { queixa: string; evolucao: string; conduta: string; encaminhamento: string },
  procedimentos: ProcedimentoEdicao[],
  agendamentoId: string | null,
  ciente: boolean,
): NovoRegistro {
  const valor = (ligado: boolean, v: string) => (ligado && v.trim() ? v.trim() : null);
  return {
    agendamentoId,
    queixa: valor(campos.queixa, texto.queixa),
    evolucao: valor(campos.evolucao, texto.evolucao),
    conduta: valor(campos.conduta, texto.conduta),
    encaminhamento: valor(campos.encaminhamento, texto.encaminhamento),
    procedimentos: campos.procedimentos
      ? procedimentos
          .filter((p) => p.categoriaId)
          .map((p) => ({
            categoriaId: p.categoriaId,
            descricao: p.descricao.trim(),
            denteRegiao: campos.denteRegiao && p.denteRegiao.trim() ? p.denteRegiao.trim() : null,
          }))
      : [],
    cienteAlertaFicha: ciente || null,
  };
}

/** Algo escrito? (o backend recusa registro vazio) */
export function registroVazio(r: NovoRegistro): boolean {
  return (
    !r.queixa && !r.evolucao && !r.conduta && !r.encaminhamento && r.procedimentos.length === 0
  );
}
