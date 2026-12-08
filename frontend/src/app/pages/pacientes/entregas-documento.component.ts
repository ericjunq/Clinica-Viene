import { DatePipe } from '@angular/common';
import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { mensagemDeErro } from '../../core/models/erro.model';
import { EntregaDocumento, ROTULO_SITUACAO_ENTREGA } from '../../core/models/paciente.model';
import { PacienteService } from '../../core/services/paciente.service';

/**
 * Histórico dos links de download de um documento (D-141): quando foi gerado, até quando vale, downloads e situação.
 * Um link ainda válido pode ser cancelado, com motivo (ex.: enviado ao e-mail errado). Recepção e MASTER.
 */
@Component({
  selector: 'app-entregas-documento',
  imports: [DatePipe, FormsModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <button
      mat-button
      type="button"
      (click)="alternar()"
      [attr.aria-expanded]="aberto()"
      data-testid="ver-links"
    >
      {{ aberto() ? 'Esconder links gerados' : 'Ver links gerados' }}
    </button>
    @if (aberto()) {
      <div class="entregas" data-testid="entregas-documento">
        @if (erro(); as e) {
          <p class="alerta erro" role="alert">{{ e }}</p>
        }
        @for (l of links(); track l.id) {
          <div class="entrega" [attr.data-testid]="'entrega-' + l.situacao">
            <div>
              <strong>{{ situacao[l.situacao] }}</strong>
              <div class="nota">
                Gerado em {{ l.criadaEm | date: 'dd/MM/yyyy HH:mm' : '-0300' }} · vale até
                {{ l.expiraEm | date: 'dd/MM/yyyy HH:mm' : '-0300' }} · {{ l.downloads }} de
                {{ l.maximoDownloads }} downloads
                @if (l.tentativasCpf > 0) {
                  · {{ l.tentativasCpf }} CPF(s) errado(s)
                }
              </div>
              @if (l.situacao === 'CANCELADO') {
                <div class="nota">
                  Cancelado por {{ l.canceladoPor }} em
                  {{ l.canceladoEm | date: 'dd/MM/yyyy HH:mm' : '-0300' }}: “{{
                    l.motivoCancelamento
                  }}”
                </div>
              }
            </div>
            @if (l.situacao === 'ATIVO') {
              @if (cancelando() === l.id) {
                <div class="acoes">
                  <mat-form-field appearance="outline" subscriptSizing="dynamic">
                    <mat-label>Motivo do cancelamento</mat-label>
                    <input
                      matInput
                      id="motivo-cancelar-link"
                      [(ngModel)]="motivo"
                      maxlength="300"
                    />
                  </mat-form-field>
                  <button mat-button type="button" (click)="cancelando.set(null)">Voltar</button>
                  <button
                    mat-flat-button
                    type="button"
                    (click)="cancelar(l)"
                    [disabled]="ocupado() || !motivo.trim()"
                  >
                    Cancelar link
                  </button>
                </div>
              } @else {
                <button
                  mat-stroked-button
                  type="button"
                  (click)="cancelando.set(l.id); motivo = ''"
                >
                  Cancelar link
                </button>
              }
            }
          </div>
        } @empty {
          <p class="nota">Nenhum link gerado para este documento.</p>
        }
      </div>
    }
  `,
  styles: `
    .entregas {
      padding: 0.25rem 0 0.75rem 1rem;
      border-left: 3px solid var(--viene-creme);
    }
    .entrega {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 1rem;
      flex-wrap: wrap;
      padding: 0.4rem 0;
    }
    .acoes {
      display: flex;
      gap: 0.25rem;
      align-items: center;
      flex-wrap: wrap;
    }
    .nota {
      color: var(--viene-caramelo-escuro);
      font-size: 0.85rem;
    }
  `,
})
export class EntregasDocumentoComponent {
  private readonly pacienteService = inject(PacienteService);

  readonly pacienteId = input.required<string>();
  readonly documentoId = input.required<string>();
  /** Muda quando a tela gera um link novo: recarrega o histórico, se estiver aberto. */
  readonly versao = input(0);

  protected readonly situacao = ROTULO_SITUACAO_ENTREGA;
  protected readonly aberto = signal(false);
  protected readonly links = signal<EntregaDocumento[]>([]);
  protected readonly erro = signal<string | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly cancelando = signal<string | null>(null);
  protected motivo = '';

  constructor() {
    effect(() => {
      this.versao();
      if (untracked(this.aberto)) {
        untracked(() => this.carregar());
      }
    });
  }

  protected alternar(): void {
    this.aberto.update((a) => !a);
    if (this.aberto()) {
      this.carregar();
    }
  }

  protected cancelar(l: EntregaDocumento): void {
    const motivo = this.motivo.trim();
    if (!motivo || this.ocupado()) return;
    this.ocupado.set(true);
    this.erro.set(null);
    this.pacienteService
      .cancelarEntrega(this.pacienteId(), this.documentoId(), l.id, motivo)
      .subscribe({
        next: (cancelado) => {
          this.ocupado.set(false);
          this.cancelando.set(null);
          this.links.update((lista) => lista.map((x) => (x.id === cancelado.id ? cancelado : x)));
        },
        error: (e: unknown) => {
          this.ocupado.set(false);
          this.erro.set(mensagemDeErro(e));
        },
      });
  }

  private carregar(): void {
    this.pacienteService.entregas(this.pacienteId(), this.documentoId()).subscribe({
      next: (lista) => this.links.set(lista),
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
  }
}
