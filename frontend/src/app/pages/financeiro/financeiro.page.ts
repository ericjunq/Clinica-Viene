import { DecimalPipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSnackBar } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import '../../core/locale-pt-br';
import { mensagemDeErro } from '../../core/models/erro.model';
import { ItemOrcamento, Orcamento } from '../../core/models/financeiro.model';
import { AvisosService } from '../../core/services/avisos.service';
import { FinanceiroService } from '../../core/services/financeiro.service';
import { RelatorioFinanceiroComponent } from './relatorio-financeiro.component';
import { RepassesComponent } from './repasses.component';

/**
 * Financeiro do MASTER: descontos acima do limite esperando a decisão dele (D-128), relatório do período e repasses aos
 * profissionais com acerto (D-131). Os pagamentos ficam no orçamento do paciente (D-130).
 */
@Component({
  selector: 'app-financeiro-page',
  imports: [
    DecimalPipe,
    FormsModule,
    RouterLink,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    RelatorioFinanceiroComponent,
    RepassesComponent,
  ],
  template: `
    <h1>Financeiro</h1>
    <section class="cartao">
      <h2>Descontos aguardando aprovação</h2>
      @if (erro(); as e) {
        <p class="alerta erro" role="alert">{{ e }}</p>
      }
      @for (o of pendentes(); track o.id) {
        @for (i of aguardando(o); track i.id) {
          <div class="pendente" [attr.data-testid]="'desconto-' + o.pacienteNome">
            <div>
              <a [routerLink]="['/pacientes', o.pacienteId]">{{ o.pacienteNome }}</a> —
              {{ i.categoriaNome }} ({{ i.profissionalNome }})
              <div class="nota">
                R$ {{ i.valorProcedimento | number: '1.2-2' : 'pt-BR' }} − R$
                {{ i.valorDesconto | number: '1.2-2' : 'pt-BR' }}
                ({{ i.percentualDescontoEfetivo | number: '1.0-2' : 'pt-BR' }}%) = R$
                {{ i.valorFinal | number: '1.2-2' : 'pt-BR' }} · pedido por
                {{ i.descontoPedidoPor }} · “{{ i.descontoMotivo }}”
                @if (i.parteClinica !== null) {
                  · clínica fica com R$ {{ i.parteClinica | number: '1.2-2' : 'pt-BR' }}
                }
              </div>
            </div>
            <div class="acoes">
              @if (recusando() === i.id) {
                <mat-form-field appearance="outline" subscriptSizing="dynamic">
                  <mat-label>Motivo da recusa</mat-label>
                  <input matInput [(ngModel)]="resposta" maxlength="300" />
                </mat-form-field>
                <button mat-button (click)="recusando.set(null)">Voltar</button>
                <button mat-flat-button (click)="decidir(o, i, false)" [disabled]="ocupado()">
                  Recusar
                </button>
              } @else {
                <button mat-flat-button (click)="decidir(o, i, true)" [disabled]="ocupado()">
                  Aprovar
                </button>
                <button mat-button (click)="recusando.set(i.id); resposta = ''">Recusar</button>
              }
            </div>
          </div>
        }
      } @empty {
        <p class="nota">Nenhum desconto esperando.</p>
      }
    </section>
    <app-relatorio-financeiro />
    <app-repasses />
  `,
  styles: `
    .cartao {
      background: #fff;
      border-radius: 1rem;
      box-shadow: 0 8px 30px rgba(107, 74, 46, 0.08);
      padding: 1.25rem 1.5rem;
    }
    h2 {
      font-size: 1.5rem;
      margin: 0 0 0.5rem;
    }
    .pendente {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 1rem;
      flex-wrap: wrap;
      padding: 0.6rem 0;
      border-bottom: 1px solid var(--viene-creme);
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
export class FinanceiroPage implements OnInit {
  private readonly financeiro = inject(FinanceiroService);
  private readonly avisos = inject(AvisosService);
  private readonly tela = inject(MatSnackBar);
  private readonly destruir = inject(DestroyRef);

  protected readonly pendentes = signal<Orcamento[]>([]);
  protected readonly erro = signal<string | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly recusando = signal<string | null>(null);
  protected resposta = '';

  ngOnInit(): void {
    this.carregar();
    // um desconto novo chegou (aviso em tempo real): recarrega
    this.avisos.descontosAlterados
      .pipe(takeUntilDestroyed(this.destruir))
      .subscribe(() => this.carregar());
  }

  protected aguardando(o: Orcamento): ItemOrcamento[] {
    return o.itens.filter((i) => i.descontoSituacao === 'AGUARDANDO_APROVACAO');
  }

  protected decidir(o: Orcamento, i: ItemOrcamento, aprovar: boolean): void {
    this.ocupado.set(true);
    this.financeiro
      .decidirDesconto(o.id, i.id, aprovar, aprovar ? null : this.resposta.trim() || null)
      .subscribe({
        next: () => {
          this.ocupado.set(false);
          this.recusando.set(null);
          this.tela.open(aprovar ? 'Desconto aprovado.' : 'Desconto recusado.', 'OK', {
            duration: 3000,
          });
          this.carregar();
        },
        error: (e: unknown) => {
          this.ocupado.set(false);
          this.erro.set(mensagemDeErro(e));
        },
      });
  }

  private carregar(): void {
    this.financeiro.descontosAguardando().subscribe({
      next: (lista) => this.pendentes.set(lista),
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
  }
}
