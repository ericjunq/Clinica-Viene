import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { mensagemDeErro } from '../../core/models/erro.model';
import { ROTULO_AREA } from '../../core/models/paciente.model';
import {
  AcessoEmergencia,
  CAMPOS_REGISTRO,
  CamposProntuario,
  ConfiguracaoProntuario,
  problemasDaConfiguracao,
} from '../../core/models/prontuario.model';
import { AreaAtuacao } from '../../core/models/usuario.model';
import { ProntuarioService } from '../../core/services/prontuario.service';

/**
 * Configuração do prontuário por área (D-116, D-120): campos pré-definidos do registro de atendimento, aviso de
 * sigilo reforçado e acesso de emergência. Cada "Salvar" cria uma nova versão; registros já feitos guardam os campos
 * que valiam na hora.
 */
@Component({
  selector: 'app-prontuario-config',
  imports: [
    DatePipe,
    FormsModule,
    MatButtonModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatSelectModule,
  ],
  template: `
    <section class="cartao">
      <p class="nota">
        Escolha o que o profissional preenche ao registrar um atendimento em cada área. Mudar aqui
        vale para os próximos registros — os já feitos não mudam.
      </p>
      <div class="barra">
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Área</mat-label>
          <mat-select id="prontuario-area" [ngModel]="area()" (ngModelChange)="selecionar($event)">
            @for (a of areas; track a) {
              <mat-option [value]="a">{{ rotuloArea[a] }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        @if (exemplos()[area()]; as exemplo) {
          <button mat-stroked-button (click)="aplicar(exemplo)" [disabled]="ocupado()">
            Usar o exemplo de {{ rotuloArea[area()] }}
          </button>
        }
      </div>
      @if (atual(); as c) {
        <p class="nota" data-testid="situacao-prontuario">
          @if (c.configurada) {
            Configuração salva em {{ c.atualizadaEm | date: 'dd/MM/yyyy HH:mm' : '-0300' }}.
          } @else {
            Área ainda não configurada: por enquanto o registro pede só o resumo/evolução, sem
            acesso de emergência.
          }
        </p>
      }

      <h3>Campos do registro de atendimento</h3>
      <div class="opcoes">
        @for (c of camposRegistro; track c.chave) {
          <mat-checkbox
            [checked]="campos()[c.chave]"
            [disabled]="c.chave === 'denteRegiao' && !campos().procedimentos"
            (change)="alterar(c.chave, $event.checked)"
          >
            {{ c.rotulo }}
            @if (c.dica) {
              <span class="nota">({{ c.dica }})</span>
            }
          </mat-checkbox>
        }
      </div>

      <h3>Regras da área</h3>
      <div class="opcoes">
        <mat-checkbox
          [checked]="campos().sigiloReforcado"
          (change)="alterar('sigiloReforcado', $event.checked)"
        >
          Aviso de sigilo reforçado ao registrar
        </mat-checkbox>
        @if (campos().sigiloReforcado && atual(); as c) {
          <p class="nota citacao">"{{ c.textoSigilo }}"</p>
        }
        <mat-checkbox
          [checked]="campos().emergenciaPermitida"
          (change)="alterar('emergenciaPermitida', $event.checked)"
        >
          Permitir acesso de emergência ao prontuário
        </mat-checkbox>
        <p class="nota">
          Só profissionais, com justificativa, por tempo limitado e com aviso ao MASTER — tudo
          registrado.
        </p>
        @if (campos().emergenciaPermitida && area() === 'PSICOLOGIA') {
          <p class="alerta" role="alert" data-testid="aviso-emergencia-psicologia">
            Atenção: na psicologia o sigilo tem regras próprias do conselho (CFP). Recomendado
            manter o acesso de emergência desligado até o advogado validar.
          </p>
        }
      </div>

      @for (p of problemas(); track p) {
        <p class="alerta erro" role="alert">{{ p }}</p>
      }
      @if (erro(); as e) {
        <p class="alerta erro" role="alert">{{ e }}</p>
      }
      <div class="barra">
        <button
          mat-flat-button
          id="salvar-prontuario"
          (click)="salvar()"
          [disabled]="ocupado() || problemas().length > 0 || !alterado()"
        >
          Salvar
        </button>
        @if (alterado()) {
          <button mat-button (click)="desfazer()" [disabled]="ocupado()">
            Desfazer alterações
          </button>
        }
      </div>
    </section>

    <section class="cartao" data-testid="acessos-emergencia">
      <h3>Acessos de emergência (últimos 90 dias)</h3>
      <p class="nota">
        Quem abriu, de qual paciente e até quando. A justificativa fica guardada (cifrada) para
        auditoria — pode conter dado clínico, por isso não aparece aqui.
      </p>
      <ul class="lista">
        @for (a of acessosEmergencia(); track a.id) {
          <li>
            <span>
              {{ a.inicio | date: 'dd/MM/yyyy HH:mm' : '-0300' }} · {{ a.profissionalNome }} →
              {{ a.pacienteNome }}
            </span>
            <span class="etiqueta" [class.ativo]="a.vigente" [class.inativo]="!a.vigente">{{
              a.vigente ? 'vigente até ' + (a.fim | date: 'dd/MM HH:mm' : '-0300') : 'encerrado'
            }}</span>
          </li>
        } @empty {
          <li class="nota">Nenhum acesso de emergência.</li>
        }
      </ul>
    </section>
  `,
  styleUrl: './configuracoes.scss',
})
export class ProntuarioConfigComponent implements OnInit {
  private readonly prontuario = inject(ProntuarioService);
  private readonly avisos = inject(MatSnackBar);

