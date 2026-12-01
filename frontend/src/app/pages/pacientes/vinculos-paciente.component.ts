import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Observable } from 'rxjs';
import { Profissional } from '../../core/models/agenda.model';
import { mensagemDeErro } from '../../core/models/erro.model';
import { ROTULO_AREA } from '../../core/models/paciente.model';
import { ROTULO_ORIGEM_VINCULO, Vinculo } from '../../core/models/vinculo.model';
import { AgendaService } from '../../core/services/agenda.service';
import { VinculoService } from '../../core/services/vinculo.service';

type Acao =
  | { tipo: 'novo' }
  | { tipo: 'encerrar'; vinculo: Vinculo }
  | { tipo: 'transferir'; vinculo: Vinculo };

/**
 * Aba "Vínculos" da ficha do paciente (D-118), para recepção e MASTER: quais profissionais têm acesso à ficha de
 * saúde e ao prontuário, desde quando e por quê. Criar, encerrar e transferir, sempre com motivo. Só metadados.
 */
@Component({
  selector: 'app-vinculos-paciente',
  imports: [
    DatePipe,
    FormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  templateUrl: './vinculos-paciente.component.html',
  styleUrl: './paciente.page.scss',
})
export class VinculosPacienteComponent implements OnInit {
  private readonly vinculos = inject(VinculoService);
  private readonly agenda = inject(AgendaService);
  private readonly avisos = inject(MatSnackBar);

  readonly pacienteId = input.required<string>();

  protected readonly rotuloOrigem = ROTULO_ORIGEM_VINCULO;
  protected readonly rotuloArea = ROTULO_AREA;
  protected readonly lista = signal<Vinculo[]>([]);
  protected readonly ativos = computed(() => this.lista().filter((v) => v.ativo));
  protected readonly encerrados = computed(() => this.lista().filter((v) => !v.ativo));
  protected readonly profissionais = signal<Profissional[]>([]);
  protected readonly acao = signal<Acao | null>(null);
  protected readonly erro = signal<string | null>(null);
  protected readonly ocupado = signal(false);
  protected form = { profissionalId: '', motivo: '' };

  /** Profissionais que podem receber um vínculo novo (sem vínculo ativo com o paciente). */
  protected readonly semVinculo = computed(() => {
    const com = new Set(this.ativos().map((v) => v.profissionalId));
    return this.profissionais().filter((p) => !com.has(p.id));
  });

  ngOnInit(): void {
    this.carregar();
    this.agenda.profissionais().subscribe({
      next: (lista) => this.profissionais.set(lista),
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
  }

  protected abrir(acao: Acao): void {
    this.form = { profissionalId: '', motivo: '' };
    this.erro.set(null);
    this.acao.set(acao);
  }

  protected confirmar(): void {
    const acao = this.acao();
    if (!acao) return;
    const motivo = this.form.motivo.trim();
    if (!motivo) {
      this.erro.set('Informe o motivo.');
      return;
    }
    if (acao.tipo !== 'encerrar' && !this.form.profissionalId) {
      this.erro.set('Escolha o profissional.');
      return;
    }
    let pedido: Observable<Vinculo>;
    let sucesso: string;
    switch (acao.tipo) {
      case 'novo':
        pedido = this.vinculos.criar(this.pacienteId(), this.form.profissionalId, motivo);
        sucesso = 'Vínculo criado.';
        break;
      case 'encerrar':
        pedido = this.vinculos.encerrar(acao.vinculo.id, motivo);
        sucesso = 'Vínculo encerrado.';
        break;
      case 'transferir':
        pedido = this.vinculos.transferir(acao.vinculo.id, this.form.profissionalId, motivo);
        sucesso = 'Paciente transferido.';
        break;
    }
    this.ocupado.set(true);
    this.erro.set(null);
    pedido.subscribe({
      next: () => {
        this.ocupado.set(false);
        this.acao.set(null);
        this.avisos.open(sucesso, 'OK', { duration: 3000 });
        this.carregar();
      },
      error: (e: unknown) => {
        this.ocupado.set(false);
        this.erro.set(mensagemDeErro(e));
      },
    });
  }

  private carregar(): void {
    this.vinculos.listar(this.pacienteId()).subscribe({
      next: (lista) => this.lista.set(lista),
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
  }
}
