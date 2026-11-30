import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { PainelAvisosService } from '../../core/services/painel-avisos.service';

/** Pilha de avisos no canto da tela (ver {@link PainelAvisosService}). */
@Component({
  selector: 'app-painel-avisos',
  imports: [MatButtonModule, MatIconModule],
  template: `
    <div class="painel" aria-live="polite">
      @for (a of painel.avisos(); track a.id) {
        <div class="aviso" [attr.data-tipo]="a.tipo" role="status" data-testid="aviso">
          <p>{{ a.texto }}</p>
          <div class="acoes">
            @for (acao of a.acoes; track acao.rotulo) {
              @if (acao.principal) {
                <button mat-flat-button (click)="painel.agir(a, acao)">{{ acao.rotulo }}</button>
              } @else {
                <button mat-button (click)="painel.agir(a, acao)">{{ acao.rotulo }}</button>
              }
            }
          </div>
        </div>
      }
    </div>
  `,
  styles: `
    .painel {
      position: fixed;
      right: 1rem;
      bottom: 1rem;
      z-index: 1100;
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      width: min(24rem, calc(100vw - 2rem));
      max-height: calc(100vh - 6rem);
      overflow-y: auto;
    }

    .aviso {
      border-radius: 0.8rem;
      padding: 0.75rem 1rem 0.5rem;
      background: #fff;
      color: var(--viene-texto);
      border-left: 5px solid var(--viene-caramelo);
      box-shadow: 0 6px 24px rgba(74, 54, 38, 0.25);

      p {
        margin: 0 0 0.25rem;
        line-height: 1.35;
      }

      &[data-tipo='chegada'] {
        border-left-color: var(--viene-sucesso);
        background: #eef6ee;
      }

      &[data-tipo='lembrete'] {
        border-left-color: #b06a00;
        background: #fdf4e6;
      }
    }

    .acoes {
      display: flex;
      flex-wrap: wrap;
      justify-content: flex-end;
      gap: 0.25rem;
    }
  `,
})
export class PainelAvisosComponent {
  protected readonly painel = inject(PainelAvisosService);
}
