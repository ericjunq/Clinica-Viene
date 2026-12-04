import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Observable, forkJoin } from 'rxjs';
import { CategoriaProcedimento } from '../../core/models/agenda.model';
import { mensagemDeErro } from '../../core/models/erro.model';
import {
  ConfiguracaoFinanceira,
  FORMAS,
  FormaPagamento,
  LinhaTaxa,
  ModoCalculo,
  MomentoRepasseCarne,
  Repasse,
  ROTULO_FORMA,
  Taxa,
  linhasDeTaxa,
  rotuloTaxa,
} from '../../core/models/financeiro.model';
import { ROTULO_AREA } from '../../core/models/paciente.model';
import { AgendaService } from '../../core/services/agenda.service';
import { FinanceiroService } from '../../core/services/financeiro.service';
import { hojeNaClinica } from '../agenda/calendario';
import '../../core/locale-pt-br';

interface LinhaRepasse {
  categoria: CategoriaProcedimento;
  vigente: Repasse | null;
  agendada: Repasse | null;
}

/**
 * Configurações do financeiro (D-126) — só MASTER e DEV: taxas por forma/parcelas, % de repasse por categoria e
 * configurações gerais. Mudar = nova vigência a partir de uma data (nunca retroativa); o passado não muda.
 */
@Component({
  selector: 'app-financeiro-config',
  imports: [
    DatePipe,
    DecimalPipe,
    FormsModule,
    MatButtonModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  templateUrl: './financeiro-config.component.html',
  styleUrls: ['./configuracoes.scss', './financeiro-config.component.scss'],
})
export class FinanceiroConfigComponent implements OnInit {
  private readonly financeiro = inject(FinanceiroService);
  private readonly agenda = inject(AgendaService);
  private readonly avisos = inject(MatSnackBar);

  protected readonly formas = FORMAS;
  protected readonly rotuloForma = ROTULO_FORMA;
  protected readonly rotuloTaxa = rotuloTaxa;
  protected readonly rotuloArea = ROTULO_AREA;
  protected readonly parcelasCredito = Array.from({ length: 12 }, (_, i) => i + 1);

  private readonly taxas = signal<Taxa[]>([]);
  private readonly repasses = signal<Repasse[]>([]);
  private readonly categorias = signal<CategoriaProcedimento[]>([]);
  protected readonly geral = signal<ConfiguracaoFinanceira | null>(null);
  protected readonly erro = signal<string | null>(null);
  protected readonly ocupado = signal(false);

  protected readonly linhasTaxa = computed<LinhaTaxa[]>(() => linhasDeTaxa(this.taxas()));
  protected readonly linhasRepasse = computed<LinhaRepasse[]>(() =>
    this.categorias()
      .filter((c) => c.ativa)
      .map((categoria) => {
        const daCategoria = this.repasses().filter((r) => r.categoriaId === categoria.id);
        const agendadas = daCategoria
          .filter((r) => r.situacao === 'AGENDADA')
          .sort((a, b) => a.vigenciaInicio.localeCompare(b.vigenciaInicio));
        return {
          categoria,
          vigente: daCategoria.find((r) => r.situacao === 'VIGENTE') ?? null,
          agendada: agendadas[0] ?? null,
        };
      }),
  );

  protected geralForm = {
    limiteDescontoPercentual: 10,
    modoCalculo: 'GARANTIR_LIQUIDO' as ModoCalculo,
    momentoRepasseCarne: 'CONFORME_PAGAMENTO' as MomentoRepasseCarne,
    jurosCarneMensal: 0,
    adminPodeEstornar: false,
  };

  protected taxaForm = {
    forma: 'CREDITO' as FormaPagamento,
    parcelas: 1,
    percentual: 0,
    valorFixo: 0,
    provedor: '',
    vigenciaInicio: hojeNaClinica(),
  };

  protected repasseForm = {
    categoriaId: '',
    percentualProfissional: 50,
    vigenciaInicio: hojeNaClinica(),
  };

  ngOnInit(): void {
    this.carregar();
  }

  protected carregarExemplo(): void {
    this.executar(
      this.financeiro.carregarExemplo(),
      'Exemplo carregado. Revise as taxas e os repasses.',
    );
  }

  protected salvarGeral(): void {
    this.executar(
      this.financeiro.salvarGeral({ ...this.geralForm }),
      'Configurações gerais salvas.',
    );
  }

  /** Preenche o formulário para uma nova vigência da taxa escolhida. */
  protected alterarTaxa(linha: LinhaTaxa): void {
    const base = linha.agendada ?? linha.vigente;
    this.taxaForm = {
      forma: linha.forma,
      parcelas: linha.parcelas,
      percentual: base?.percentual ?? 0,
      valorFixo: base?.valorFixo ?? 0,
      provedor: base?.provedor ?? '',
      vigenciaInicio: hojeNaClinica(),
    };
  }

  protected mudouForma(forma: FormaPagamento): void {
    this.taxaForm.forma = forma;
    if (forma !== 'CREDITO') this.taxaForm.parcelas = 1;
  }

  protected salvarTaxa(): void {
    const t = this.taxaForm;
    this.executar(
      this.financeiro.criarTaxa({
        forma: t.forma,
        parcelas: t.forma === 'CREDITO' ? t.parcelas : 1,
        percentual: Number(t.percentual),
        valorFixo: Number(t.valorFixo) || 0,
        provedor: t.provedor.trim() || null,
        vigenciaInicio: t.vigenciaInicio,
      }),
      'Taxa salva.',
    );
  }

  protected alterarRepasse(linha: LinhaRepasse): void {
    this.repasseForm = {
      categoriaId: linha.categoria.id,
      percentualProfissional: (linha.agendada ?? linha.vigente)?.percentualProfissional ?? 50,
      vigenciaInicio: hojeNaClinica(),
    };
  }

  protected salvarRepasse(): void {
    const r = this.repasseForm;
    if (!r.categoriaId) {
      this.erro.set('Escolha a categoria.');
      return;
    }
    this.executar(
      this.financeiro.criarRepasse(
        r.categoriaId,
        Number(r.percentualProfissional),
        r.vigenciaInicio,
      ),
      'Repasse salvo.',
    );
  }

  private executar(pedido: Observable<unknown>, sucesso: string): void {
    this.ocupado.set(true);
    this.erro.set(null);
    pedido.subscribe({
      next: () => {
        this.ocupado.set(false);
        this.avisos.open(sucesso, 'OK', { duration: 3000 });
        this.carregar();
      },
      error: (e: unknown) => {
        this.ocupado.set(false);
        this.erro.set(mensagemDeErro(e));
      },
    });
  }

  private carregar(): void {
    forkJoin({
      taxas: this.financeiro.taxas(),
      repasses: this.financeiro.repasses(),
      geral: this.financeiro.geral(),
      categorias: this.agenda.categorias(),
    }).subscribe({
      next: ({ taxas, repasses, geral, categorias }) => {
        this.taxas.set(taxas);
        this.repasses.set(repasses);
        this.categorias.set(categorias);
        this.geral.set(geral);
        this.geralForm = {
          limiteDescontoPercentual: geral.limiteDescontoPercentual,
          modoCalculo: geral.modoCalculo,
          momentoRepasseCarne: geral.momentoRepasseCarne,
          jurosCarneMensal: geral.jurosCarneMensal,
          adminPodeEstornar: geral.adminPodeEstornar,
        };
      },
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
  }
}
