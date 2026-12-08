import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, WritableSignal, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { salvarArquivo } from '../../core/arquivo';
import '../../core/locale-pt-br';
import { mensagemDeErro } from '../../core/models/erro.model';
import {
  AcertoRepasse,
  ROTULO_MOMENTO_REPASSE,
  RepassesDoProfissional,
  rotuloTaxa,
} from '../../core/models/financeiro.model';
import { FinanceiroService } from '../../core/services/financeiro.service';

/**
 * "Meus repasses" do profissional (D-142): o quanto tem a receber pelos procedimentos que fez, o que já foi liberado e
 * pago, e o recibo de cada acerto. Só os dele — o backend nunca devolve os de outro profissional.
 */
@Component({
  selector: 'app-meus-repasses-page',
  imports: [DatePipe, DecimalPipe, MatButtonModule, MatIconModule],
  template: `
    <h1>Meus repasses</h1>
    @if (erro(); as e) {
      <p class="alerta erro" role="alert">{{ e }}</p>
    }
    @if (dados(); as d) {
      <section class="cartao">
        <p class="nota">
          O seu percentual incide sobre o valor cheio de cada procedimento. PIX, dinheiro e cartão
          liberam na hora; boleto e carnê, conforme a configuração da clínica. A clínica paga o que
          está liberado nos acertos.
        </p>
        <dl class="numeros" data-testid="meus-repasses-resumo">
          <div>
            <dt>Total dos procedimentos</dt>
            <dd>R$ {{ d.resumo.devido | number: '1.2-2' : 'pt-BR' }}</dd>
          </div>
          <div>
            <dt>Aguardando o paciente pagar</dt>
            <dd>R$ {{ d.resumo.aguardando | number: '1.2-2' : 'pt-BR' }}</dd>
          </div>
          <div>
            <dt>Liberado</dt>
            <dd>R$ {{ d.resumo.liberado | number: '1.2-2' : 'pt-BR' }}</dd>
          </div>
          <div>
            <dt>Já recebido</dt>
            <dd>R$ {{ d.resumo.pago | number: '1.2-2' : 'pt-BR' }}</dd>
          </div>
          <div>
            <dt>A receber no próximo acerto</dt>
            <dd class="forte" data-testid="a-receber">
              R$ {{ (d.resumo.aPagar > 0 ? d.resumo.aPagar : 0) | number: '1.2-2' : 'pt-BR' }}
            </dd>
          </div>
        </dl>
        @if (d.resumo.aPagar < 0) {
          <p class="nota">
            Um pagamento já repassado foi estornado ao paciente: R$
            {{ -d.resumo.aPagar | number: '1.2-2' : 'pt-BR' }} serão descontados dos próximos
            repasses.
          </p>
        }
      </section>

      <section class="cartao">
        <h2>Procedimentos</h2>
        <table class="tabela">
          <thead>
            <tr>
              <th>Paciente / procedimento</th>
              <th>Pagamento</th>
              <th class="num">%</th>
              <th class="num">Repasse</th>
              <th class="num">Liberado</th>
              <th class="num">Recebido</th>
            </tr>
          </thead>
          <tbody>
            @for (x of d.repasses; track x.id) {
              <tr [class.cancelado]="x.situacao === 'CANCELADO'">
                <td>
                  {{ x.pacienteNome }}
                  <div class="nota">
                    {{ x.categoriaNome }} · {{ x.criadoEm | date: 'dd/MM/yyyy' : '-0300' }}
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
            } @empty {
              <tr>
                <td colspan="6" class="nota">Nenhum repasse ainda.</td>
              </tr>
            }
          </tbody>
        </table>
      </section>

      <section class="cartao">
        <h2>Acertos</h2>
        @for (a of d.acertos; track a.id) {
          <div class="acerto" data-testid="meu-acerto">
            <div>
              R$ {{ a.valor | number: '1.2-2' : 'pt-BR' }} em
              {{ a.registradoEm | date: 'dd/MM/yyyy HH:mm' : '-0300' }}
              @if (a.observacao) {
                <div class="nota">{{ a.observacao }}</div>
              }
            </div>
            <button mat-stroked-button type="button" (click)="recibo(a)" [disabled]="baixando()">
              <mat-icon fontSet="material-symbols-outlined">download</mat-icon>
              Recibo (PDF)
            </button>
          </div>
        } @empty {
          <p class="nota">Nenhum acerto ainda.</p>
        }
      </section>
    }
  `,
  styleUrl: './financeiro.scss',
})
export class MeusRepassesPage implements OnInit {
  private readonly financeiro = inject(FinanceiroService);

  protected readonly momento = ROTULO_MOMENTO_REPASSE;
  protected readonly rotuloTaxa = rotuloTaxa;
  protected readonly dados = signal<RepassesDoProfissional | null>(null);
  protected readonly erro = signal<string | null>(null);
  protected readonly baixando = signal(false);

  ngOnInit(): void {
    this.financeiro.meusRepasses().subscribe({
      next: (d) => this.dados.set(d),
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
  }

  protected recibo(a: AcertoRepasse): void {
    baixarRecibo(this.financeiro, a, this.baixando, this.erro);
  }
}

/** Baixa o recibo do acerto (usado aqui e na tela de repasses do MASTER). */
export function baixarRecibo(
  financeiro: FinanceiroService,
  a: AcertoRepasse,
  baixando: WritableSignal<boolean>,
  erro: WritableSignal<string | null>,
): void {
  if (baixando()) return;
  baixando.set(true);
  financeiro.reciboAcerto(a.id).subscribe({
    next: (pdf) => {
      baixando.set(false);
      salvarArquivo(pdf, `recibo-repasse-${a.registradoEm.slice(0, 10)}.pdf`);
    },
    error: (e: unknown) => {
      baixando.set(false);
      erro.set(mensagemDeErro(e));
    },
  });
}
