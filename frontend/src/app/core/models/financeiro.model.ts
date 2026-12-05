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
  /** A recepção (ADMIN) também estorna pagamentos já recebidos (D-131). */
  adminPodeEstornar: boolean;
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

// --- orçamento (D-128) ---

export type SituacaoOrcamento = 'ABERTO' | 'FECHADO' | 'CANCELADO';
export type TipoDesconto = 'PERCENTUAL' | 'VALOR';
export type SituacaoDesconto =
  'SEM_DESCONTO' | 'DENTRO_DO_LIMITE' | 'AGUARDANDO_APROVACAO' | 'APROVADO' | 'RECUSADO';

export const ROTULO_SITUACAO_DESCONTO: Record<SituacaoDesconto, string> = {
  SEM_DESCONTO: '',
  DENTRO_DO_LIMITE: 'desconto ok',
  AGUARDANDO_APROVACAO: 'aguardando o MASTER',
  APROVADO: 'desconto aprovado',
  RECUSADO: 'desconto recusado',
};

export interface ItemOrcamento {
  id: string;
  ordem: number;
  categoriaId: string;
  categoriaNome: string;
  descricao: string | null;
  profissionalId: string;
  profissionalNome: string;
  valorProcedimento: number;
  descontoTipo: TipoDesconto | null;
  descontoPercentual: number | null;
  descontoInformado: number | null;
  valorDesconto: number;
  valorFinal: number;
  percentualDescontoEfetivo: number;
  descontoMotivo: string | null;
  descontoSituacao: SituacaoDesconto;
  descontoPedidoPor: string | null;
  descontoDecididoPor: string | null;
  descontoResposta: string | null;
  /** Só para o MASTER. */
  parteProfissional: number | null;
  parteClinica: number | null;
}

export interface Orcamento {
  id: string;
  pacienteId: string;
  pacienteNome: string;
  situacao: SituacaoOrcamento;
  observacao: string | null;
  itens: ItemOrcamento[];
  totalProcedimentos: number;
  totalDescontos: number;
  totalFinal: number;
  aguardandoAprovacao: boolean;
  criadoPor: string | null;
  criadoEm: string;
  fechadoEm: string | null;
  canceladoEm: string | null;
  motivoCancelamento: string | null;
}

export interface NovoItemOrcamento {
  categoriaId: string;
  descricao: string | null;
  profissionalId: string;
  valorProcedimento: number;
  descontoTipo: TipoDesconto | null;
  desconto: number | null;
  descontoMotivo: string | null;
}

/**
 * Prévia do desconto na tela (o backend recalcula e decide a aprovação): valor do desconto em reais e se passa do
 * limite. Mesmo arredondamento do backend (meio para o par, 2 casas).
 */
export function previaDesconto(
  valor: number,
  tipo: TipoDesconto | null,
  desconto: number | null,
  limitePercentual: number,
): { valorDesconto: number; valorFinal: number; percentual: number; acimaDoLimite: boolean } {
  if (!valor || valor <= 0 || !tipo || !desconto || desconto <= 0) {
    return {
      valorDesconto: 0,
      valorFinal: valor > 0 ? valor : 0,
      percentual: 0,
      acimaDoLimite: false,
    };
  }
  const bruto = tipo === 'PERCENTUAL' ? (valor * desconto) / 100 : desconto;
  const valorDesconto = arredondarMeioParaPar(Math.min(bruto, valor));
  const percentual = (valorDesconto * 100) / valor;
  return {
    valorDesconto,
    valorFinal: arredondarMeioParaPar(valor - valorDesconto),
    percentual,
    acimaDoLimite: percentual > limitePercentual + 1e-9,
  };
}

/** Arredonda em 2 casas, meio para o par (HALF_EVEN), como o backend. */
export function arredondarMeioParaPar(v: number): number {
  const centavos = v * 100;
  const base = Math.floor(centavos);
  const resto = centavos - base;
  const eps = 1e-8;
  let r: number;
  if (resto > 0.5 + eps) r = base + 1;
  else if (resto < 0.5 - eps) r = base;
  else r = base % 2 === 0 ? base : base + 1;
  return r / 100;
}

