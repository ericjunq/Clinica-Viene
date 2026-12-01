import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Vinculo } from '../models/vinculo.model';

/** Vínculos profissional↔paciente (D-118). Regras e permissões no backend. */
@Injectable({ providedIn: 'root' })
export class VinculoService {
  private readonly http = inject(HttpClient);

  listar(pacienteId: string): Observable<Vinculo[]> {
    return this.http.get<Vinculo[]>(`/api/v1/pacientes/${pacienteId}/vinculos`);
  }

  criar(pacienteId: string, profissionalId: string, motivo: string): Observable<Vinculo> {
    return this.http.post<Vinculo>(`/api/v1/pacientes/${pacienteId}/vinculos`, {
      profissionalId,
      motivo,
    });
  }

  encerrar(id: string, motivo: string): Observable<Vinculo> {
    return this.http.post<Vinculo>(`/api/v1/vinculos/${id}/encerrar`, { motivo });
  }

  transferir(id: string, profissionalId: string, motivo: string): Observable<Vinculo> {
    return this.http.post<Vinculo>(`/api/v1/vinculos/${id}/transferir`, { profissionalId, motivo });
  }
}
