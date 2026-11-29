import { Component, computed, inject } from '@angular/core';
import { AuthService } from '../../core/services/auth.service';
import { ConsultasDoDiaComponent } from './consultas-do-dia.component';

/** Tela inicial. Recepção e MASTER veem as consultas de hoje, com o aviso ao profissional (D-112). */
@Component({
  selector: 'app-inicio-page',
  imports: [ConsultasDoDiaComponent],
  template: `
    <section class="boas-vindas" [class.compacta]="recepcao()">
      <h1>Olá, {{ usuario()?.nomeCompleto }}</h1>
      <div class="divisor-viene">✦</div>
      @if (!recepcao()) {
        <p class="frase">Cuidando de cada sorriso com excelência e confiança.</p>
      }
    </section>
    @if (recepcao()) {
      <app-consultas-do-dia />
    }
  `,
  styles: `
    .boas-vindas {
      text-align: center;
      padding: 3rem 1rem;
    }
    .boas-vindas.compacta {
      padding: 1rem 1rem 0.5rem;
    }
    h1 {
      font-size: 3rem;
    }
    .compacta h1 {
      font-size: 2rem;
    }
    .divisor-viene {
      max-width: 24rem;
      margin: 0 auto 1rem;
    }
    .frase {
      font-family: var(--viene-fonte-titulo);
      font-style: italic;
      font-size: 1.5rem;
      color: var(--viene-caramelo);
    }
  `,
})
export class InicioPage {
  protected readonly usuario = inject(AuthService).usuario;
  protected readonly recepcao = computed(() =>
    ['ADMIN', 'MASTER'].includes(this.usuario()?.perfil ?? ''),
  );
}
