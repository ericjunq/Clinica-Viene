import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  ConfiguracaoFinanceira,
  FormaPagamento,
  ModoCalculo,
  MomentoRepasseCarne,
  Repasse,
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
  }): Observable<ConfiguracaoFinanceira> {
    return this.http.put<ConfiguracaoFinanceira>(`${this.config}/geral`, geral);
  }

  carregarExemplo(): Observable<{ taxas: number; repasses: number; configuracaoGeral: boolean }> {
    return this.http.post<{ taxas: number; repasses: number; configuracaoGeral: boolean }>(
      `${this.config}/exemplos`,
      null,
    );
  }
}
