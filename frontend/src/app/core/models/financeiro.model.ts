import { AreaAtuacao } from './usuario.model';

/** Financeiro (Fase 5, CONTEXTO §8, D-126). Valores em reais e percentuais chegam como número. */

export type FormaPagamento = 'PIX' | 'DEBITO' | 'CREDITO' | 'BOLETO' | 'DINHEIRO';
export type ModoCalculo = 'GARANTIR_LIQUIDO' | 'ACRESCIMO_SIMPLES';
export type MomentoRepasseCarne = 'CONFORME_PAGAMENTO' | 'NA_CONTRATACAO';
export type SituacaoVigencia = 'AGENDADA' | 'VIGENTE' | 'ANTERIOR' | 'SUBSTITUIDA';

export const ROTULO_FORMA: Record<FormaPagamento, string> = {
  PIX: 'PIX',
  DEBITO: 'Débito',
  CREDITO: 'Crédito',
  BOLETO: 'Boleto',
  DINHEIRO: 'Dinheiro',
};

export const FORMAS: FormaPagamento[] = ['PIX', 'DEBITO', 'CREDITO', 'BOLETO', 'DINHEIRO'];

export interface Taxa {
  id: string;
  forma: FormaPagamento;
  parcelas: number;
  percentual: number;
  valorFixo: number;
  provedor: string | null;
  vigenciaInicio: string;
  situacao: SituacaoVigencia;
  criadoPor: string | null;
  criadoEm: string;
}

export interface Repasse {
  id: string;
  categoriaId: string;
  categoriaNome: string;
  areaAtuacao: AreaAtuacao;
  percentualProfissional: number;
  percentualClinica: number;
  vigenciaInicio: string;
  situacao: SituacaoVigencia;
  criadoPor: string | null;
  criadoEm: string;
}

export interface ConfiguracaoFinanceira {
  limiteDescontoPercentual: number;
  modoCalculo: ModoCalculo;
  momentoRepasseCarne: MomentoRepasseCarne;
  jurosCarneMensal: number;
  configurada: boolean;
  alteradoPor: string | null;
  alteradoEm: string | null;
}

/** Linha da tabela de taxas: a que vale hoje e a próxima agendada de cada forma/nº de parcelas. */
export interface LinhaTaxa {
  forma: FormaPagamento;
  parcelas: number;
  vigente: Taxa | null;
  agendada: Taxa | null;
}

/** Agrupa as taxas por forma/parcelas, na ordem das formas e das parcelas. */
export function linhasDeTaxa(taxas: Taxa[]): LinhaTaxa[] {
  const mapa = new Map<string, LinhaTaxa>();
  for (const t of taxas) {
    const chave = `${t.forma}:${t.parcelas}`;
    const linha = mapa.get(chave) ?? {
      forma: t.forma,
      parcelas: t.parcelas,
      vigente: null,
      agendada: null,
    };
    if (t.situacao === 'VIGENTE') linha.vigente = t;
    // a próxima a entrar em vigor (a agendada mais cedo)
    if (
      t.situacao === 'AGENDADA' &&
      (!linha.agendada || t.vigenciaInicio < linha.agendada.vigenciaInicio)
    ) {
      linha.agendada = t;
    }
    mapa.set(chave, linha);
  }
  return [...mapa.values()].sort(
    (a, b) => FORMAS.indexOf(a.forma) - FORMAS.indexOf(b.forma) || a.parcelas - b.parcelas,
  );
}

/** Rótulo "Crédito 3x" / "PIX". */
export function rotuloTaxa(forma: FormaPagamento, parcelas: number): string {
  return forma === 'CREDITO' ? `${ROTULO_FORMA[forma]} ${parcelas}x` : ROTULO_FORMA[forma];
}
