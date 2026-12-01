import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { FichaSaude, FichaSaudeResumo } from '../models/ficha-saude.model';

/** Ficha de saúde para o profissional vinculado (D-088, D-118). Permissão e auditoria no backend. */
@Injectable({ providedIn: 'root' })
export class FichaSaudeService {
  private readonly http = inject(HttpClient);

  listar(pacienteId: string): Observable<FichaSaudeResumo[]> {
    return this.http.get<FichaSaudeResumo[]>(`/api/v1/pacientes/${pacienteId}/fichas-saude`);
  }

  ler(id: string): Observable<FichaSaude> {
    return this.http.get<FichaSaude>(`/api/v1/fichas-saude/${id}`);
  }

  pdf(id: string): Observable<Blob> {
    return this.http.get(`/api/v1/fichas-saude/${id}/pdf`, { responseType: 'blob' });
  }

  /** "Revisei a ficha de saúde com o paciente." */
  revisar(id: string, agendamentoId: string | null): Observable<FichaSaudeResumo> {
    return this.http.post<FichaSaudeResumo>(`/api/v1/fichas-saude/${id}/revisoes`, {
      agendamentoId,
    });
  }
}
