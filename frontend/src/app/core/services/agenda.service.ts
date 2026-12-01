import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Agendamento,
  BloqueioConsultorio,
  CategoriaProcedimento,
  Consultorio,
  DiaSemana,
  ExcecaoAgenda,
  HorarioFixo,
  HorariosProfissional,
  IntervaloDisponivel,
  ItemAgendamento,
  NovoAgendamento,
  PedidoBloqueio,
  Profissional,
  StatusAgendamento,
  TipoExcecao,
} from '../models/agenda.model';
import { AreaAtuacao } from '../models/usuario.model';

/** Agenda: consultórios, categorias, horários dos profissionais e agendamentos. Regras no backend. */
@Injectable({ providedIn: 'root' })
export class AgendaService {
  private readonly http = inject(HttpClient);

  // --- configuração ---

  consultorios(): Observable<Consultorio[]> {
    return this.http.get<Consultorio[]>('/api/v1/consultorios');
  }

  criarConsultorio(nome: string): Observable<Consultorio> {
    return this.http.post<Consultorio>('/api/v1/consultorios', { nome });
  }

  atualizarConsultorio(id: string, nome: string, ativo: boolean): Observable<Consultorio> {
    return this.http.put<Consultorio>(`/api/v1/consultorios/${id}`, { nome, ativo });
  }

  categorias(area?: AreaAtuacao): Observable<CategoriaProcedimento[]> {
    const params = area ? new HttpParams().set('area', area) : undefined;
    return this.http.get<CategoriaProcedimento[]>('/api/v1/categorias-procedimento', { params });
  }

  criarCategoria(
    areaAtuacao: AreaAtuacao,
    nome: string,
    codigo: string | null,
  ): Observable<CategoriaProcedimento> {
    return this.http.post<CategoriaProcedimento>('/api/v1/categorias-procedimento', {
      areaAtuacao,
      nome,
      codigo,
    });
  }

  atualizarCategoria(id: string, nome: string, ativa: boolean): Observable<CategoriaProcedimento> {
    return this.http.put<CategoriaProcedimento>(`/api/v1/categorias-procedimento/${id}`, {
      nome,
      ativa,
    });
  }

  carregarCategoriasOdontologia(): Observable<CategoriaProcedimento[]> {
    return this.http.post<CategoriaProcedimento[]>(
      '/api/v1/categorias-procedimento/exemplos/odontologia',
      null,
    );
  }

  // --- profissionais e horários ---

  profissionais(): Observable<Profissional[]> {
    return this.http.get<Profissional[]>('/api/v1/profissionais');
  }

  horarios(profissionalId: string): Observable<HorariosProfissional> {
    return this.http.get<HorariosProfissional>(`/api/v1/profissionais/${profissionalId}/horarios`);
  }

  criarHorarioFixo(
    profissionalId: string,
    horario: {
      consultorioId: string;
      diaSemana: DiaSemana;
      horaInicio: string;
      horaFim: string;
      vigenciaInicio: string;
      vigenciaFim: string | null;
    },
  ): Observable<HorarioFixo> {
    return this.http.post<HorarioFixo>(
      `/api/v1/profissionais/${profissionalId}/horarios-fixos`,
      horario,
    );
  }

  encerrarHorarioFixo(
    profissionalId: string,
    horarioId: string,
    ultimoDia: string,
  ): Observable<void> {
    return this.http.post<void>(
      `/api/v1/profissionais/${profissionalId}/horarios-fixos/${horarioId}/encerrar`,
      { ultimoDia },
    );
  }

  criarExcecao(
    profissionalId: string,
    excecao: {
      tipo: TipoExcecao;
      consultorioId: string | null;
      inicio: string;
      fim: string;
      motivo: string | null;
    },
  ): Observable<ExcecaoAgenda> {
    return this.http.post<ExcecaoAgenda>(
      `/api/v1/profissionais/${profissionalId}/excecoes`,
      excecao,
    );
  }

  cancelarExcecao(profissionalId: string, excecaoId: string): Observable<void> {
    return this.http.post<void>(
      `/api/v1/profissionais/${profissionalId}/excecoes/${excecaoId}/cancelar`,
      null,
    );
  }

  // --- bloqueios de consultório (D-113) ---

  bloqueiosConsultorio(de: string, ate: string): Observable<BloqueioConsultorio[]> {
    return this.http.get<BloqueioConsultorio[]>('/api/v1/bloqueios-consultorio', {
      params: new HttpParams().set('de', de).set('ate', ate),
    });
  }

