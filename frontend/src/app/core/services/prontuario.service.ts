import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { CamposProntuario, ConfiguracaoProntuario } from '../models/prontuario.model';
import { AreaAtuacao } from '../models/usuario.model';

/** Prontuário (Fase 4): configuração por área (D-120). */
@Injectable({ providedIn: 'root' })
export class ProntuarioService {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/v1/configuracoes-prontuario';

  configuracoes(): Observable<ConfiguracaoProntuario[]> {
    return this.http.get<ConfiguracaoProntuario[]>(this.base);
  }

  configuracaoDaArea(area: AreaAtuacao): Observable<ConfiguracaoProntuario> {
    return this.http.get<ConfiguracaoProntuario>(`${this.base}/${area}`);
  }

  salvarConfiguracao(
    area: AreaAtuacao,
    campos: CamposProntuario,
  ): Observable<ConfiguracaoProntuario> {
    return this.http.put<ConfiguracaoProntuario>(`${this.base}/${area}`, campos);
  }

  exemplosConfiguracao(): Observable<Partial<Record<AreaAtuacao, CamposProntuario>>> {
    return this.http.get<Partial<Record<AreaAtuacao, CamposProntuario>>>(`${this.base}/exemplos`);
  }
}
