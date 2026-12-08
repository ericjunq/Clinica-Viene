import { DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import '../../core/locale-pt-br';
import { salvarArquivo } from '../../core/arquivo';
import { mensagemDeErro } from '../../core/models/erro.model';
import { ROTULO_FORMA, RelatorioFinanceiro } from '../../core/models/financeiro.model';
import { FinanceiroService } from '../../core/services/financeiro.service';
import { hojeNaClinica } from '../agenda/calendario';

/**
 * Relatório do financeiro (D-131): recebido, estornado, taxas e acertos do período (por forma); em aberto e atrasado
 * hoje. Só o MASTER.
 */
@Component({
  selector: 'app-relatorio-financeiro',
  imports: [DecimalPipe, FormsModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <section class="cartao">
      <h2>Relatório</h2>
      <form class="linha-form" (ngSubmit)="gerar()">
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>De</mat-label>
          <input matInput id="relatorio-inicio" type="date" name="inicio" [(ngModel)]="inicio" />
        </mat-form-field>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Até</mat-label>
          <input matInput id="relatorio-fim" type="date" name="fim" [(ngModel)]="fim" />
        </mat-form-field>
        <button mat-flat-button type="submit">Gerar</button>
        <button
          mat-stroked-button
          type="button"
          (click)="exportar()"
          [disabled]="exportando()"
          data-testid="exportar-planilha"
        >
          Exportar planilha
        </button>
      </form>
      @if (erro(); as e) {
        <p class="alerta erro" role="alert">{{ e }}</p>
      }
      @if (relatorio(); as r) {
        <dl class="numeros" data-testid="relatorio-financeiro">
          <div>
            <dt>Recebido</dt>
            <dd data-testid="relatorio-recebido">
              R$ {{ r.recebido | number: '1.2-2' : 'pt-BR' }}
            </dd>
          </div>
          <div>
            <dt>Estornado</dt>
            <dd>R$ {{ r.estornado | number: '1.2-2' : 'pt-BR' }}</dd>
          </div>
          <div>
            <dt>Recebido líquido</dt>
            <dd>R$ {{ r.recebidoLiquido | number: '1.2-2' : 'pt-BR' }}</dd>
          </div>
          <div>
            <dt>Taxas e juros (operadora/banco)</dt>
            <dd>R$ {{ r.taxas | number: '1.2-2' : 'pt-BR' }}</dd>
          </div>
          <div>
            <dt>Pago aos profissionais</dt>
            <dd>R$ {{ r.acertosNoPeriodo | number: '1.2-2' : 'pt-BR' }}</dd>
          </div>
          <div>
            <dt>Em aberto hoje (boletos/carnês)</dt>
            <dd>R$ {{ r.emAberto | number: '1.2-2' : 'pt-BR' }}</dd>
          </div>
          <div>
            <dt>Atrasado hoje</dt>
            <dd [class.alerta-valor]="r.atrasado > 0">
              R$ {{ r.atrasado | number: '1.2-2' : 'pt-BR' }} ({{ r.parcelasAtrasadas }}
              {{ r.parcelasAtrasadas === 1 ? 'parcela' : 'parcelas' }})
            </dd>
          </div>
        </dl>
        @if (r.porForma.length) {
          <table class="tabela">
            <thead>
              <tr>
                <th>Forma</th>
                <th class="num">Recebido</th>
                <th class="num">Estornado</th>
              </tr>
            </thead>
            <tbody>
              @for (f of r.porForma; track f.forma) {
                <tr>
                  <td>{{ formas[f.forma] }}</td>
                  <td class="num">{{ f.recebido | number: '1.2-2' : 'pt-BR' }}</td>
                  <td class="num">{{ f.estornado | number: '1.2-2' : 'pt-BR' }}</td>
                </tr>
              }
            </tbody>
          </table>
        } @else {
          <p class="nota">Nada recebido no período.</p>
        }
      }
    </section>
  `,
  styleUrl: './financeiro.scss',
})
export class RelatorioFinanceiroComponent implements OnInit {
  private readonly financeiro = inject(FinanceiroService);

  protected readonly formas = ROTULO_FORMA;
  protected readonly relatorio = signal<RelatorioFinanceiro | null>(null);
  protected readonly erro = signal<string | null>(null);
  protected readonly exportando = signal(false);
  /** Padrão: do dia 1º do mês até hoje (hora da clínica). */
  protected fim = hojeNaClinica();
  protected inicio = this.fim.slice(0, 8) + '01';

  ngOnInit(): void {
    this.gerar();
  }

  protected gerar(): void {
    if (!this.inicio || !this.fim) {
      this.erro.set('Informe o período.');
      return;
    }
    this.erro.set(null);
    this.financeiro.relatorio(this.inicio, this.fim).subscribe({
      next: (r) => this.relatorio.set(r),
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
  }

  /** Baixa o relatório do período em planilha CSV (abre no Excel/LibreOffice — D-142). */
  protected exportar(): void {
    if (!this.inicio || !this.fim) {
      this.erro.set('Informe o período.');
      return;
    }
    if (this.exportando()) return;
    this.exportando.set(true);
    this.erro.set(null);
    this.financeiro.planilhaRelatorio(this.inicio, this.fim).subscribe({
      next: (csv) => {
        this.exportando.set(false);
        salvarArquivo(csv, `relatorio-financeiro-${this.inicio}-a-${this.fim}.csv`);
      },
      error: (e: unknown) => {
        this.exportando.set(false);
        this.erro.set(mensagemDeErro(e));
      },
    });
  }
}
