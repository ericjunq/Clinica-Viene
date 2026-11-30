import { Injectable, inject } from '@angular/core';
import { Subscription } from 'rxjs';
import {
  dataNaClinica,
  formatarHora,
  hojeNaClinica,
  minutosNoDia,
} from '../../pages/agenda/calendario';
import { Agendamento } from '../models/agenda.model';
import { consultasParaLembrar } from '../models/consultas-do-dia';
import { AgendaService } from './agenda.service';
import { AuthService } from './auth.service';
import { AvisosService } from './avisos.service';
import { PainelAvisosService } from './painel-avisos.service';

/** De quanto em quanto tempo confere se chegou a hora de alguma consulta. */
const INTERVALO_MS = 30_000;
/** O lembrete some sozinho depois de 2 min (a consulta continua no painel da tela inicial). */
const DURACAO_LEMBRETE_MS = 120_000;

export function textoDoLembrete(a: Agendamento): string {
  const hora = formatarHora(minutosNoDia(a.inicio, dataNaClinica(a.inicio)));
  return `${hora} — ${a.paciente.nomeCompleto} com ${a.profissional.nome} (${a.consultorio.nome}). O paciente já chegou?`;
}

/**
 * Lembrete da recepção (D-112): quando chega o horário de uma consulta ainda sem chegada registrada, mostra no painel
 * de avisos "o paciente já chegou?" com o botão "Avisar {profissional}" (faz o check-in e o profissional recebe o
 * aviso — D-108). Cada consulta é lembrada uma vez, num cartão próprio (vários ao mesmo tempo, sem um apagar o
 * outro); o cartão some se a chegada for registrada por outro caminho. A lista do dia se atualiza com a agenda.
 */
@Injectable({ providedIn: 'root' })
export class LembreteConsultasService {
  private readonly agenda = inject(AgendaService);
  private readonly auth = inject(AuthService);
  private readonly avisos = inject(AvisosService);
  private readonly painel = inject(PainelAvisosService);

  private dia = '';
  private lista: Agendamento[] = [];
  private readonly lembradas = new Set<string>();
  /** Consulta → cartão aberto no painel. */
  private readonly abertos = new Map<string, string>();
  private relogio: ReturnType<typeof setInterval> | null = null;
  private inscricao: Subscription | null = null;

  /** Só para quem faz o check-in: recepção (ADMIN) e MASTER. */
  iniciar(): void {
    const perfil = this.auth.usuario()?.perfil;
    if (this.relogio || (perfil !== 'ADMIN' && perfil !== 'MASTER')) return;
    this.dia = hojeNaClinica();
    this.carregar();
    this.inscricao = this.avisos.agendaAlterada.subscribe(
      (dia) => dia === this.dia && this.carregar(),
    );
    this.relogio = setInterval(() => this.verificar(), INTERVALO_MS);
  }

  parar(): void {
    if (this.relogio) clearInterval(this.relogio);
    this.relogio = null;
    this.inscricao?.unsubscribe();
    this.inscricao = null;
    this.lista = [];
    this.abertos.forEach((aviso) => this.painel.fechar(aviso));
    this.abertos.clear();
    this.lembradas.clear();
  }

  /** Confere a hora: mudou o dia → recarrega; consultas que começaram → viram um lembrete no painel. */
  verificar(agora: Date = new Date()): void {
    const hoje = hojeNaClinica(agora);
    if (hoje !== this.dia) {
      this.dia = hoje;
      this.lembradas.clear();
      this.carregar();
      return;
    }
    // fecha os cartões de consultas que já tiveram chegada (ou foram canceladas) por outro caminho
    this.abertos.forEach((aviso, id) => {
      if (!this.aindaEmAberto(id)) {
        this.painel.fechar(aviso);
        this.abertos.delete(id);
      }
    });
    consultasParaLembrar(this.lista, agora, this.lembradas).forEach((a) => {
      this.lembradas.add(a.id);
      this.mostrar(a);
    });
  }

  private carregar(): void {
    this.agenda.agendamentos(this.dia, this.dia).subscribe({
      next: (lista) => {
        this.lista = lista;
        this.verificar();
      },
      // sem conexão: tenta de novo na próxima mudança da agenda ou do dia
      error: () => undefined,
    });
  }

  private mostrar(a: Agendamento): void {
    const aviso = this.painel.mostrar(
      {
        tipo: 'lembrete',
        texto: textoDoLembrete(a),
        acoes: [
          {
            rotulo: `Avisar ${a.profissional.nome}`,
            principal: true,
            executar: () => this.avisar(a),
          },
          { rotulo: 'Fechar' },
        ],
      },
      DURACAO_LEMBRETE_MS,
    );
    this.abertos.set(a.id, aviso);
  }

  private avisar(a: Agendamento): void {
    this.abertos.delete(a.id);
    this.agenda.mudarStatus(a.id, 'PACIENTE_CHEGOU').subscribe({
      next: () => this.avisos.agendaAlterada.next(this.dia),
      error: () =>
        this.painel.mostrar(
          {
            tipo: 'info',
            texto: 'Não foi possível avisar. Use a tela inicial ou a agenda.',
            acoes: [{ rotulo: 'OK' }],
          },
          8_000,
        ),
    });
  }

  private aindaEmAberto(id: string): boolean {
    const a = this.lista.find((x) => x.id === id);
    return !!a && (a.status === 'AGENDADO' || a.status === 'CONFIRMADO');
  }
}
