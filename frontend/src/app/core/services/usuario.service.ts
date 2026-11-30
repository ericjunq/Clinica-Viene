import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AtualizacaoUsuario,
  NovaSolicitacaoMaster,
  NovoUsuario,
  Perfil,
  RegistroProfissional,
  SolicitacaoMaster,
  StatusUsuario,
  Usuario,
} from '../models/usuario.model';

/** Gestão de usuários: /api/v1/usuarios. As regras de quem pode o quê ficam no backend. */
@Injectable({ providedIn: 'root' })
export class UsuarioService {
  private readonly http = inject(HttpClient);
  private readonly api = '/api/v1/usuarios';

  listar(): Observable<Usuario[]> {
    return this.http.get<Usuario[]>(this.api);
  }

  criar(usuario: NovoUsuario): Observable<Usuario> {
    return this.http.post<Usuario>(this.api, usuario);
  }

  /** Nome, e-mail, telefone e registro profissional (CPF não muda — D-086). */
  atualizar(id: string, dados: AtualizacaoUsuario): Observable<Usuario> {
    return this.http.put<Usuario>(`${this.api}/${id}`, dados);
  }

  /** Muda o perfil; o usuário precisa entrar de novo (D-086). */
  alterarPerfil(id: string, perfil: Perfil, registro: RegistroProfissional): Observable<Usuario> {
    return this.http.patch<Usuario>(`${this.api}/${id}/perfil`, { perfil, ...registro });
  }

  alterarStatus(id: string, status: StatusUsuario): Observable<Usuario> {
    return this.http.patch<Usuario>(`${this.api}/${id}/status`, { status });
  }

  // --- solicitações de novo MASTER (D-114): o MASTER pede, o DEV atende ou recusa ---

  solicitacoesMaster(): Observable<SolicitacaoMaster[]> {
    return this.http.get<SolicitacaoMaster[]>('/api/v1/solicitacoes-master');
  }

  solicitarMaster(pedido: NovaSolicitacaoMaster): Observable<SolicitacaoMaster> {
    return this.http.post<SolicitacaoMaster>('/api/v1/solicitacoes-master', pedido);
  }

  /** O MASTER pede ao DEV a promoção de um ADMIN a MASTER (D-117). */
  solicitarPromocaoMaster(usuarioId: string, justificativa: string): Observable<SolicitacaoMaster> {
    return this.http.post<SolicitacaoMaster>('/api/v1/solicitacoes-master/promocao', {
      usuarioId,
      justificativa,
    });
  }

  /** O DEV cria o MASTER pedido (com a senha provisória) ou aprova a promoção (sem senha). */
  atenderSolicitacaoMaster(
    id: string,
    senhaProvisoria: string | null,
  ): Observable<SolicitacaoMaster> {
    return this.http.post<SolicitacaoMaster>(`/api/v1/solicitacoes-master/${id}/atender`, {
      senhaProvisoria,
    });
  }

  recusarSolicitacaoMaster(id: string, motivo: string | null): Observable<SolicitacaoMaster> {
    return this.http.post<SolicitacaoMaster>(`/api/v1/solicitacoes-master/${id}/recusar`, {
      motivo,
    });
  }

  cancelarSolicitacaoMaster(id: string): Observable<SolicitacaoMaster> {
    return this.http.post<SolicitacaoMaster>(`/api/v1/solicitacoes-master/${id}/cancelar`, null);
  }
}
