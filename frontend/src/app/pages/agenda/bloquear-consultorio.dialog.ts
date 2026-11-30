import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { BloqueioConsultorio, Consultorio } from '../../core/models/agenda.model';
import { mensagemDeErro } from '../../core/models/erro.model';
import { AgendaService } from '../../core/services/agenda.service';
import { instanteDaClinica, minutosDaHora } from './calendario';

export interface DadosBloquearConsultorio {
  consultorios: Consultorio[];
  /** Dia sugerido (o da agenda aberta). */
  data: string;
  consultorioId: string | null;
}

/**
 * Bloqueio de consultório (ex.: manutenção — D-113): recepção ou MASTER, com motivo. Recusado se houver consulta
 * marcada no período (a mensagem diz quais). Devolve o bloqueio criado.
 */
@Component({
  selector: 'app-bloquear-consultorio',
  imports: [
    FormsModule,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  templateUrl: './bloquear-consultorio.dialog.html',
  styleUrl: './agenda.scss',
})
export class BloquearConsultorioDialog {
  protected readonly dados = inject<DadosBloquearConsultorio>(MAT_DIALOG_DATA);
  private readonly ref = inject(MatDialogRef<BloquearConsultorioDialog, BloqueioConsultorio>);
  private readonly agenda = inject(AgendaService);

  protected readonly ativos = this.dados.consultorios.filter((c) => c.ativo);
  protected readonly erro = signal<string | null>(null);
  protected readonly ocupado = signal(false);

  protected form = {
    consultorioId: this.dados.consultorioId ?? this.ativos[0]?.id ?? '',
    dataInicio: this.dados.data,
    horaInicio: '08:00',
    dataFim: this.dados.data,
    horaFim: '12:00',
    motivo: '',
  };

  protected bloquear(): void {
    const f = this.form;
    if (!f.consultorioId) {
      this.erro.set('Escolha o consultório.');
      return;
    }
    if (!f.motivo.trim()) {
      this.erro.set('Informe o motivo do bloqueio.');
      return;
    }
    this.ocupado.set(true);
    this.erro.set(null);
    this.agenda
      .bloquearConsultorio({
        consultorioId: f.consultorioId,
        inicio: instanteDaClinica(f.dataInicio, minutosDaHora(f.horaInicio)).toISOString(),
        fim: instanteDaClinica(f.dataFim, minutosDaHora(f.horaFim)).toISOString(),
        motivo: f.motivo.trim(),
      })
      .subscribe({
        next: (b) => this.ref.close(b),
        error: (e: unknown) => {
          this.ocupado.set(false);
          this.erro.set(mensagemDeErro(e));
        },
      });
  }
}
