import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSnackBar } from '@angular/material/snack-bar';
import { mensagemDeErro } from '../../core/models/erro.model';
import { AcessoEmergencia, SituacaoConferencia } from '../../core/models/prontuario.model';
import { ProntuarioService } from '../../core/services/prontuario.service';

/**
 * Acessos de emergência ao prontuário para o MASTER conferir (D-122, D-125): quem abriu, de qual paciente, o motivo
 * (administrativo), o que foi aberto e quando — sem conteúdo clínico. Cada acesso fica "a conferir" até o MASTER
 * marcar "conferido" ou "questionado" (com comentário).
 */
@Component({
  selector: 'app-acessos-emergencia',
  imports: [DatePipe, FormsModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <section class="cartao" data-testid="acessos-emergencia">
      <h3>Acessos de emergência (últimos 90 dias)</h3>
      <p class="nota">
        Liberados na hora para o profissional atender; confira cada um depois. O motivo é
        administrativo (o profissional é orientado a não descrever o quadro de saúde).
      </p>
      @if (erro(); as e) {
        <p class="alerta erro" role="alert">{{ e }}</p>
      }
      <ul class="lista">
        @for (a of acessos(); track a.id) {
          <li class="acesso" [attr.data-testid]="'acesso-' + a.id">
            <div>
              <strong>{{ a.profissionalNome }}</strong> → {{ a.pacienteNome }}
              <span class="nota">
                · {{ a.inicio | date: 'dd/MM/yyyy HH:mm' : '-0300' }}
                {{
                  a.vigente
                    ? '· vigente até ' + (a.fim | date: 'dd/MM HH:mm' : '-0300')
                    : '· encerrado'
                }}
              </span>
              <p class="motivo">Motivo: {{ a.justificativa }}</p>
              <p class="nota">
                @if (a.usos.length) {
                  Aberto {{ a.usos.length }}×:
                  @for (u of a.usos; track $index; let ultimo = $last) {
                    {{ u.recurso }} {{ u.quando | date: 'dd/MM HH:mm' : '-0300'
                    }}{{ ultimo ? '' : ';' }}
                  }
                } @else {
                  Nada foi aberto com este acesso.
                }
              </p>
            </div>
            @if (a.conferencia; as c) {
              <p
                class="etiqueta"
                [class.ativo]="c.situacao === 'CONFERIDO'"
                [class.inativo]="c.situacao === 'QUESTIONADO'"
              >
                {{ c.situacao === 'CONFERIDO' ? 'Conferido' : 'Questionado' }} por
                {{ c.conferidoPorNome }} em {{ c.conferidoEm | date: 'dd/MM/yyyy' : '-0300' }}
                @if (c.comentario) {
                  — {{ c.comentario }}
                }
              </p>
            } @else if (questionando() === a.id) {
              <mat-form-field appearance="outline" class="largura-total" subscriptSizing="dynamic">
                <mat-label>O que precisa ser esclarecido?</mat-label>
                <input
                  matInput
                  id="comentario-conferencia"
                  maxlength="1000"
                  [(ngModel)]="comentario"
                />
              </mat-form-field>
              <span class="acoes">
                <button mat-button (click)="questionando.set(null)">Cancelar</button>
                <button
                  mat-flat-button
                  (click)="conferir(a, 'QUESTIONADO')"
                  [disabled]="ocupado() || !comentario.trim()"
                >
                  Registrar questionamento
                </button>
              </span>
            } @else {
              <span class="acoes">
                <span class="etiqueta pendente">A conferir</span>
                <button mat-flat-button (click)="conferir(a, 'CONFERIDO')" [disabled]="ocupado()">
                  Conferido
                </button>
                <button mat-stroked-button (click)="questionar(a)" [disabled]="ocupado()">
                  Questionar
                </button>
              </span>
            }
          </li>
        } @empty {
          <li class="nota">Nenhum acesso de emergência.</li>
        }
      </ul>
    </section>
  `,
  styleUrl: './configuracoes.scss',
})
export class AcessosEmergenciaComponent implements OnInit {
  private readonly prontuario = inject(ProntuarioService);
  private readonly avisos = inject(MatSnackBar);

  protected readonly acessos = signal<AcessoEmergencia[]>([]);
  protected readonly questionando = signal<string | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected comentario = '';

  ngOnInit(): void {
    this.prontuario.acessosEmergencia().subscribe({
      next: (lista) => this.acessos.set(lista),
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
  }

  protected questionar(a: AcessoEmergencia): void {
    this.comentario = '';
    this.questionando.set(a.id);
  }

  protected conferir(a: AcessoEmergencia, situacao: SituacaoConferencia): void {
    this.ocupado.set(true);
    this.erro.set(null);
    const comentario = situacao === 'QUESTIONADO' ? this.comentario.trim() : null;
    this.prontuario.conferirAcessoEmergencia(a.id, situacao, comentario).subscribe({
      next: (atualizado) => {
        this.ocupado.set(false);
        this.questionando.set(null);
        this.acessos.update((l) => l.map((x) => (x.id === atualizado.id ? atualizado : x)));
        this.avisos.open('Conferência registrada.', 'OK', { duration: 3000 });
      },
      error: (e: unknown) => {
        this.ocupado.set(false);
        this.erro.set(mensagemDeErro(e));
      },
    });
  }
}
