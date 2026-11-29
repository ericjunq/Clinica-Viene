import { Injectable, inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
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

/** De quanto em quanto tempo confere se chegou a hora de alguma consulta. */
const INTERVALO_MS = 30_000;
/** O lembrete some sozinho depois de 2 min (a consulta continua no painel da tela inicial). */
const DURACAO_LEMBRETE_MS = 120_000;

export function textoDoLembrete(a: Agendamento): string {
  const hora = formatarHora(minutosNoDia(a.inicio, dataNaClinica(a.inicio)));
  return `${hora} — ${a.paciente.nomeCompleto} com ${a.profissional.nome} (${a.consultorio.nome}). O paciente já chegou?`;
}

/**
 * Lembrete da recepção (D-112): quando chega o horário de uma consulta ainda sem chegada registrada, mostra
 * "o paciente já chegou?" com o botão "Avisar {profissional}" (faz o check-in e o profissional recebe o aviso —
 * D-108). Cada consulta é lembrada uma vez; a lista do dia se atualiza com as mudanças da agenda.
 */
@Injectable({ providedIn: 'root' })
export class LembreteConsultasService {
  private readonly agenda = inject(AgendaService);
  private readonly auth = inject(AuthService);
  private readonly avisos = inject(AvisosService);
  private readonly tela = inject(MatSnackBar);

  private dia = '';
  private lista: Agendamento[] = [];
  private readonly lembradas = new Set<string>();
  private readonly fila: Agendamento[] = [];
  private mostrando = false;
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
    this.fila.length = 0;
    this.lembradas.clear();
  }

  /** Confere a hora: mudou o dia → recarrega; consultas que começaram → entram na fila de lembretes. */
  verificar(agora: Date = new Date()): void {
    const hoje = hojeNaClinica(agora);
    if (hoje !== this.dia) {
      this.dia = hoje;
      this.lembradas.clear();
      this.carregar();
      return;
    }
    consultasParaLembrar(this.lista, agora, this.lembradas).forEach((a) => {
      this.lembradas.add(a.id);
      this.fila.push(a);
    });
    this.mostrarProximo();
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

  private mostrarProximo(): void {
    if (this.mostrando) return;
    // descarta da fila o que já teve chegada registrada (ou foi cancelado) enquanto esperava
    let proxima = this.fila.shift();
    while (proxima && !this.aindaEmAberto(proxima.id)) {
      proxima = this.fila.shift();
    }
    if (!proxima) return;
    const a = proxima;
    this.mostrando = true;
    const ref = this.tela.open(textoDoLembrete(a), `Avisar ${a.profissional.nome}`, {
      panelClass: 'lembrete-consulta',
      duration: DURACAO_LEMBRETE_MS,
    });
    ref.onAction().subscribe(() =>
      this.agenda.mudarStatus(a.id, 'PACIENTE_CHEGOU').subscribe({
        next: () => this.avisos.agendaAlterada.next(this.dia),
        error: () =>
          this.tela.open('Não foi possível avisar. Use a tela inicial ou a agenda.', 'OK', {
            duration: 5000,
          }),
      }),
    );
    ref.afterDismissed().subscribe(() => {
      this.mostrando = false;
      this.mostrarProximo();
    });
  }

  private aindaEmAberto(id: string): boolean {
    const a = this.lista.find((x) => x.id === id);
    return !!a && (a.status === 'AGENDADO' || a.status === 'CONFIRMADO');
  }
}
