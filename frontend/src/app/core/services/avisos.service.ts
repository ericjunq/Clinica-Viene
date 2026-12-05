import { Injectable, inject } from '@angular/core';
import { Router } from '@angular/router';
import { Client } from '@stomp/stompjs';
import { Subject } from 'rxjs';
import { AgendaService } from './agenda.service';
import { AuthService } from './auth.service';
import { PainelAvisosService } from './painel-avisos.service';

/** Aviso pessoal: o paciente da consulta chegou (D-023). */
export interface AvisoChegada {
  tipo: 'PACIENTE_CHEGOU';
  agendamentoId: string;
  pacienteNome: string;
  consultorioNome: string;
  inicio: string;
  chegadaEm: string;
}

/** Aviso pessoal sobre os horários (D-113): bloqueio feito por outra pessoa, pedido de bloqueio, resposta. */
export interface AvisoHorarios {
  tipo:
    | 'HORARIO_BLOQUEADO'
    | 'BLOQUEIO_DESFEITO'
    | 'PEDIDO_BLOQUEIO'
    | 'PEDIDO_BLOQUEIO_RESPONDIDO'
    | 'PEDIDO_BLOQUEIO_CANCELADO'
    | 'SOLICITACAO_MASTER'
    | 'SOLICITACAO_MASTER_RESPONDIDA'
    | 'ACESSO_EMERGENCIA'
    | 'ACESSO_EMERGENCIA_PACIENTE'
    | 'PEDIDO_ORCAMENTO';
  referenciaId: string;
  texto: string;
}

/** Endereço do WebSocket na mesma origem do app (o nginx/proxy encaminha /api ao backend). */
export function enderecoWebSocket(
  local: Pick<Location, 'protocol' | 'host'> = window.location,
): string {
  return `${local.protocol === 'https:' ? 'wss' : 'ws'}://${local.host}/api/v1/ws`;
}

export function textoDoAviso(aviso: AvisoChegada): string {
  const hora = new Date(aviso.inicio).toLocaleTimeString('pt-BR', {
    hour: '2-digit',
    minute: '2-digit',
    timeZone: 'America/Bahia',
  });
  return `Paciente chegou: ${aviso.pacienteNome} — ${aviso.consultorioNome} (consulta das ${hora})`;
}

/**
 * Avisos em tempo real (STOMP sobre WebSocket — D-108). Conecta ao entrar na área logada com o token de acesso
 * atual (a cada reconexão pega o token renovado) e desconecta ao sair.
 */
@Injectable({ providedIn: 'root' })
export class AvisosService {
  private readonly auth = inject(AuthService);
  private readonly painel = inject(PainelAvisosService);
  private readonly agenda = inject(AgendaService);
  private readonly router = inject(Router);
  private cliente: Client | null = null;

  /** Data (aaaa-mm-dd) de um dia da agenda que mudou: as telas abertas recarregam. */
  readonly agendaAlterada = new Subject<string>();

  /** Um desconto foi pedido ou decidido (D-128): as telas do financeiro recarregam. */
  readonly descontosAlterados = new Subject<void>();

  /** Horários ou pedidos de bloqueio mudaram (D-113): a tela de horários recarrega. */
  readonly horariosAlterados = new Subject<void>();

  conectar(): void {
    const perfil = this.auth.usuario()?.perfil;
    if (this.cliente || !perfil) return;
    const usaAgenda = perfil === 'ADMIN' || perfil === 'MASTER' || perfil === 'PROFISSIONAL';
    const cliente = new Client({
      brokerURL: enderecoWebSocket(),
      reconnectDelay: 5000,
      heartbeatIncoming: 20000,
      heartbeatOutgoing: 20000,
      beforeConnect: async (c) => {
        c.connectHeaders = { Authorization: `Bearer ${this.auth.token() ?? ''}` };
      },
      onConnect: () => {
        cliente.subscribe('/user/queue/avisos', (m) =>
          this.mostrar(JSON.parse(m.body) as AvisoChegada | AvisoHorarios),
        );
        if (usaAgenda) {
          cliente.subscribe('/topic/agenda', (m) =>
            this.agendaAlterada.next((JSON.parse(m.body) as { dia: string }).dia),
          );
        }
      },
    });
    cliente.activate();
    this.cliente = cliente;
  }

  desconectar(): void {
    void this.cliente?.deactivate();
    this.cliente = null;
    this.painel.limpar();
  }

  /** Mostra o aviso até "Ciente"; ao clicar, registra no sistema que o profissional viu (D-111). */
  private mostrar(aviso: AvisoChegada | AvisoHorarios): void {
    if (aviso.tipo !== 'PACIENTE_CHEGOU') {
      this.mostrarHorarios(aviso);
      return;
    }
    this.tocarSom();
    // fica no painel até "Ciente" (outros avisos não o apagam); ao clicar, registra no sistema que o profissional viu
    // (D-111). Se o registro falhar (sem conexão), o aviso já fechou e só fica sem a confirmação.
    this.painel.mostrar({
      tipo: 'chegada',
      texto: textoDoAviso(aviso),
      acoes: [
        {
          rotulo: 'Ciente',
          principal: true,
          executar: () =>
            this.agenda
              .avisoChegadaCiente(aviso.agendamentoId)
              .subscribe({ error: () => undefined }),
        },
      ],
    });
  }

  /**
   * Pedido de bloqueio leva à tela de horários, pedido de novo MASTER (para o DEV) a Usuários e acesso de emergência
   * ao prontuário (para o MASTER, D-122) a Configurações ("Ver"); os demais só
   * informam. Sem som: não é urgente como a chegada. Some sozinho em 15 s.
   */
  private mostrarHorarios(aviso: AvisoHorarios): void {
    this.horariosAlterados.next();
    const destino =
      aviso.tipo === 'PEDIDO_BLOQUEIO'
        ? '/agenda/horarios'
        : aviso.tipo === 'SOLICITACAO_MASTER'
          ? '/usuarios'
          : aviso.tipo === 'ACESSO_EMERGENCIA'
            ? '/configuracoes'
            : aviso.tipo === 'PEDIDO_ORCAMENTO'
              ? `/pacientes/${aviso.referenciaId}`
              : null;
    this.painel.mostrar(
      {
        tipo: 'info',
        texto: aviso.texto,
        acoes: destino
          ? [
              {
                rotulo: 'Ver',
                principal: true,
                executar: () => void this.router.navigate([destino]),
              },
              { rotulo: 'OK' },
            ]
          : [{ rotulo: 'OK' }],
      },
      15_000,
    );
  }

  /** Dois toques curtos (Web Audio, sem arquivo de som). Navegadores podem bloquear antes da 1ª interação. */
  private tocarSom(): void {
    try {
      const contexto = new AudioContext();
      [0, 0.25].forEach((atraso) => {
        const osc = contexto.createOscillator();
        const ganho = contexto.createGain();
        osc.frequency.value = 880;
        ganho.gain.value = 0.15;
        osc.connect(ganho).connect(contexto.destination);
        osc.start(contexto.currentTime + atraso);
        osc.stop(contexto.currentTime + atraso + 0.15);
      });
    } catch {
      // sem áudio disponível: o aviso visual basta
    }
  }
}
