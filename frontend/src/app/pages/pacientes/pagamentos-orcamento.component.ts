import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Observable } from 'rxjs';
import '../../core/locale-pt-br';
import { mensagemDeErro } from '../../core/models/erro.model';
import {
  OpcaoPagamento,
  Pagamento,
  PagamentosOrcamento,
  ROTULO_SITUACAO_PAGAMENTO,
  ROTULO_SITUACAO_PARCELA,
  SimulacaoPagamento,
  andamentoParcelas,
  resumoParcelas,
  rotuloOpcao,
  rotuloPagamento,
} from '../../core/models/financeiro.model';
import { AuthService } from '../../core/services/auth.service';
import { FinanceiroService } from '../../core/services/financeiro.service';
import { hojeNaClinica } from '../agenda/calendario';

/**
 * Pagamentos de um orçamento fechado (D-130): pagamento misto (cada um cobre uma parte), escolhido a partir da
 * simulação; boleto/carnê com parcelas e recebimentos (valor maior = adiantamento, abate as últimas); cancelar (nada
 * recebido) ou estornar (o MASTER; a recepção só com a permissão ligada — D-131).
 */
@Component({
  selector: 'app-pagamentos-orcamento',
  imports: [
    DatePipe,
    DecimalPipe,
    FormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
  ],
  templateUrl: './pagamentos-orcamento.component.html',
  styleUrl: './pagamentos-orcamento.component.scss',
})
export class PagamentosOrcamentoComponent implements OnInit {
  private readonly financeiro = inject(FinanceiroService);
  private readonly avisos = inject(MatSnackBar);
  private readonly usuario = inject(AuthService).usuario;

  readonly orcamentoId = input.required<string>();

  protected readonly rotuloOpcao = rotuloOpcao;
  protected readonly rotuloPagamento = rotuloPagamento;
  protected readonly resumoParcelas = resumoParcelas;
  protected readonly andamentoParcelas = andamentoParcelas;
  protected readonly rotuloSituacao = ROTULO_SITUACAO_PAGAMENTO;
  protected readonly rotuloParcela = ROTULO_SITUACAO_PARCELA;
  protected readonly ehMaster = computed(() => this.usuario()?.perfil === 'MASTER');
  /** A recepção também estorna quando o MASTER liga a permissão (D-131). */
  protected readonly adminPodeEstornar = signal(false);
  protected readonly hoje = hojeNaClinica();

  protected readonly dados = signal<PagamentosOrcamento | null>(null);
  protected readonly erro = signal<string | null>(null);
  protected readonly ocupado = signal(false);

  // novo pagamento: valor → formas (simulação) → escolha → vencimento (boleto) → registrar
  protected readonly novo = signal(false);
  protected valor: number | null = null;
  protected readonly opcoes = signal<SimulacaoPagamento | null>(null);
  protected readonly escolhida = signal<OpcaoPagamento | null>(null);
  protected primeiroVencimento = '';

  // recebimento e cancelamento: id do pagamento com o formulário aberto
  protected readonly recebendo = signal<string | null>(null);
  protected valorRecebido: number | null = null;
  protected observacaoRecebimento = '';
  protected readonly cancelando = signal<string | null>(null);
  protected motivoCancelamento = '';

  ngOnInit(): void {
    this.financeiro.pagamentos(this.orcamentoId()).subscribe({
      next: (d) => this.dados.set(d),
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
    this.financeiro.geral().subscribe({
      next: (g) => this.adminPodeEstornar.set(g.adminPodeEstornar),
      error: () => this.adminPodeEstornar.set(false),
    });
  }

  protected abrirNovo(): void {
    this.valor = this.dados()?.semPagamento ?? null;
    this.opcoes.set(null);
    this.escolhida.set(null);
    this.primeiroVencimento = this.hoje;
    this.erro.set(null);
    this.novo.set(true);
  }

  protected verFormas(): void {
    const valor = Number(this.valor);
    if (!valor || valor <= 0) {
      this.erro.set('Informe o valor deste pagamento.');
      return;
    }
    this.escolhida.set(null);
    this.ocupado.set(true);
    this.erro.set(null);
    this.financeiro.simular(valor).subscribe({
      next: (s) => {
        this.ocupado.set(false);
        this.opcoes.set(s);
      },
      error: (e: unknown) => {
        this.ocupado.set(false);
        this.erro.set(mensagemDeErro(e));
      },
    });
  }

  protected registrar(): void {
    const op = this.escolhida();
    const s = this.opcoes();
    if (!op || !s) return;
    const boleto = op.forma === 'BOLETO';
    if (boleto && !this.primeiroVencimento) {
      this.erro.set('Informe o primeiro vencimento.');
      return;
    }
    this.executar(
      this.financeiro.registrarPagamento(this.orcamentoId(), {
        forma: op.forma,
        numeroParcelas: op.numeroParcelas,
        valor: s.base,
        primeiroVencimento: boleto ? this.primeiroVencimento : null,
      }),
      'Pagamento registrado.',
      () => this.novo.set(false),
    );
  }

  protected abrirRecebimento(p: Pagamento): void {
    const proxima = p.parcelas.find((x) => x.situacao === 'PENDENTE' || x.situacao === 'ATRASADA');
    this.valorRecebido = proxima
      ? Math.round((proxima.valor - proxima.valorPago) * 100) / 100
      : null;
    this.observacaoRecebimento = '';
    this.cancelando.set(null);
    this.recebendo.set(p.id);
  }

  protected receber(p: Pagamento): void {
    const valor = Number(this.valorRecebido);
    if (!valor || valor <= 0) {
      this.erro.set('Informe o valor recebido.');
      return;
    }
    this.executar(
      this.financeiro.receber(p.id, valor, this.observacaoRecebimento.trim() || null),
      'Recebimento registrado.',
      () => this.recebendo.set(null),
    );
  }

  protected abrirCancelamento(p: Pagamento): void {
    this.motivoCancelamento = '';
    this.recebendo.set(null);
    this.cancelando.set(p.id);
  }

  /** Estorno (já houve recebimento): o MASTER, ou a recepção com a permissão ligada (D-131). */
  protected podeCancelar(p: Pagamento): boolean {
    const ativo = p.situacao !== 'CANCELADO' && p.situacao !== 'ESTORNADO';
    return ativo && (p.valorRecebido === 0 || this.ehMaster() || this.adminPodeEstornar());
  }

  protected cancelar(p: Pagamento): void {
    if (!this.motivoCancelamento.trim()) {
      this.erro.set('Informe o motivo.');
      return;
    }
    this.executar(
      this.financeiro.cancelarPagamento(p.id, this.motivoCancelamento.trim()),
      p.valorRecebido > 0 ? 'Pagamento estornado.' : 'Pagamento cancelado.',
      () => this.cancelando.set(null),
    );
  }

  private executar(
    pedido: Observable<PagamentosOrcamento>,
    sucesso: string,
    depois: () => void,
  ): void {
    this.ocupado.set(true);
    this.erro.set(null);
    pedido.subscribe({
      next: (d) => {
        this.ocupado.set(false);
        this.dados.set(d);
        this.avisos.open(sucesso, 'OK', { duration: 3000 });
        depois();
      },
      error: (e: unknown) => {
        this.ocupado.set(false);
        this.erro.set(mensagemDeErro(e));
      },
    });
  }
}
