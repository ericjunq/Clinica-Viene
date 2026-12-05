import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AssinaturaPaciente, ProcedimentoRegistro } from '../models/prontuario.model';

/** O que o paciente vê antes de assinar pelo link: só os procedimentos (D-137). */
export interface ResumoAssinatura {
  pacienteNome: string;
  profissionalNome: string;
  atendidoEm: string;
  procedimentos: ProcedimentoRegistro[];
  signatario: string;
  papel: string;
  declaracao: string;
}

/** Link para o paciente assinar o registro de procedimento depois (/api/v1/publico/assinaturas-procedimento — D-137). */
@Injectable({ providedIn: 'root' })
export class AssinaturaPublicaService {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/v1/publico/assinaturas-procedimento';

  resumo(token: string, cpf: string): Observable<ResumoAssinatura> {
    return this.http.post<ResumoAssinatura>(
      `${this.base}/resumo`,
      { cpf },
      { headers: this.cabecalho(token) },
    );
  }

  assinar(
    token: string,
    cpf: string,
    assinatura: {
      metodo: 'DESENHO' | 'NOME_DIGITADO';
      imagem: string | null;
      nomeDigitado: string | null;
    },
  ): Observable<AssinaturaPaciente> {
    return this.http.post<AssinaturaPaciente>(
      `${this.base}/assinar`,
      { cpf, assinatura, declaracao: true },
      { headers: this.cabecalho(token) },
    );
  }

  private cabecalho(token: string): HttpHeaders {
    return new HttpHeaders({ 'X-Assinatura-Procedimento': token });
  }
}
