import { DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import '../../core/locale-pt-br';
import { mensagemDeErro } from '../../core/models/erro.model';
import {
  SimulacaoPagamento,
  resumoParcelas,
  rotuloOpcao,
} from '../../core/models/financeiro.model';
import { FinanceiroService } from '../../core/services/financeiro.service';

/**
 * Calculadora avulsa (D-129, D-142): a recepção responde "quanto fica no cartão em 6x?" sem abrir um orçamento. Usa as
 * taxas vigentes hoje; nada é gravado. Recepção e MASTER.
 */
@Component({
  selector: 'app-calculadora-page',
  imports: [DecimalPipe, FormsModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <h1>Calculadora de pagamento</h1>
    <section class="cartao">
      <p class="nota">
        Simula um valor com as taxas vigentes hoje, sem criar orçamento. O valor do orçamento de
        verdade sai da aba Orçamentos do paciente.
      </p>
      <form class="linha-form" (ngSubmit)="calcular()">
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Valor a receber (R$)</mat-label>
          <input
            matInput
            id="calculadora-valor"
            name="valor"
            inputmode="decimal"
            [(ngModel)]="valor"
            autocomplete="off"
          />
        </mat-form-field>
        <button mat-flat-button type="submit" [disabled]="calculando()">Calcular</button>
      </form>
      @if (erro(); as e) {
        <p class="alerta erro" role="alert">{{ e }}</p>
      }
      @if (simulacao(); as s) {
        <p class="nota">
          Valor a receber: <strong>R$ {{ s.base | number: '1.2-2' : 'pt-BR' }}</strong> ·
          {{
            s.modoCalculo === 'GARANTIR_LIQUIDO'
              ? 'a taxa da forma de pagamento entra no total (a clínica recebe o valor cheio)'
              : 'taxa somada por cima do valor'
          }}
        </p>
        <table class="tabela" data-testid="calculadora-opcoes">
          <thead>
            <tr>
              <th>Forma</th>
              <th>Parcelas</th>
              <th class="num">Total</th>
              <th class="num">Taxa</th>
            </tr>
          </thead>
          <tbody>
            @for (op of s.opcoes; track $index) {
              <tr [attr.data-testid]="'opcao-' + rotuloOpcao(op)">
                <td>{{ rotuloOpcao(op) }}</td>
                <td>{{ resumoParcelas(op.valoresParcelas) }}</td>
                <td class="num">R$ {{ op.valorCobrado | number: '1.2-2' : 'pt-BR' }}</td>
                <td class="num">
                  R$ {{ op.valorTaxa | number: '1.2-2' : 'pt-BR' }}
                  <div class="nota">
                    {{ op.percentualTaxa | number: '1.0-2' : 'pt-BR' }}%
                    @if (op.valorFixo > 0) {
                      + R$ {{ op.valorFixo | number: '1.2-2' : 'pt-BR'
                      }}{{ op.carne ? ' por boleto' : '' }}
                    }
                    @if (op.valorJuros > 0) {
                      · juros R$ {{ op.valorJuros | number: '1.2-2' : 'pt-BR' }}
                    }
                  </div>
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="4" class="nota">
                  Nenhuma taxa vigente configurada (Configurações → Financeiro).
                </td>
              </tr>
            }
          </tbody>
        </table>
      }
    </section>
  `,
  styleUrl: './financeiro.scss',
})
export class CalculadoraPage {
  private readonly financeiro = inject(FinanceiroService);

  protected readonly rotuloOpcao = rotuloOpcao;
  protected readonly resumoParcelas = resumoParcelas;
  protected readonly simulacao = signal<SimulacaoPagamento | null>(null);
  protected readonly erro = signal<string | null>(null);
  protected readonly calculando = signal(false);
  protected valor = '';

  protected calcular(): void {
    const numero = lerValor(this.valor);
    if (numero === null) {
      this.erro.set('Informe um valor maior que zero, com até 2 casas decimais (ex.: 1.250,00).');
      return;
    }
    this.calculando.set(true);
    this.erro.set(null);
    this.financeiro.simular(numero).subscribe({
      next: (s) => {
        this.calculando.set(false);
        this.simulacao.set(s);
      },
      error: (e: unknown) => {
        this.calculando.set(false);
        this.erro.set(mensagemDeErro(e));
      },
    });
  }
}

/** "1.250,50", "1250,5", "1250.50" ou "1250" → 1250.5; inválido, zero ou com mais de 2 casas → null. */
export function lerValor(texto: string): number | null {
  let t = texto.trim().replace(/^R\$\s*/, '');
  if (t.includes(',')) {
    t = t.replace(/\./g, '').replace(',', '.');
  }
  if (!/^\d+(\.\d{1,2})?$/.test(t)) return null;
  const numero = Number(t);
  return numero > 0 ? numero : null;
}
