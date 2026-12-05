import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AcessoClinico,
  AcessoEmergencia,
  AdendoRegistro,
  AssinaturaPaciente,
  LinkAssinatura,
  CamposProntuario,
  ConfiguracaoProntuario,
  NovoRegistro,
  Prontuario,
  RegistroAtendimento,
  SituacaoConferencia,
} from '../models/prontuario.model';
import { AreaAtuacao } from '../models/usuario.model';

/**
 * Prontuário (Fase 4): configuração por área (D-120), registros e adendos (D-121), acesso de emergência (D-122).
 * Permissão e auditoria ficam no backend.
 */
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

  ler(pacienteId: string): Observable<Prontuario> {
    return this.http.get<Prontuario>(`/api/v1/pacientes/${pacienteId}/prontuario`);
  }

  registrar(pacienteId: string, registro: NovoRegistro): Observable<RegistroAtendimento> {
    return this.http.post<RegistroAtendimento>(
      `/api/v1/pacientes/${pacienteId}/prontuario/registros`,
      registro,
    );
  }

  adendo(registroId: string, texto: string): Observable<AdendoRegistro> {
    return this.http.post<AdendoRegistro>(`/api/v1/registros-atendimento/${registroId}/adendos`, {
      texto,
    });
  }

  acessoClinico(pacienteId: string): Observable<AcessoClinico> {
    return this.http.get<AcessoClinico>(`/api/v1/pacientes/${pacienteId}/acesso-clinico`);
  }

  abrirEmergencia(pacienteId: string, justificativa: string): Observable<AcessoEmergencia> {
    return this.http.post<AcessoEmergencia>(`/api/v1/pacientes/${pacienteId}/acesso-emergencia`, {
      justificativa,
    });
  }

  /** Para o MASTER: acessos de emergência dos últimos 90 dias, com motivo, usos e conferência (D-125). */
  acessosEmergencia(): Observable<AcessoEmergencia[]> {
    return this.http.get<AcessoEmergencia[]>('/api/v1/acessos-emergencia');
  }

  conferirAcessoEmergencia(
    id: string,
    situacao: SituacaoConferencia,
    comentario: string | null,
  ): Observable<AcessoEmergencia> {
    return this.http.post<AcessoEmergencia>(`/api/v1/acessos-emergencia/${id}/conferencia`, {
      situacao,
      comentario,
    });
  }

  /** O paciente (ou responsável) assina na hora o registro com procedimentos (D-136). */
  assinarRegistro(
    registroId: string,
    assinatura: {
      metodo: 'DESENHO' | 'NOME_DIGITADO';
      imagem: string | null;
      nomeDigitado: string | null;
    },
    declaracao: boolean,
  ): Observable<AssinaturaPaciente> {
    return this.http.post<AssinaturaPaciente>(
      `/api/v1/registros-atendimento/${registroId}/assinatura-paciente`,
      { assinatura, declaracao },
    );
  }

  /** Link para o paciente assinar depois — só alternativa (D-135, D-137). */
  linkAssinatura(registroId: string, enviarEmail: boolean): Observable<LinkAssinatura> {
    return this.http.post<LinkAssinatura>(
      `/api/v1/registros-atendimento/${registroId}/link-assinatura`,
      {
        enviarEmail,
      },
    );
  }

  /** O profissional envia os procedimentos do registro à recepção, com o valor sugerido (opcional) de cada um (D-140). */
  enviarPedidoOrcamento(registroId: string, valores: (string | null)[]): Observable<unknown> {
    return this.http.post(`/api/v1/registros-atendimento/${registroId}/pedido-orcamento`, {
      valores,
    });
  }
}