  bloquearConsultorio(bloqueio: {
    consultorioId: string;
    inicio: string;
    fim: string;
    motivo: string;
  }): Observable<BloqueioConsultorio> {
    return this.http.post<BloqueioConsultorio>('/api/v1/bloqueios-consultorio', bloqueio);
  }

  cancelarBloqueioConsultorio(id: string): Observable<void> {
    return this.http.post<void>(`/api/v1/bloqueios-consultorio/${id}/cancelar`, null);
  }

  // --- pedidos de bloqueio (D-113) ---

  pedidosBloqueio(profissionalId: string): Observable<PedidoBloqueio[]> {
    return this.http.get<PedidoBloqueio[]>(
      `/api/v1/profissionais/${profissionalId}/pedidos-bloqueio`,
    );
  }

  pedirBloqueio(
    profissionalId: string,
    pedido: { consultorioId: string | null; inicio: string; fim: string; motivo: string },
  ): Observable<PedidoBloqueio> {
    return this.http.post<PedidoBloqueio>(
      `/api/v1/profissionais/${profissionalId}/pedidos-bloqueio`,
      pedido,
    );
  }

  aprovarPedidoBloqueio(id: string): Observable<PedidoBloqueio> {
    return this.http.post<PedidoBloqueio>(`/api/v1/pedidos-bloqueio/${id}/aprovar`, {});
  }

  recusarPedidoBloqueio(id: string, motivo: string | null): Observable<PedidoBloqueio> {
    return this.http.post<PedidoBloqueio>(`/api/v1/pedidos-bloqueio/${id}/recusar`, { motivo });
  }

  cancelarPedidoBloqueio(id: string): Observable<PedidoBloqueio> {
    return this.http.post<PedidoBloqueio>(`/api/v1/pedidos-bloqueio/${id}/cancelar`, {});
  }

  disponibilidade(
    profissionalId: string,
    de: string,
    ate: string,
  ): Observable<IntervaloDisponivel[]> {
    return this.http.get<IntervaloDisponivel[]>(
      `/api/v1/profissionais/${profissionalId}/disponibilidade`,
      {
        params: new HttpParams().set('de', de).set('ate', ate),
      },
    );
  }

  // --- agendamentos ---

  agendamentos(de: string, ate: string, profissionalId?: string): Observable<Agendamento[]> {
    let params = new HttpParams().set('de', de).set('ate', ate);
    if (profissionalId) {
      params = params.set('profissionalId', profissionalId);
    }
    return this.http.get<Agendamento[]>('/api/v1/agendamentos', { params });
  }

  agendamento(id: string): Observable<Agendamento> {
    return this.http.get<Agendamento>(`/api/v1/agendamentos/${id}`);
  }

  marcar(agendamento: NovoAgendamento): Observable<Agendamento> {
    return this.http.post<Agendamento>('/api/v1/agendamentos', agendamento);
  }

  alterarItens(
    id: string,
    itens: ItemAgendamento[],
    observacao: string | null,
  ): Observable<Agendamento> {
    return this.http.put<Agendamento>(`/api/v1/agendamentos/${id}/itens`, { itens, observacao });
  }

  mudarStatus(id: string, status: StatusAgendamento): Observable<Agendamento> {
    return this.http.post<Agendamento>(`/api/v1/agendamentos/${id}/status`, { status });
  }

  cancelar(id: string, motivo: string): Observable<Agendamento> {
    return this.http.post<Agendamento>(`/api/v1/agendamentos/${id}/cancelar`, { motivo });
  }

  /** O profissional da consulta confirma que viu o aviso de chegada (D-111). */
  avisoChegadaCiente(id: string): Observable<Agendamento> {
    return this.http.post<Agendamento>(`/api/v1/agendamentos/${id}/aviso-chegada/ciente`, null);
  }

  /** Remarcar; profissional e consultório ausentes (ou nulos) = os mesmos da consulta. */
  remarcar(
    id: string,
    pedido: {
      inicio: string;
      duracaoMinutos: number | null;
      motivo: string;
      profissionalId?: string | null;
      consultorioId?: string | null;
    },
  ): Observable<Agendamento> {
    return this.http.post<Agendamento>(`/api/v1/agendamentos/${id}/remarcar`, pedido);
  }
}
