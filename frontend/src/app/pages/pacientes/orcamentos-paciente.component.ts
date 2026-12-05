import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Observable, forkJoin } from 'rxjs';
import '../../core/locale-pt-br';
import { CategoriaProcedimento, Profissional } from '../../core/models/agenda.model';
import { mensagemDeErro } from '../../core/models/erro.model';
import {
  ItemOrcamento,
  Orcamento,
  ROTULO_SITUACAO_DESCONTO,
  SimulacaoPagamento,
  TipoDesconto,
  previaDesconto,
  resumoParcelas,
  rotuloOpcao,
} from '../../core/models/financeiro.model';
import { AgendaService } from '../../core/services/agenda.service';
import { AuthService } from '../../core/services/auth.service';
import { FinanceiroService } from '../../core/services/financeiro.service';
import { PagamentosOrcamentoComponent } from './pagamentos-orcamento.component';
import { PedidosOrcamentoComponent } from './pedidos-orcamento.component';

interface FormItem {
  categoriaId: string;
  descricao: string;
  profissionalId: string;
  valorProcedimento: number | null;
  /** 'NENHUM' em vez de null: o seletor mostra "Sem desconto" escolhido (o rótulo não cobre o campo). */
  descontoTipo: TipoDesconto | 'NENHUM';
  desconto: number | null;
  descontoMotivo: string;
}

const ITEM_VAZIO: FormItem = {
  categoriaId: '',
  descricao: '',
  profissionalId: '',
  valorProcedimento: null,
  descontoTipo: 'NENHUM',
  desconto: null,
  descontoMotivo: '',
};

/**
 * Orçamentos do paciente (D-128): a recepção e o MASTER montam os itens (categoria da área do profissional, valor) e o
 * desconto com motivo. Acima do limite, o desconto espera o MASTER (que aprova/recusa aqui mesmo ou em Financeiro).
 * Fechado = aceito pelo paciente; não muda mais.
 */
@Component({
  selector: 'app-orcamentos-paciente',
  imports: [
    DatePipe,
    DecimalPipe,
    FormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatSelectModule,
    PagamentosOrcamentoComponent,
    PedidosOrcamentoComponent,
  ],
  templateUrl: './orcamentos-paciente.component.html',
  styleUrl: './orcamentos-paciente.component.scss',
})
export class OrcamentosPacienteComponent implements OnInit {
  private readonly financeiro = inject(FinanceiroService);
  private readonly agenda = inject(AgendaService);
  private readonly avisos = inject(MatSnackBar);
  private readonly usuario = inject(AuthService).usuario;

  readonly pacienteId = input.required<string>();

  protected readonly rotuloDesconto = ROTULO_SITUACAO_DESCONTO;
  protected readonly rotuloOpcao = rotuloOpcao;
  protected readonly resumoParcelas = resumoParcelas;
  /** Simulação de pagamento aberta por orçamento (D-129). */
  protected readonly simulacoes = signal<Record<string, SimulacaoPagamento>>({});
  protected readonly ehMaster = computed(() => this.usuario()?.perfil === 'MASTER');
  protected readonly orcamentos = signal<Orcamento[]>([]);
  protected readonly profissionais = signal<Profissional[]>([]);
  private readonly categorias = signal<CategoriaProcedimento[]>([]);
  protected readonly limite = signal(10);
  protected readonly erro = signal<string | null>(null);
  protected readonly ocupado = signal(false);

  /** Orçamento e item em edição: itemId null = item novo. */
  protected readonly editando = signal<{ orcamentoId: string; itemId: string | null } | null>(null);
  protected form: FormItem = { ...ITEM_VAZIO };
  protected readonly cancelando = signal<string | null>(null);
  protected motivoCancelamento = '';
  protected readonly recusando = signal<string | null>(null);
  protected respostaRecusa = '';

