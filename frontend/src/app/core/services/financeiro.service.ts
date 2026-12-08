import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  ConfiguracaoFinanceira,
  FormaPagamento,
  ModoCalculo,
  MomentoRepasseCarne,
  NovoItemOrcamento,
  Orcamento,
  PagamentosOrcamento,
  PedidoOrcamento,
  RelatorioFinanceiro,
  RepassesDoProfissional,
  ResumoRepasse,
  Repasse,
  SimulacaoPagamento,
  Taxa,
} from '../models/financeiro.model';

/** Financeiro (D-126). As regras (quem configura, vigência sem retroagir) ficam no backend. */
@Injectable({ providedIn: 'root' })
export class FinanceiroService {
  private readonly http = inject(HttpClient);
  private readonly config = '/api/v1/financeiro/configuracao';

  taxas(): Observable<Taxa[]> {
    return this.http.get<Taxa[]>(`${this.config}/taxas`);
  }

  criarTaxa(taxa: {
    forma: FormaPagamento;
    parcelas: number;
    percentual: number;
    valorFixo: number | null;
    provedor: string | null;
    vigenciaInicio: string;
  }): Observable<Taxa> {
    return this.http.post<Taxa>(`${this.config}/taxas`, taxa);
  }

  repasses(): Observable<Repasse[]> {
    return this.http.get<Repasse[]>(`${this.config}/repasses`);
  }

  criarRepasse(
    categoriaId: string,
    percentualProfissional: number,
    vigenciaInicio: string,
  ): Observable<Repasse> {
    return this.http.post<Repasse>(`${this.config}/repasses`, {
      categoriaId,
      percentualProfissional,
      vigenciaInicio,
    });
  }

  geral(): Observable<ConfiguracaoFinanceira> {
    return this.http.get<ConfiguracaoFinanceira>(`${this.config}/geral`);
  }

  salvarGeral(geral: {
    limiteDescontoPercentual: number;
    modoCalculo: ModoCalculo;
    momentoRepasseCarne: MomentoRepasseCarne;
    jurosCarneMensal: number;
    adminPodeEstornar: boolean;
  }): Observable<ConfiguracaoFinanceira> {
    return this.http.put<ConfiguracaoFinanceira>(`${this.config}/geral`, geral);
  }

  carregarExemplo(): Observable<{ taxas: number; repasses: number; configuracaoGeral: boolean }> {
    return this.http.post<{ taxas: number; repasses: number; configuracaoGeral: boolean }>(
      `${this.config}/exemplos`,
      null,
    );
  }

  // --- orçamentos (D-128) ---

  orcamentosDoPaciente(pacienteId: string): Observable<Orcamento[]> {
    return this.http.get<Orcamento[]>(`/api/v1/pacientes/${pacienteId}/orcamentos`);
  }

  criarOrcamento(pacienteId: string, observacao: string | null): Observable<Orcamento> {
    return this.http.post<Orcamento>('/api/v1/orcamentos', { pacienteId, observacao });
  }

  adicionarItem(orcamentoId: string, item: NovoItemOrcamento): Observable<Orcamento> {
    return this.http.post<Orcamento>(`/api/v1/orcamentos/${orcamentoId}/itens`, item);
  }

  alterarItem(orcamentoId: string, itemId: string, item: NovoItemOrcamento): Observable<Orcamento> {
    return this.http.put<Orcamento>(`/api/v1/orcamentos/${orcamentoId}/itens/${itemId}`, item);
  }

  removerItem(orcamentoId: string, itemId: string): Observable<Orcamento> {
    return this.http.delete<Orcamento>(`/api/v1/orcamentos/${orcamentoId}/itens/${itemId}`);
  }

  /** MASTER: aprova ou recusa um desconto acima do limite. */
  decidirDesconto(
    orcamentoId: string,
    itemId: string,
    aprovar: boolean,
    resposta: string | null,
  ): Observable<Orcamento> {
    return this.http.post<Orcamento>(
      `/api/v1/orcamentos/${orcamentoId}/itens/${itemId}/desconto/${aprovar ? 'aprovar' : 'recusar'}`,
      { resposta },
    );
  }

  fecharOrcamento(orcamentoId: string): Observable<Orcamento> {
    return this.http.post<Orcamento>(`/api/v1/orcamentos/${orcamentoId}/fechar`, null);
  }

  cancelarOrcamento(orcamentoId: string, motivo: string): Observable<Orcamento> {
    return this.http.post<Orcamento>(`/api/v1/orcamentos/${orcamentoId}/cancelar`, { motivo });
  }

  descontosAguardando(): Observable<Orcamento[]> {
    return this.http.get<Orcamento[]>('/api/v1/orcamentos/descontos-aguardando');
  }

