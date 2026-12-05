import { Component, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MetodoAssinatura } from '../../core/models/cadastro.model';
import { mensagemDeErro } from '../../core/models/erro.model';
import {
  AssinaturaPaciente,
  DECLARACAO_PROCEDIMENTO,
  RegistroAtendimento,
} from '../../core/models/prontuario.model';
import { ProntuarioService } from '../../core/services/prontuario.service';
import { QuadroAssinaturaComponent } from '../../shared/assinatura/quadro-assinatura.component';

/**
 * Assinatura do paciente no registro com procedimentos, na hora (D-135, D-136): o profissional passa o aparelho, o
 * paciente (ou o responsável, se menor) confere os procedimentos e assina — desenhando ou digitando o nome. Mostra só
 * os procedimentos, não as anotações clínicas.
 */
@Component({
  selector: 'app-assinatura-paciente',
  imports: [
    FormsModule,
    MatButtonModule,
    MatButtonToggleModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatInputModule,
    QuadroAssinaturaComponent,
  ],
  template: `
    <section class="cartao assinatura-paciente" data-testid="assinatura-paciente">
      <h2>Assinatura do paciente</h2>
      <p>
        Entregue o aparelho ao paciente — ou ao responsável legal, se for menor de idade — para
        conferir e assinar.
      </p>
      <h3>Procedimentos realizados</h3>
      <ul>
        @for (p of registro().conteudo?.procedimentos ?? []; track $index) {
          <li>
            {{ p.categoriaNome }} — {{ p.descricao }}
            @if (p.denteRegiao) {
              ({{ p.denteRegiao }})
            }
          </li>
        }
      </ul>

      <mat-button-toggle-group
        class="metodos"
        [value]="metodo()"
        (change)="metodo.set($event.value)"
        aria-label="Como assinar"
      >
        <mat-button-toggle value="DESENHO">Desenhar</mat-button-toggle>
        <mat-button-toggle value="NOME_DIGITADO">Digitar o nome</mat-button-toggle>
      </mat-button-toggle-group>
      @if (metodo() === 'DESENHO') {
        <app-quadro-assinatura (assinatura)="desenho.set($event)" />
      } @else {
        <mat-form-field appearance="outline" class="largura-total">
          <mat-label>Nome completo de quem assina</mat-label>
          <input
            matInput
            id="nome-assinatura-paciente"
            [(ngModel)]="nomeDigitado"
            autocomplete="off"
          />
          <mat-hint>Paciente: {{ pacienteNome() }} (se for menor, o nome do responsável)</mat-hint>
        </mat-form-field>
      }

      <mat-checkbox
        id="declaracao-procedimento"
        [checked]="declaracao()"
        (change)="declaracao.set($event.checked)"
      >
        {{ textoDeclaracao }}
      </mat-checkbox>

      @if (erro(); as e) {
        <p class="alerta erro" role="alert">{{ e }}</p>
      }
      <p class="acoes">
        <button mat-button type="button" (click)="cancelado.emit()" [disabled]="ocupado()">
          Assinar depois
        </button>
        <button
          mat-flat-button
          id="assinar-procedimento"
          (click)="assinar()"
          [disabled]="!pronto() || ocupado()"
        >
          Assinar
        </button>
      </p>
    </section>
  `,
  styleUrl: './prontuario.page.scss',
})
export class AssinaturaPacienteComponent {
  private readonly servico = inject(ProntuarioService);

  readonly registro = input.required<RegistroAtendimento>();
  readonly pacienteNome = input.required<string>();
  readonly assinado = output<AssinaturaPaciente>();
  readonly cancelado = output<void>();

  protected readonly textoDeclaracao = DECLARACAO_PROCEDIMENTO;
  protected readonly metodo = signal<MetodoAssinatura>('DESENHO');
  protected readonly desenho = signal<string | null>(null);
  protected readonly declaracao = signal(false);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected nomeDigitado = '';

  protected pronto(): boolean {
    const assinatura = this.metodo() === 'DESENHO' ? !!this.desenho() : !!this.nomeDigitado.trim();
    return assinatura && this.declaracao();
  }

  protected assinar(): void {
    this.ocupado.set(true);
    this.erro.set(null);
    const assinatura =
      this.metodo() === 'DESENHO'
        ? { metodo: 'DESENHO' as const, imagem: this.desenho(), nomeDigitado: null }
        : {
            metodo: 'NOME_DIGITADO' as const,
            imagem: null,
            nomeDigitado: this.nomeDigitado.trim(),
          };
    this.servico.assinarRegistro(this.registro().id, assinatura, true).subscribe({
      next: (a) => {
        this.ocupado.set(false);
        this.assinado.emit(a);
      },
      error: (e: unknown) => {
        this.ocupado.set(false);
        this.erro.set(mensagemDeErro(e));
      },
    });
  }
}