  ngOnInit(): void {
    forkJoin({
      profissionais: this.agenda.profissionais(),
      categorias: this.agenda.categorias(),
      geral: this.financeiro.geral(),
    }).subscribe({
      next: ({ profissionais, categorias, geral }) => {
        this.profissionais.set(profissionais);
        this.categorias.set(categorias.filter((c) => c.ativa));
        this.limite.set(geral.limiteDescontoPercentual);
      },
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
    this.carregar();
  }

  /** Categorias da área do profissional escolhido no formulário. */
  protected categoriasDoProfissional(): CategoriaProcedimento[] {
    const area = this.profissionais().find((p) => p.id === this.form.profissionalId)?.areaAtuacao;
    return this.categorias().filter((c) => c.areaAtuacao === area);
  }

  protected previa() {
    return previaDesconto(
      this.form.valorProcedimento ?? 0,
      this.form.descontoTipo === 'NENHUM' ? null : this.form.descontoTipo,
      this.form.desconto,
      this.limite(),
    );
  }

  protected novoOrcamento(): void {
    this.executar(
      this.financeiro.criarOrcamento(this.pacienteId(), null),
      'Orçamento criado.',
      (o) => this.abrirItem(o as Orcamento, null),
    );
  }

  protected abrirItem(o: Orcamento, item: ItemOrcamento | null): void {
    this.form = item
      ? {
          categoriaId: item.categoriaId,
          descricao: item.descricao ?? '',
          profissionalId: item.profissionalId,
          valorProcedimento: item.valorProcedimento,
          descontoTipo: item.descontoTipo ?? 'NENHUM',
          desconto:
            item.descontoTipo === 'PERCENTUAL' ? item.descontoPercentual : item.descontoInformado,
          descontoMotivo: item.descontoMotivo ?? '',
        }
      : { ...ITEM_VAZIO };
    this.erro.set(null);
    this.editando.set({ orcamentoId: o.id, itemId: item?.id ?? null });
  }

  protected mudouProfissional(id: string): void {
    this.form.profissionalId = id;
    this.form.categoriaId = '';
  }

  protected salvarItem(): void {
    const e = this.editando();
    const f = this.form;
    if (!e) return;
    if (!f.profissionalId || !f.categoriaId || !f.valorProcedimento) {
      this.erro.set('Escolha o profissional, a categoria e o valor.');
      return;
    }
    const tipo = f.descontoTipo === 'NENHUM' ? null : f.descontoTipo;
    const temDesconto = !!tipo && !!f.desconto && f.desconto > 0;
    if (temDesconto && !f.descontoMotivo.trim()) {
      this.erro.set('Informe o motivo do desconto.');
      return;
    }
    const item = {
      categoriaId: f.categoriaId,
      descricao: f.descricao.trim() || null,
      profissionalId: f.profissionalId,
      valorProcedimento: Number(f.valorProcedimento),
      descontoTipo: temDesconto ? tipo : null,
      desconto: temDesconto ? Number(f.desconto) : null,
      descontoMotivo: temDesconto ? f.descontoMotivo.trim() : null,
    };
    const pedido = e.itemId
      ? this.financeiro.alterarItem(e.orcamentoId, e.itemId, item)
      : this.financeiro.adicionarItem(e.orcamentoId, item);
    this.executar(pedido, 'Procedimento salvo.', () => this.editando.set(null));
  }

  protected removerItem(o: Orcamento, item: ItemOrcamento): void {
    if (!window.confirm(`Tirar "${item.categoriaNome}" do orçamento?`)) return;
    this.executar(this.financeiro.removerItem(o.id, item.id), 'Procedimento removido.');
  }

  protected aprovar(o: Orcamento, item: ItemOrcamento): void {
    this.executar(this.financeiro.decidirDesconto(o.id, item.id, true, null), 'Desconto aprovado.');
  }

  protected recusar(o: Orcamento, item: ItemOrcamento): void {
    this.executar(
      this.financeiro.decidirDesconto(o.id, item.id, false, this.respostaRecusa.trim() || null),
      'Desconto recusado.',
      () => this.recusando.set(null),
    );
  }

  protected fechar(o: Orcamento): void {
    if (
      !window.confirm(
        'Fechar o orçamento? Depois de fechado ele não muda mais (segue para o pagamento).',
      )
    )
      return;
    this.executar(this.financeiro.fecharOrcamento(o.id), 'Orçamento fechado.');
  }

  protected cancelar(o: Orcamento): void {
    if (!this.motivoCancelamento.trim()) {
      this.erro.set('Informe o motivo do cancelamento.');
      return;
    }
    this.executar(
      this.financeiro.cancelarOrcamento(o.id, this.motivoCancelamento.trim()),
      'Orçamento cancelado.',
      () => this.cancelando.set(null),
    );
  }

  /** Mostra (ou esconde) o total, a taxa e as parcelas de cada forma de pagamento — para o paciente decidir. */
  protected simular(o: Orcamento): void {
    if (this.simulacoes()[o.id]) {
      this.simulacoes.update((atual) => {
        const resto = { ...atual };
        delete resto[o.id];
        return resto;
      });
      return;
    }
    this.ocupado.set(true);
    this.erro.set(null);
    this.financeiro.simularOrcamento(o.id).subscribe({
      next: (s) => {
        this.ocupado.set(false);
        this.simulacoes.update((atual) => ({ ...atual, [o.id]: s }));
      },
      error: (e: unknown) => {
        this.ocupado.set(false);
        this.erro.set(mensagemDeErro(e));
      },
    });
  }

  private executar(
    pedido: Observable<unknown>,
    sucesso: string,
    depois?: (r: unknown) => void,
  ): void {
    this.ocupado.set(true);
    this.erro.set(null);
    pedido.subscribe({
      next: (r) => {
        this.ocupado.set(false);
        this.avisos.open(sucesso, 'OK', { duration: 3000 });
        depois?.(r);
        this.carregar();
      },
      error: (e: unknown) => {
        this.ocupado.set(false);
        this.erro.set(mensagemDeErro(e));
      },
    });
  }

  protected carregar(): void {
    this.financeiro.orcamentosDoPaciente(this.pacienteId()).subscribe({
      next: (lista) => {
        this.orcamentos.set(lista);
        // os itens podem ter mudado: a simulação antiga não vale mais
        this.simulacoes.set({});
      },
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
  }
}
