import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSnackBar } from '@angular/material/snack-bar';
import '../../core/locale-pt-br';
import { mensagemDeErro } from '../../core/models/erro.model';
import {
  AcertoRepasse,
  ROTULO_MOMENTO_REPASSE,
  RepassesDoProfissional,
  ResumoRepasse,
  rotuloTaxa,
} from '../../core/models/financeiro.model';
import { FinanceiroService } from '../../core/services/financeiro.service';
import { baixarRecibo } from './meus-repasses.page';

/**
 * Repasses por profissional (D-131): devido, liberado, pago e a pagar; detalhe por pagamento/item e acerto (paga tudo o
 * que está liberado, já descontado o crédito de estornos). Só o MASTER.
 */
@Component({
  selector: 'app-repasses',
  imports: [
    DatePipe,
    DecimalPipe,
    FormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
  ],
  template: `
    <section class="cartao">
      <h2>Repasses aos profissionais</h2>
      <p class="nota">
        Sobre o valor cheio do procedimento (a clínica arca com o desconto). Boleto/carnê libera
        conforme a configuração (Configurações → Financeiro).
      </p>
      @if (erro(); as e) {
        <p class="alerta erro" role="alert">{{ e }}</p>
      }
      <table class="tabela">
        <thead>
          <tr>
            <th>Profissional</th>
            <th class="num">Devido</th>
            <th class="num">Aguardando</th>
            <th class="num">Liberado</th>
            <th class="num">Pago</th>
            <th class="num">A pagar</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          @for (r of resumos(); track r.profissionalId) {
            <tr [attr.data-testid]="'repasse-' + r.profissionalNome">
              <td>{{ r.profissionalNome }}</td>
              <td class="num">{{ r.devido | number: '1.2-2' : 'pt-BR' }}</td>
              <td class="num">{{ r.aguardando | number: '1.2-2' : 'pt-BR' }}</td>
              <td class="num">{{ r.liberado | number: '1.2-2' : 'pt-BR' }}</td>
              <td class="num">{{ r.pago | number: '1.2-2' : 'pt-BR' }}</td>
              <td class="num forte" data-testid="a-pagar">
                {{ r.aPagar | number: '1.2-2' : 'pt-BR' }}
              </td>
              <td class="acoes">
                <button mat-button (click)="abrir(r)">
                  {{
                    aberto()?.resumo?.profissionalId === r.profissionalId ? 'Fechar' : 'Detalhes'
                  }}
                </button>
              </td>
            </tr>
          } @empty {
            <tr>
              <td colspan="7" class="nota">Nenhum repasse ainda.</td>
            </tr>
          }
        </tbody>
      </table>

      @if (aberto(); as d) {
        <div class="detalhe" data-testid="detalhe-repasse">
          <h3>{{ d.resumo.profissionalNome }}</h3>
          @if (d.resumo.aPagar > 0) {
            <div class="linha-form">
              <mat-form-field appearance="outline" subscriptSizing="dynamic">
                <mat-label>Observação do acerto (opcional)</mat-label>
                <input matInput [(ngModel)]="observacao" maxlength="300" />
              </mat-form-field>
              <button mat-flat-button (click)="acertar(d)" [disabled]="ocupado()">
                Registrar acerto de R$ {{ d.resumo.aPagar | number: '1.2-2' : 'pt-BR' }}
              </button>
            </div>
          } @else if (d.resumo.aPagar < 0) {
            <p class="nota">
              Crédito da clínica de R$ {{ -d.resumo.aPagar | number: '1.2-2' : 'pt-BR' }} (estorno
              depois de acerto): será descontado dos próximos repasses.
            </p>
          }
          <table class="tabela">
            <thead>
              <tr>
                <th>Paciente / procedimento</th>
                <th>Pagamento</th>
                <th class="num">%</th>
                <th class="num">Repasse</th>
                <th class="num">Liberado</th>
                <th class="num">Pago</th>
              </tr>
            </thead>
            <tbody>
              @for (x of d.repasses; track x.id) {
                <tr [class.cancelado]="x.situacao === 'CANCELADO'">
                  <td>
                    {{ x.pacienteNome }}
                    <div class="nota">
                      {{ x.categoriaNome }} · R$
                      {{ x.valorProcedimento | number: '1.2-2' : 'pt-BR' }}
                      @if (x.situacao === 'CANCELADO') {
                        · pagamento cancelado/estornado
                      }
                    </div>
                  </td>
                  <td>
                    {{ rotuloTaxa(x.forma, x.numeroParcelas) }}
                    <div class="nota">libera {{ momento[x.momento] }}</div>
                  </td>
                  <td class="num">
                    @if (x.percentualProfissional === null) {
                      sem %
                    } @else {
                      {{ x.percentualProfissional | number: '1.0-2' : 'pt-BR' }}
                    }
                  </td>
                  <td class="num">{{ x.valor | number: '1.2-2' : 'pt-BR' }}</td>
                  <td class="num">{{ x.valorLiberado | number: '1.2-2' : 'pt-BR' }}</td>
                  <td class="num">{{ x.valorPago | number: '1.2-2' : 'pt-BR' }}</td>
                </tr>
              }
            </tbody>
          </table>
          @if (d.acertos.length) {
            <h4>Acertos</h4>
            <ul>
              @for (a of d.acertos; track a.id) {
                <li>
                  R$ {{ a.valor | number: '1.2-2' : 'pt-BR' }} em
                  {{ a.registradoEm | date: 'dd/MM/yyyy HH:mm' : '-0300' }} por
                  {{ a.registradoPor }}
                  @if (a.observacao) {
                    — {{ a.observacao }}
                  }
                  <button
                    mat-button
                    type="button"
                    (click)="recibo(a)"
                    [disabled]="baixando()"
                    data-testid="recibo-acerto"
                  >
                    Recibo (PDF)
                  </button>
                </li>
              }
            </ul>
          }
        </div>
      }
    </section>
  `,
  styleUrl: './financeiro.scss',
})
export class RepassesComponent implements OnInit {
  private readonly financeiro = inject(FinanceiroService);
  private readonly tela = inject(MatSnackBar);

