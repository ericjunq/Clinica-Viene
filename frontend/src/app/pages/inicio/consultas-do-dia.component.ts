import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatSnackBar } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import { Agendamento, ROTULO_STATUS } from '../../core/models/agenda.model';
import {
  GrupoConsultas,
  TITULO_GRUPO,
  agruparConsultasDoDia,
  podeAvisarChegada,
} from '../../core/models/consultas-do-dia';
import { mensagemDeErro } from '../../core/models/erro.model';
import { AgendaService } from '../../core/services/agenda.service';
import { AvisosService } from '../../core/services/avisos.service';
import { dataNaClinica, formatarHora, hojeNaClinica, minutosNoDia } from '../agenda/calendario';

const ORDEM: GrupoConsultas[] = ['agora', 'proximas', 'maisTarde', 'passaram'];

/**
 * Consultas de hoje na tela inicial da recepção (D-112): todas à vista, agrupadas pelo momento (agora, próximas 2 h,
 * mais tarde, já passaram), com "Avisar {profissional}" quando o paciente chega. Atualiza com as mudanças da agenda e
 * a cada 30 s (as consultas mudam de grupo com o relógio).
 */
@Component({
  selector: 'app-consultas-do-dia',
  imports: [RouterLink, MatButtonModule, MatIconModule],
  templateUrl: './consultas-do-dia.component.html',
  styleUrl: './consultas-do-dia.component.scss',
})
export class ConsultasDoDiaComponent implements OnInit {
  private readonly agenda = inject(AgendaService);
  private readonly avisos = inject(AvisosService);
  private readonly tela = inject(MatSnackBar);
  private readonly destruir = inject(DestroyRef);

  protected readonly rotuloStatus = ROTULO_STATUS;
  protected readonly titulo = TITULO_GRUPO;
  protected readonly podeAvisar = podeAvisarChegada;

  protected readonly dia = signal(hojeNaClinica());
  protected readonly agora = signal(new Date());
  protected readonly carregando = signal(true);
  protected readonly erro = signal<string | null>(null);
  private readonly lista = signal<Agendamento[]>([]);
  /** Consultas com aviso em andamento (botão desabilitado). */
  protected readonly avisando = signal<ReadonlySet<string>>(new Set());

  protected readonly grupos = computed(() => {
    const g = agruparConsultasDoDia(this.lista(), this.agora());
    return ORDEM.map((id) => ({ id, consultas: g[id] }));
  });

  protected readonly total = computed(() =>
    this.grupos().reduce((soma, g) => soma + g.consultas.length, 0),
  );

  ngOnInit(): void {
    this.carregar();
    this.avisos.agendaAlterada
      .pipe(takeUntilDestroyed(this.destruir))
      .subscribe((dia) => dia === this.dia() && this.carregar());
    const relogio = setInterval(() => {
      this.agora.set(new Date());
      if (hojeNaClinica() !== this.dia()) {
        this.dia.set(hojeNaClinica());
        this.carregar();
      }
    }, 30_000);
    this.destruir.onDestroy(() => clearInterval(relogio));
  }

  protected carregar(): void {
    this.erro.set(null);
    this.agenda.agendamentos(this.dia(), this.dia()).subscribe({
      next: (lista) => {
        this.lista.set(lista);
        this.carregando.set(false);
      },
      error: (e: unknown) => {
        this.erro.set(mensagemDeErro(e));
        this.carregando.set(false);
      },
    });
  }

  /** Check-in: o profissional da consulta recebe o aviso de chegada na hora (D-108). */
  protected avisar(a: Agendamento): void {
    this.avisando.update((s) => new Set(s).add(a.id));
    this.agenda.mudarStatus(a.id, 'PACIENTE_CHEGOU').subscribe({
      next: () => {
        this.tela.open(`${a.profissional.nome} foi avisado(a).`, 'OK', { duration: 3000 });
        this.avisos.agendaAlterada.next(this.dia());
        this.semAviso(a.id);
      },
      error: (e: unknown) => {
        this.erro.set(mensagemDeErro(e));
        this.semAviso(a.id);
      },
    });
  }

  protected hora(a: Agendamento): string {
    const dia = dataNaClinica(a.inicio);
    return `${formatarHora(minutosNoDia(a.inicio, dia))}–${formatarHora(minutosNoDia(a.fim, dia))}`;
  }

  private semAviso(id: string): void {
    this.avisando.update((s) => {
      const novo = new Set(s);
      novo.delete(id);
      return novo;
    });
  }
}
