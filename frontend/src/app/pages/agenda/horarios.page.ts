import { DatePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import {
  Consultorio,
  DIAS_SEMANA,
  DiaSemana,
  ExcecaoAgenda,
  HorariosProfissional,
  PedidoBloqueio,
  Profissional,
  ROTULO_SITUACAO_PEDIDO,
  TipoExcecao,
} from '../../core/models/agenda.model';
import { mensagemDeErro } from '../../core/models/erro.model';
import { AgendaService } from '../../core/services/agenda.service';
import { AuthService } from '../../core/services/auth.service';
import { AvisosService } from '../../core/services/avisos.service';
import { hojeNaClinica, instanteDaClinica, minutosDaHora, somarDias } from './calendario';

/**
 * Horários dos profissionais (D-106) e bloqueios (D-113).
 * - Recepção (ADMIN): fixos, horários extras e **pedidos de bloqueio** (o profissional aprova ou recusa).
 * - MASTER: o mesmo, mas bloqueia direto (com justificativa; o profissional é avisado).
 * - Profissional ("Meus horários"): vê os próprios horários, bloqueia um horário dele com justificativa e responde aos
 *   pedidos da recepção.
 */
@Component({
  selector: 'app-horarios-page',
  imports: [
    DatePipe,
    FormsModule,
    RouterLink,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  templateUrl: './horarios.page.html',
  styleUrl: './agenda.scss',
})
export class HorariosPage implements OnInit {
  private readonly agenda = inject(AgendaService);
  private readonly avisos = inject(MatSnackBar);
  private readonly avisosTempoReal = inject(AvisosService);
  private readonly usuario = inject(AuthService).usuario;
  private readonly destruir = inject(DestroyRef);

  protected readonly dias = DIAS_SEMANA;
  protected readonly rotuloSituacao = ROTULO_SITUACAO_PEDIDO;
  protected readonly ehProfissional = computed(() => this.usuario()?.perfil === 'PROFISSIONAL');
  /** A recepção não bloqueia direto: pede ao profissional. */
  protected readonly ehRecepcao = computed(() => this.usuario()?.perfil === 'ADMIN');
  protected readonly profissionais = signal<Profissional[]>([]);
  protected readonly consultorios = signal<Consultorio[]>([]);
  protected readonly ativos = computed(() => this.consultorios().filter((c) => c.ativo));
  protected readonly horarios = signal<HorariosProfissional | null>(null);
  protected readonly pedidos = signal<PedidoBloqueio[]>([]);
  protected readonly pendentes = computed(
    () => this.pedidos().filter((p) => p.situacao === 'PENDENTE').length,
  );
  protected readonly erro = signal<string | null>(null);
  protected readonly ocupado = signal(false);
  protected profissionalId: string | null = null;

  protected fixo = {
    consultorioId: '',
    diaSemana: 'MONDAY' as DiaSemana,
    horaInicio: '08:00',
    horaFim: '12:00',
    vigenciaInicio: hojeNaClinica(),
    vigenciaFim: '',
  };

  protected excecao = {
    tipo: 'HORARIO_EXTRA' as TipoExcecao,
    consultorioId: '',
    dataInicio: hojeNaClinica(),
    horaInicio: '08:00',
    dataFim: hojeNaClinica(),
    horaFim: '12:00',
    motivo: '',
  };

  ngOnInit(): void {
    if (this.ehProfissional()) {
      // "Meus horários": sempre o próprio profissional, só bloqueios
      this.excecao.tipo = 'AUSENCIA';
      this.profissionalId = this.usuario()?.id ?? null;
      this.carregar();
    } else {
      this.agenda.profissionais().subscribe({
        next: (lista) => this.profissionais.set(lista),
        error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
      });
    }
    this.agenda.consultorios().subscribe({
      next: (lista) => {
        this.consultorios.set(lista);
        const primeiro = lista.find((c) => c.ativo)?.id ?? '';
        this.fixo.consultorioId = primeiro;
        this.excecao.consultorioId = this.excecao.tipo === 'AUSENCIA' ? '' : primeiro;
      },
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
    // pedido novo, resposta ou bloqueio feito por outra pessoa: atualiza a tela
    this.avisosTempoReal.horariosAlterados
      .pipe(takeUntilDestroyed(this.destruir))
      .subscribe(() => this.carregar());
  }

  protected nomeConsultorio(id: string | null): string {
    if (!id) return 'todos os consultórios';
    return this.consultorios().find((c) => c.id === id)?.nome ?? '—';
  }

  protected rotuloDia(dia: DiaSemana): string {
    return this.dias.find((d) => d.valor === dia)?.rotulo ?? dia;
  }

  protected escolherProfissional(id: string): void {
    this.profissionalId = id;
    this.carregar();
  }

  protected adicionarFixo(): void {
    if (!this.profissionalId) return;
    const f = this.fixo;
    this.executar(
      this.agenda.criarHorarioFixo(this.profissionalId, {
        consultorioId: f.consultorioId,
        diaSemana: f.diaSemana,
        horaInicio: f.horaInicio,
        horaFim: f.horaFim,
        vigenciaInicio: f.vigenciaInicio,
        vigenciaFim: f.vigenciaFim || null,
      }),
      'Horário fixo adicionado.',
    );
  }

  /** Encerra hoje (vale até hoje); se ainda não começou, o backend remove. */
  protected encerrarFixo(horarioId: string, vigenciaInicio: string): void {
    if (!this.profissionalId) return;
    const hoje = hojeNaClinica();
    const ultimoDia = vigenciaInicio > hoje ? somarDias(vigenciaInicio, -1) : hoje;
    if (
      !window.confirm(
        'Encerrar este horário fixo? As consultas já marcadas precisam continuar dentro dos horários.',
      )
    ) {
      return;
    }
    this.executar(
      this.agenda.encerrarHorarioFixo(this.profissionalId, horarioId, ultimoDia),
      'Horário encerrado.',
    );
  }

  /**
   * Horário extra: direto. Bloqueio (ausência), sempre com justificativa: o profissional e o MASTER bloqueiam direto;
   * a recepção envia um pedido ao profissional.
   */
  protected adicionarExcecao(): void {
    if (!this.profissionalId) return;
    const e = this.excecao;
    const bloqueio = e.tipo === 'AUSENCIA';
    if (bloqueio && !e.motivo.trim()) {
      this.erro.set('Informe a justificativa do bloqueio.');
      return;
    }
    const inicio = instanteDaClinica(e.dataInicio, minutosDaHora(e.horaInicio)).toISOString();
    const fim = instanteDaClinica(e.dataFim, minutosDaHora(e.horaFim)).toISOString();
    const consultorioId = e.consultorioId || null;
    if (bloqueio && this.ehRecepcao()) {
      this.executar(
        this.agenda.pedirBloqueio(this.profissionalId, {
          consultorioId,
          inicio,
          fim,
          motivo: e.motivo.trim(),
        }),
        'Pedido enviado ao profissional. O horário fica bloqueado quando ele aprovar.',
      );
      return;
    }
    this.executar(
      this.agenda.criarExcecao(this.profissionalId, {
        tipo: e.tipo,
        consultorioId,
        inicio,
        fim,
        motivo: e.motivo.trim() || null,
      }),
      bloqueio ? 'Horário bloqueado.' : 'Horário extra adicionado.',
    );
  }

  /** Recepção e MASTER desfazem qualquer um; o profissional, só os bloqueios que ele mesmo fez. */
  protected podeDesfazer(ex: ExcecaoAgenda): boolean {
    return !this.ehProfissional() || (ex.tipo === 'AUSENCIA' && ex.feitaPeloProfissional);
  }

  protected cancelarExcecao(ex: ExcecaoAgenda): void {
    const texto =
      ex.tipo === 'AUSENCIA' ? 'Desfazer este bloqueio?' : 'Cancelar este horário extra?';
    if (!this.profissionalId || !window.confirm(texto)) return;
    this.executar(
      this.agenda.cancelarExcecao(this.profissionalId, ex.id),
      ex.tipo === 'AUSENCIA' ? 'Bloqueio desfeito.' : 'Horário extra cancelado.',
    );
  }

  protected aprovarPedido(p: PedidoBloqueio): void {
    this.executar(
      this.agenda.aprovarPedidoBloqueio(p.id),
      'Pedido aprovado: o horário foi bloqueado.',
    );
  }

  protected recusarPedido(p: PedidoBloqueio): void {
    const motivo = window.prompt('Recusar o pedido de bloqueio. Motivo (opcional):');
    if (motivo === null) return;
    this.executar(
      this.agenda.recusarPedidoBloqueio(p.id, motivo.trim() || null),
      'Pedido recusado.',
    );
  }

  protected cancelarPedido(p: PedidoBloqueio): void {
    if (!window.confirm('Cancelar este pedido de bloqueio?')) return;
    this.executar(this.agenda.cancelarPedidoBloqueio(p.id), 'Pedido cancelado.');
  }

  protected mudouTipoExcecao(tipo: TipoExcecao): void {
    this.excecao.tipo = tipo;
    this.excecao.consultorioId = tipo === 'AUSENCIA' ? '' : (this.ativos()[0]?.id ?? '');
  }

  private executar(pedido: Observable<unknown>, sucesso: string): void {
    this.ocupado.set(true);
    this.erro.set(null);
    pedido.subscribe({
      next: () => {
        this.ocupado.set(false);
        this.avisos.open(sucesso, 'OK', { duration: 4000 });
        this.excecao.motivo = '';
        this.carregar();
      },
      error: (e: unknown) => {
        this.ocupado.set(false);
        this.erro.set(mensagemDeErro(e));
      },
    });
  }

  private carregar(): void {
    if (!this.profissionalId) return;
    this.agenda.horarios(this.profissionalId).subscribe({
      next: (h) => this.horarios.set(h),
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
    this.agenda.pedidosBloqueio(this.profissionalId).subscribe({
      next: (lista) => this.pedidos.set(lista),
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
  }
}