  protected readonly momento = ROTULO_MOMENTO_REPASSE;
  protected readonly rotuloTaxa = rotuloTaxa;
  protected readonly resumos = signal<ResumoRepasse[]>([]);
  protected readonly aberto = signal<RepassesDoProfissional | null>(null);
  protected readonly erro = signal<string | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly baixando = signal(false);
  protected observacao = '';

  ngOnInit(): void {
    this.carregar();
  }

  protected abrir(r: ResumoRepasse): void {
    if (this.aberto()?.resumo.profissionalId === r.profissionalId) {
      this.aberto.set(null);
      return;
    }
    this.financeiro.repassesDoProfissional(r.profissionalId).subscribe({
      next: (d) => {
        this.observacao = '';
        this.aberto.set(d);
      },
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
  }

  protected acertar(d: RepassesDoProfissional): void {
    const valor = d.resumo.aPagar.toLocaleString('pt-BR', { minimumFractionDigits: 2 });
    if (!window.confirm(`Registrar o pagamento de R$ ${valor} a ${d.resumo.profissionalNome}?`)) {
      return;
    }
    this.ocupado.set(true);
    this.erro.set(null);
    this.financeiro
      .acertarRepasse(d.resumo.profissionalId, this.observacao.trim() || null)
      .subscribe({
        next: (novo) => {
          this.ocupado.set(false);
          this.aberto.set(novo);
          this.tela.open('Acerto registrado.', 'OK', { duration: 3000 });
          this.carregar();
        },
        error: (e: unknown) => {
          this.ocupado.set(false);
          this.erro.set(mensagemDeErro(e));
        },
      });
  }

  protected recibo(a: AcertoRepasse): void {
    baixarRecibo(this.financeiro, a, this.baixando, this.erro);
  }

  private carregar(): void {
    this.financeiro.repassesPorProfissional().subscribe({
      next: (r) => this.resumos.set(r),
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
  }
}