  // --- simulação de pagamento (D-129) ---

  /** Total, taxa e parcelas de cada forma com taxa vigente, para o total do orçamento. */
  simularOrcamento(orcamentoId: string): Observable<SimulacaoPagamento> {
    return this.http.get<SimulacaoPagamento>(`/api/v1/orcamentos/${orcamentoId}/simulacao`);
  }

  /** Calculadora avulsa: simula um valor qualquer. */
  simular(valor: number): Observable<SimulacaoPagamento> {
    return this.http.get<SimulacaoPagamento>('/api/v1/financeiro/simulacao', {
      params: { valor: valor.toFixed(2) },
    });
  }

  // --- pagamentos (D-130) ---

  pagamentos(orcamentoId: string): Observable<PagamentosOrcamento> {
    return this.http.get<PagamentosOrcamento>(`/api/v1/orcamentos/${orcamentoId}/pagamentos`);
  }

  registrarPagamento(
    orcamentoId: string,
    pagamento: {
      forma: FormaPagamento;
      numeroParcelas: number;
      valor: number;
      primeiroVencimento: string | null;
    },
  ): Observable<PagamentosOrcamento> {
    return this.http.post<PagamentosOrcamento>(
      `/api/v1/orcamentos/${orcamentoId}/pagamentos`,
      pagamento,
    );
  }

  /** Boleto/carnê: valor maior que a parcela adianta (abate as últimas). */
  receber(
    pagamentoId: string,
    valor: number,
    observacao: string | null,
  ): Observable<PagamentosOrcamento> {
    return this.http.post<PagamentosOrcamento>(`/api/v1/pagamentos/${pagamentoId}/recebimentos`, {
      valor,
      observacao,
    });
  }

  /** Cancela (nada recebido) ou estorna (já recebido — só o MASTER). */
  cancelarPagamento(pagamentoId: string, motivo: string): Observable<PagamentosOrcamento> {
    return this.http.post<PagamentosOrcamento>(`/api/v1/pagamentos/${pagamentoId}/cancelar`, {
      motivo,
    });
  }

  // --- repasses e relatório (D-131, só o MASTER) ---

  repassesPorProfissional(): Observable<ResumoRepasse[]> {
    return this.http.get<ResumoRepasse[]>('/api/v1/financeiro/repasses');
  }

  repassesDoProfissional(profissionalId: string): Observable<RepassesDoProfissional> {
    return this.http.get<RepassesDoProfissional>(`/api/v1/financeiro/repasses/${profissionalId}`);
  }

  /** Paga ao profissional tudo o que está liberado. */
  acertarRepasse(
    profissionalId: string,
    observacao: string | null,
  ): Observable<RepassesDoProfissional> {
    return this.http.post<RepassesDoProfissional>(
      `/api/v1/financeiro/repasses/${profissionalId}/acertos`,
      { observacao },
    );
  }

  relatorio(inicio: string, fim: string): Observable<RelatorioFinanceiro> {
    return this.http.get<RelatorioFinanceiro>('/api/v1/financeiro/relatorio', {
      params: { inicio, fim },
    });
  }

  /** O relatório em planilha CSV (D-142). */
  planilhaRelatorio(inicio: string, fim: string): Observable<Blob> {
    return this.http.get('/api/v1/financeiro/relatorio/planilha', {
      params: { inicio, fim },
      responseType: 'blob',
    });
  }

  /** Os próprios repasses do profissional (D-142). */
  meusRepasses(): Observable<RepassesDoProfissional> {
    return this.http.get<RepassesDoProfissional>('/api/v1/financeiro/meus-repasses');
  }

  /** Recibo do acerto em PDF: MASTER ou o profissional que recebeu (D-142). */
  reciboAcerto(acertoId: string): Observable<Blob> {
    return this.http.get(`/api/v1/financeiro/acertos/${acertoId}/recibo`, {
      responseType: 'blob',
    });
  }

  /** Pedidos de orçamento dos profissionais esperando a recepção (D-140). */
  pedidosOrcamento(pacienteId: string): Observable<PedidoOrcamento[]> {
    return this.http.get<PedidoOrcamento[]>(`/api/v1/pacientes/${pacienteId}/pedidos-orcamento`);
  }

  /** Cria o orçamento com os itens do pedido e os valores finais (na ordem dos itens). */
  atenderPedidoOrcamento(pedidoId: string, valores: string[]): Observable<Orcamento> {
    return this.http.post<Orcamento>(`/api/v1/pedidos-orcamento/${pedidoId}/orcamento`, {
      valores,
    });
  }
}
