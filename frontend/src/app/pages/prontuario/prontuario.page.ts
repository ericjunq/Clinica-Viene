import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { CategoriaProcedimento } from '../../core/models/agenda.model';
import { mensagemDeErro } from '../../core/models/erro.model';
import { ROTULO_AREA } from '../../core/models/paciente.model';
import {
  AcessoClinico,
  LinkAssinatura,
  ProcedimentoEdicao,
  Prontuario,
  RegistroAtendimento,
  TEXTO_ALERTA_FICHA,
  montarRegistro,
  precisaCiencia,
  procedimentosDaConsulta,
  registroVazio,
} from '../../core/models/prontuario.model';
import { AgendaService } from '../../core/services/agenda.service';
import { ProntuarioService } from '../../core/services/prontuario.service';
import { AssinaturaPacienteComponent } from './assinatura-paciente.component';

/**
 * Prontuário do paciente para o profissional (D-121, D-122): alerta da ficha de saúde, registrar atendimento com os
 * campos da área (pré-preenchido pela consulta), histórico com adendos e, sem vínculo, o acesso de emergência. Toda
 * leitura é auditada no backend.
 */
@Component({
  selector: 'app-prontuario-page',
  imports: [
    AssinaturaPacienteComponent,
    DatePipe,
    FormsModule,
    RouterLink,
    MatButtonModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  templateUrl: './prontuario.page.html',
  styleUrl: './prontuario.page.scss',
})
export class ProntuarioPage implements OnInit {
  private readonly servico = inject(ProntuarioService);
  private readonly agenda = inject(AgendaService);
  private readonly avisos = inject(MatSnackBar);
  private readonly rota = inject(ActivatedRoute).snapshot;
  protected readonly pacienteId = this.rota.paramMap.get('id') ?? '';
  /** Consulta de onde o profissional veio: o registro fica ligado a ela e os itens viram procedimentos. */
  protected readonly agendamentoId = this.rota.queryParamMap.get('agendamento');

  protected readonly rotuloArea = ROTULO_AREA;
  protected readonly textoAlerta = TEXTO_ALERTA_FICHA;

  protected readonly acesso = signal<AcessoClinico | null>(null);
  protected readonly prontuario = signal<Prontuario | null>(null);
  protected readonly categorias = signal<CategoriaProcedimento[]>([]);
  protected readonly carregando = signal(true);
  protected readonly erro = signal<string | null>(null);
  protected readonly ocupado = signal(false);

  protected readonly campos = computed(() => this.prontuario()?.configuracao.campos ?? null);
  /** A consulta de onde veio já tem registro? (um por consulta) */
  protected readonly consultaJaRegistrada = computed(
    () =>
      !!this.agendamentoId &&
      (this.prontuario()?.registros.some((r) => r.agendamentoId === this.agendamentoId) ?? false),
  );

  // formulário do registro
  protected texto = { queixa: '', evolucao: '', conduta: '', encaminhamento: '' };
  protected readonly procedimentos = signal<ProcedimentoEdicao[]>([]);
  protected ciente = false;
  // emergência e adendos
  protected justificativa = '';
  protected readonly adendoAberto = signal<string | null>(null);
  /** Registro com procedimentos esperando a assinatura do paciente na tela (D-136). */
  protected readonly registroParaAssinar = signal<RegistroAtendimento | null>(null);
  /** Link para assinar depois (D-137): de qual registro está aberto e o que foi gerado. */
  protected readonly linkAberto = signal<string | null>(null);
  protected readonly linkGerado = signal<LinkAssinatura | null>(null);
  /** Envio dos procedimentos à recepção (D-140): de qual registro está aberto e o valor (opcional) de cada um. */
  protected readonly envioAberto = signal<string | null>(null);
  protected valoresEnvio: (number | null)[] = [];
  protected textoAdendo = '';

  ngOnInit(): void {
    this.servico.acessoClinico(this.pacienteId).subscribe({
      next: (a) => {
        this.acesso.set(a);
        if (a.vinculado || a.emergenciaAte) {
          this.carregar(true);
        } else {
          this.carregando.set(false);
        }
      },
      error: (e: unknown) => this.falhou(e),
    });
  }

  protected precisaCiencia(): boolean {
    return precisaCiencia(
      this.procedimentos(),
      (id) => this.categorias().find((c) => c.id === id)?.codigo,
      this.prontuario()?.alertaFicha ?? null,
    );
  }

  protected adicionarProcedimento(): void {
    this.procedimentos.update((l) => [...l, { categoriaId: '', descricao: '', denteRegiao: '' }]);
  }

  protected removerProcedimento(i: number): void {
    this.procedimentos.update((l) => l.filter((_, j) => j !== i));
  }

  protected alterarProcedimento(i: number, mudanca: Partial<ProcedimentoEdicao>): void {
    this.procedimentos.update((l) => l.map((p, j) => (j === i ? { ...p, ...mudanca } : p)));
  }

  protected registrar(): void {
    const campos = this.campos();
    if (!campos) {
      return;
    }
    const pedido = montarRegistro(
      campos,
      this.texto,
      this.procedimentos(),
      this.consultaJaRegistrada() ? null : this.agendamentoId,
      this.precisaCiencia() && this.ciente,
    );
    if (registroVazio(pedido)) {
      this.erro.set('Preencha o registro do atendimento.');
      return;
    }
    if (pedido.procedimentos.some((p) => !p.descricao)) {
      this.erro.set('Descreva cada procedimento.');
      return;
    }
    if (this.precisaCiencia() && !this.ciente) {
      this.erro.set('Confirme que está ciente do alerta da ficha de saúde.');
      return;
    }
    if (
      !confirm(
        'Depois de registrado, o atendimento não pode ser alterado — correções só por adendo. Registrar?',
      )
    ) {
      return;
    }
    this.ocupado.set(true);
    this.erro.set(null);
    this.servico.registrar(this.pacienteId, pedido).subscribe({
      next: (registrado) => {
        this.ocupado.set(false);
        // com procedimentos, o paciente assina na hora (D-135)
        this.registroParaAssinar.set(registrado.pedeAssinaturaPaciente ? registrado : null);
        this.texto = { queixa: '', evolucao: '', conduta: '', encaminhamento: '' };
        this.procedimentos.set([]);
        this.ciente = false;
        this.avisos.open('Atendimento registrado.', 'OK', { duration: 3000 });
        this.carregar(false);
      },
      error: (e: unknown) => this.falhou(e),
    });
  }

  protected pacienteAssinou(): void {
    this.registroParaAssinar.set(null);
    this.avisos.open('Assinatura do paciente registrada.', 'OK', { duration: 3000 });
    this.carregar(false);
  }

  protected abrirEnvio(r: RegistroAtendimento): void {
    this.valoresEnvio = (r.conteudo?.procedimentos ?? []).map(() => null);
    this.envioAberto.set(r.id);
  }

  protected enviarARecepcao(r: RegistroAtendimento): void {
    const valores = this.valoresEnvio.map((v) => (v && v > 0 ? Number(v).toFixed(2) : null));
    this.ocupado.set(true);
    this.erro.set(null);
    this.servico.enviarPedidoOrcamento(r.id, valores).subscribe({
      next: () => {
        this.ocupado.set(false);
        this.envioAberto.set(null);
        this.avisos.open('Procedimentos enviados à recepção.', 'OK', { duration: 3000 });
        this.carregar(false);
      },
      error: (e: unknown) => this.falhou(e),
    });
  }

  protected abrirLink(r: RegistroAtendimento): void {
    this.linkGerado.set(null);
    this.linkAberto.set(r.id);
  }

  protected gerarLink(r: RegistroAtendimento, enviarEmail: boolean): void {
    this.ocupado.set(true);
    this.erro.set(null);
    this.servico.linkAssinatura(r.id, enviarEmail).subscribe({
      next: (l) => {
        this.ocupado.set(false);
        this.linkGerado.set(l);
      },
      error: (e: unknown) => this.falhou(e),
    });
  }

  protected abrirAdendo(r: RegistroAtendimento): void {
    this.textoAdendo = '';
    this.adendoAberto.set(r.id);
  }

  protected salvarAdendo(r: RegistroAtendimento): void {
    const texto = this.textoAdendo.trim();
    if (!texto) {
      return;
    }
    this.ocupado.set(true);
    this.servico.adendo(r.id, texto).subscribe({
      next: () => {
        this.ocupado.set(false);
        this.adendoAberto.set(null);
        this.avisos.open('Adendo registrado.', 'OK', { duration: 3000 });
        this.carregar(false);
      },
      error: (e: unknown) => this.falhou(e),
    });
  }

  protected abrirEmergencia(): void {
    this.ocupado.set(true);
    this.erro.set(null);
    this.servico.abrirEmergencia(this.pacienteId, this.justificativa.trim()).subscribe({
      next: (a) => {
        this.ocupado.set(false);
        this.acesso.update((x) => (x ? { ...x, emergenciaAte: a.fim } : x));
        this.carregar(true);
      },
      error: (e: unknown) => this.falhou(e),
    });
  }

  /** @param preencher na primeira carga, os itens da consulta viram procedimentos */
  private carregar(preencher: boolean): void {
    this.servico.ler(this.pacienteId).subscribe({
      next: (p) => {
        this.prontuario.set(p);
        this.carregando.set(false);
        if (p.configuracao.campos.procedimentos && this.categorias().length === 0) {
          this.agenda.categorias(p.configuracao.area).subscribe({
            next: (c) => this.categorias.set(c),
            error: () => this.categorias.set([]),
          });
        }
        if (
          preencher &&
          this.agendamentoId &&
          p.configuracao.campos.procedimentos &&
          !this.consultaJaRegistrada()
        ) {
          this.agenda.agendamento(this.agendamentoId).subscribe({
            next: (a) => this.procedimentos.set(procedimentosDaConsulta(a.itens)),
            error: () => undefined,
          });
        }
      },
      error: (e: unknown) => this.falhou(e),
    });
  }

  private falhou(e: unknown): void {
    this.ocupado.set(false);
    this.carregando.set(false);
    this.erro.set(mensagemDeErro(e));
  }
}
