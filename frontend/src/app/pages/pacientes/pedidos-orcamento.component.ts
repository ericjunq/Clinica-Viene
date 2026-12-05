import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSnackBar } from '@angular/material/snack-bar';
import { mensagemDeErro } from '../../core/models/erro.model';
import { PedidoOrcamento } from '../../core/models/financeiro.model';
import { FinanceiroService } from '../../core/services/financeiro.service';

/**
 * Pedidos de orçamento enviados pelos profissionais (D-140): procedimento e descrição vêm do prontuário (não mudam); a
 * recepção confere ou completa o valor de cada um e cria o orçamento, que segue o fluxo normal (desconto, fechar).
 */
@Component({
  selector: 'app-pedidos-orcamento',
  imports: [DatePipe, FormsModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    @if (pedidos().length) {
      <section class="cartao pedidos" data-testid="pedidos-orcamento">
        <h3>Pedidos dos profissionais</h3>
        @for (p of pedidos(); track p.id) {
          <article class="pedido" [attr.data-testid]="'pedido-' + p.id">
            <p>
              <strong>{{ p.profissionalNome }}</strong> · enviado em
              {{ p.enviadoEm | date: 'dd/MM/yyyy HH:mm' : '-0300' }}
            </p>
            <table class="itens">
              <thead>
                <tr>
                  <th>Procedimento</th>
                  <th class="num">Valor (R$)</th>
                </tr>
              </thead>
              <tbody>
                @for (i of p.itens; track i.id; let n = $index) {
                  <tr>
                    <td>
                      {{ i.categoriaNome }}
                      <div class="nota">{{ i.descricao }}</div>
                    </td>
                    <td class="num">
                      <mat-form-field appearance="outline" subscriptSizing="dynamic" class="valor">
                        <mat-label>Valor</mat-label>
                        <input
                          matInput
                          type="number"
                          min="0.01"
                          step="0.01"
                          [attr.data-testid]="'valor-pedido-' + n"
                          [ngModel]="valores()[p.id]?.[n]"
                          (ngModelChange)="definirValor(p.id, n, $event)"
                        />
                      </mat-form-field>
                      @if (i.valorSugerido === null) {
                        <div class="nota">sem valor do profissional</div>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
            <p class="acoes">
              <button
                mat-flat-button
                type="button"
                (click)="criar(p)"
                [disabled]="ocupado() || !completo(p)"
              >
                Criar orçamento
              </button>
            </p>
          </article>
        }
        @if (erro(); as e) {
          <p class="alerta erro" role="alert">{{ e }}</p>
        }
      </section>
    }
  `,
  styles: `
    .pedidos {
      border: 2px solid var(--viene-caramelo);
    }
    .pedido + .pedido {
      border-top: 1px solid var(--viene-creme);
      margin-top: 0.75rem;
    }
    .itens {
      width: 100%;
      border-collapse: collapse;
    }
    .itens th,
    .itens td {
      padding: 0.35rem 0.5rem;
      text-align: left;
      vertical-align: top;
    }
    .num {
      text-align: right;
    }
    .valor {
      width: 9rem;
    }
  `,
})
export class PedidosOrcamentoComponent implements OnInit {
  private readonly financeiro = inject(FinanceiroService);
  private readonly avisos = inject(MatSnackBar);

  readonly pacienteId = input.required<string>();
  readonly orcamentoCriado = output<void>();

  protected readonly pedidos = signal<PedidoOrcamento[]>([]);
  /** Valor de cada item, por pedido (começa com o sugerido pelo profissional). */
  protected readonly valores = signal<Record<string, (number | null)[]>>({});
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);

  ngOnInit(): void {
    this.carregar();
  }

  protected definirValor(pedidoId: string, indice: number, valor: number | null): void {
    this.valores.update((v) => {
      const lista = [...(v[pedidoId] ?? [])];
      lista[indice] = valor;
      return { ...v, [pedidoId]: lista };
    });
  }

  protected completo(p: PedidoOrcamento): boolean {
    const lista = this.valores()[p.id] ?? [];
    return p.itens.every((_, n) => (lista[n] ?? 0) > 0);
  }

  protected criar(p: PedidoOrcamento): void {
    const valores = (this.valores()[p.id] ?? []).map((v) => Number(v).toFixed(2));
    this.ocupado.set(true);
    this.erro.set(null);
    this.financeiro.atenderPedidoOrcamento(p.id, valores).subscribe({
      next: () => {
        this.ocupado.set(false);
        this.avisos.open('Orçamento criado a partir do pedido.', 'OK', { duration: 3000 });
        this.carregar();
        this.orcamentoCriado.emit();
      },
      error: (e: unknown) => {
        this.ocupado.set(false);
        this.erro.set(mensagemDeErro(e));
      },
    });
  }

  private carregar(): void {
    this.financeiro.pedidosOrcamento(this.pacienteId()).subscribe({
      next: (lista) => {
        this.pedidos.set(lista);
        this.valores.set(
          Object.fromEntries(lista.map((p) => [p.id, p.itens.map((i) => i.valorSugerido)])),
        );
      },
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
  }
}