  protected readonly rotuloArea = ROTULO_AREA;
  protected readonly areas = Object.keys(ROTULO_AREA) as AreaAtuacao[];
  protected readonly camposRegistro = CAMPOS_REGISTRO;

  private readonly todas = signal<ConfiguracaoProntuario[]>([]);
  protected readonly exemplos = signal<Partial<Record<AreaAtuacao, CamposProntuario>>>({});
  protected readonly area = signal<AreaAtuacao>('ODONTOLOGIA');
  protected readonly atual = computed(
    () => this.todas().find((c) => c.area === this.area()) ?? null,
  );
  /** O que está na tela (pode estar diferente do salvo). */
  protected readonly campos = signal<CamposProntuario>(vazio());
  protected readonly problemas = computed(() => problemasDaConfiguracao(this.campos()));
  protected readonly alterado = computed(() => {
    const salvo = this.atual();
    return !salvo || !salvo.configurada || !iguais(salvo.campos, this.campos());
  });
  protected readonly erro = signal<string | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly acessosEmergencia = signal<AcessoEmergencia[]>([]);

  ngOnInit(): void {
    this.carregar();
    this.prontuario.acessosEmergencia().subscribe({
      next: (lista) => this.acessosEmergencia.set(lista),
      error: () => this.acessosEmergencia.set([]),
    });
    this.prontuario.exemplosConfiguracao().subscribe({
      next: (e) => this.exemplos.set(e),
      error: () => this.exemplos.set({}),
    });
  }

  protected selecionar(area: AreaAtuacao): void {
    this.area.set(area);
    this.erro.set(null);
    this.desfazer();
  }

  protected alterar(chave: keyof CamposProntuario, valor: boolean): void {
    this.campos.update((c) => {
      const novo = { ...c, [chave]: valor };
      if (chave === 'procedimentos' && !valor) {
        novo.denteRegiao = false;
      }
      return novo;
    });
  }

  protected aplicar(exemplo: CamposProntuario): void {
    this.campos.set({ ...exemplo });
  }

  protected desfazer(): void {
    this.campos.set({ ...(this.atual()?.campos ?? vazio()) });
  }

  protected salvar(): void {
    this.ocupado.set(true);
    this.erro.set(null);
    this.prontuario.salvarConfiguracao(this.area(), this.campos()).subscribe({
      next: (salva) => {
        this.ocupado.set(false);
        this.todas.update((lista) => lista.map((c) => (c.area === salva.area ? salva : c)));
        this.desfazer();
        this.avisos.open('Configuração do prontuário salva.', 'OK', { duration: 3000 });
      },
      error: (e: unknown) => {
        this.ocupado.set(false);
        this.erro.set(mensagemDeErro(e));
      },
    });
  }

  private carregar(): void {
    this.prontuario.configuracoes().subscribe({
      next: (lista) => {
        this.todas.set(lista);
        this.desfazer();
      },
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
  }
}

function vazio(): CamposProntuario {
  return {
    queixa: false,
    evolucao: true,
    conduta: false,
    procedimentos: false,
    denteRegiao: false,
    encaminhamento: false,
    sigiloReforcado: false,
    emergenciaPermitida: false,
  };
}

function iguais(a: CamposProntuario, b: CamposProntuario): boolean {
  return (Object.keys(a) as (keyof CamposProntuario)[]).every((k) => a[k] === b[k]);
}