// --- simulação de pagamento (D-129) ---

export interface OpcaoPagamento {
  forma: FormaPagamento;
  numeroParcelas: number;
  /** Boleto próprio parcelado: um boleto por mês. */
  carne: boolean;
  percentualTaxa: number;
  valorFixo: number;
  valorCobrado: number;
  valorTaxa: number;
  valorJuros: number;
  /** Somam exatamente o valor cobrado; as maiores (centavo a mais) vêm primeiro. */
  valoresParcelas: number[];
}

export interface SimulacaoPagamento {
  orcamentoId: string | null;
  base: number;
  modoCalculo: ModoCalculo;
  jurosCarneMensal: number;
  aguardandoAprovacao: boolean;
  opcoes: OpcaoPagamento[];
}

/** "PIX", "Crédito 3x", "Boleto à vista", "Carnê 3x". */
export function rotuloOpcao(o: OpcaoPagamento): string {
  if (o.carne) return `Carnê ${o.numeroParcelas}x`;
  if (o.forma === 'BOLETO') return 'Boleto à vista';
  return rotuloTaxa(o.forma, o.numeroParcelas);
}

const REAIS = new Intl.NumberFormat('pt-BR', {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

/** Parcelas agrupadas: "R$ 355,07 + 2× R$ 355,06", "12× R$ 95,13", "R$ 1.000,00". */
export function resumoParcelas(valores: number[]): string {
  const grupos: { valor: number; vezes: number }[] = [];
  for (const v of valores) {
    const ultimo = grupos.at(-1);
    if (ultimo && ultimo.valor === v) ultimo.vezes++;
    else grupos.push({ valor: v, vezes: 1 });
  }
  return grupos
    .map((g) => `${g.vezes > 1 ? `${g.vezes}× ` : ''}R$ ${REAIS.format(g.valor)}`)
    .join(' + ');
}

// --- pagamentos (D-130) ---

export type SituacaoPagamento = 'PENDENTE' | 'PARCIAL' | 'QUITADO' | 'CANCELADO' | 'ESTORNADO';
export type SituacaoParcela = 'PENDENTE' | 'PAGA' | 'CANCELADA' | 'ATRASADA';

export const ROTULO_SITUACAO_PAGAMENTO: Record<SituacaoPagamento, string> = {
  PENDENTE: 'a receber',
  PARCIAL: 'recebendo',
  QUITADO: 'quitado',
  CANCELADO: 'cancelado',
  ESTORNADO: 'estornado',
};

export const ROTULO_SITUACAO_PARCELA: Record<SituacaoParcela, string> = {
  PENDENTE: 'a vencer',
  PAGA: 'paga',
  CANCELADA: 'cancelada',
  ATRASADA: 'atrasada',
};

export interface ParcelaPagamento {
  id: string;
  numero: number;
  valor: number;
  valorPago: number;
  vencimento: string;
  situacao: SituacaoParcela;
  quitadaEm: string | null;
}

export interface LancamentoPagamento {
  id: string;
  tipo: 'RECEBIMENTO' | 'ESTORNO';
  parcela: number | null;
  valor: number;
  observacao: string | null;
  registradoPor: string | null;
  registradoEm: string;
}

export interface Pagamento {
  id: string;
  forma: FormaPagamento;
  numeroParcelas: number;
  carne: boolean;
  base: number;
  valorCobrado: number;
  valorTaxa: number;
  valorJuros: number;
  percentualTaxa: number;
  valorFixo: number;
  provedor: string | null;
  modoCalculo: ModoCalculo;
  jurosCarneMensal: number;
  situacao: SituacaoPagamento;
  valorRecebido: number;
  valorEmAberto: number;
  parcelasPagas: number;
  parcelasRestantes: number;
  parcelasAtrasadas: number;
  proximoVencimento: string | null;
  valoresParcelas: number[];
  parcelas: ParcelaPagamento[];
  lancamentos: LancamentoPagamento[];
  registradoPor: string | null;
  registradoEm: string;
  canceladoPor: string | null;
  canceladoEm: string | null;
  motivoCancelamento: string | null;
}

export interface PagamentosOrcamento {
  orcamentoId: string;
  totalOrcamento: number;
  totalComPagamento: number;
  semPagamento: number;
  totalCobrado: number;
  totalRecebido: number;
  totalEmAberto: number;
  pagamentos: Pagamento[];
}

/** Nome do pagamento como na simulação ("Crédito 3x", "Carnê 4x", "Boleto à vista"). */
export function rotuloPagamento(p: Pagamento): string {
  if (p.carne) return `Carnê ${p.numeroParcelas}x`;
  if (p.forma === 'BOLETO') return 'Boleto à vista';
  return rotuloTaxa(p.forma, p.numeroParcelas);
}

/** "2 de 10 pagas — 8 restantes" (só boleto/carnê). */
export function andamentoParcelas(p: Pagamento): string {
  const total = p.parcelas.length;
  const pagas = p.parcelas.filter((x) => x.situacao === 'PAGA').length;
  if (total <= 1) return pagas ? 'paga' : 'em aberto';
  return `${pagas} de ${total} pagas — ${p.parcelasRestantes} restantes`;
}

// --- repasses e relatório (D-131) ---

export type MomentoRepasse = 'IMEDIATO' | 'CONFORME_PAGAMENTO' | 'NA_CONTRATACAO';

export const ROTULO_MOMENTO_REPASSE: Record<MomentoRepasse, string> = {
  IMEDIATO: 'na hora',
  CONFORME_PAGAMENTO: 'conforme o paciente paga',
  NA_CONTRATACAO: 'na contratação',
};

export interface ResumoRepasse {
  profissionalId: string;
  profissionalNome: string | null;
  devido: number;
  liberado: number;
  pago: number;
  /** Negativo = a clínica tem crédito (estorno depois do acerto). */
  aPagar: number;
  aguardando: number;
}

export interface ItemRepasse {
  id: string;
  orcamentoId: string;
  pacienteNome: string | null;
  categoriaNome: string | null;
  descricao: string | null;
  forma: FormaPagamento;
  numeroParcelas: number;
  valorProcedimento: number;
  percentualProfissional: number | null;
  valor: number;
  momento: MomentoRepasse;
  valorLiberado: number;
  valorPago: number;
  situacao: 'ATIVO' | 'CANCELADO';
  criadoEm: string;
}

export interface AcertoRepasse {
  id: string;
  valor: number;
  observacao: string | null;
  registradoPor: string | null;
  registradoEm: string;
}

export interface RepassesDoProfissional {
  resumo: ResumoRepasse;
  repasses: ItemRepasse[];
  acertos: AcertoRepasse[];
}

export interface RelatorioFinanceiro {
  inicio: string;
  fim: string;
  recebido: number;
  estornado: number;
  recebidoLiquido: number;
  taxas: number;
  porForma: { forma: FormaPagamento; recebido: number; estornado: number }[];
  emAberto: number;
  atrasado: number;
  parcelasAtrasadas: number;
  acertosNoPeriodo: number;
  repasses: ResumoRepasse[];
}

/** Pedido de orçamento enviado pelo profissional (D-140): procedimento e descrição vêm do prontuário. */
export interface PedidoOrcamento {
  id: string;
  pacienteId: string;
  profissionalId: string;
  profissionalNome: string;
  enviadoEm: string;
  situacao: 'PENDENTE' | 'ATENDIDO';
  orcamentoId: string | null;
  itens: {
    id: string;
    ordem: number;
    categoriaId: string;
    categoriaNome: string;
    descricao: string;
    valorSugerido: number | null;
  }[];
}
