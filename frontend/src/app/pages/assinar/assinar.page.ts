import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCardModule } from '@angular/material/card';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { ActivatedRoute } from '@angular/router';
import { MetodoAssinatura } from '../../core/models/cadastro.model';
import { mensagemDeErro } from '../../core/models/erro.model';
import {
  AssinaturaPublicaService,
  ResumoAssinatura,
} from '../../core/services/assinatura-publica.service';
import { QuadroAssinaturaComponent } from '../../shared/assinatura/quadro-assinatura.component';
import { CpfMaskDirective } from '../../shared/cpf-mask/cpf-mask.directive';
import { LogoComponent } from '../../shared/logo/logo.component';
import { tokenDoFragmento } from '../../shared/token-do-link';

/**
 * Assinar o registro de procedimento depois, pelo link (D-137) — alternativa para quando não deu na hora (D-135). O
 * token vem depois do #; a página pede o CPF de quem assina, mostra só os procedimentos e colhe a assinatura.
 */
@Component({
  selector: 'app-assinar-page',
  imports: [
    FormsModule,
    ReactiveFormsModule,
    MatButtonModule,
    MatButtonToggleModule,
    MatCardModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatInputModule,
    CpfMaskDirective,
    LogoComponent,
    QuadroAssinaturaComponent,
  ],
  templateUrl: './assinar.page.html',
  styleUrl: '../pagina-publica.scss',
})
export class AssinarPage implements OnInit {
  private readonly servico = inject(AssinaturaPublicaService);
  private readonly rota = inject(ActivatedRoute);

  protected token: string | null = null;
  protected readonly resumo = signal<ResumoAssinatura | null>(null);
  protected readonly assinado = signal(false);
  protected readonly enviando = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly metodo = signal<MetodoAssinatura>('DESENHO');
  protected readonly desenho = signal<string | null>(null);
  protected readonly declaracao = signal(false);
  protected nomeDigitado = '';
  protected readonly cpf = inject(FormBuilder).nonNullable.control('', [
    Validators.required,
    Validators.pattern(/^\d{3}\.?\d{3}\.?\d{3}-?\d{2}$/),
  ]);

  ngOnInit(): void {
    this.token = tokenDoFragmento(this.rota.snapshot.fragment);
    history.replaceState(history.state, '', '/assinar');
    if (!this.token) {
      this.erro.set('Link incompleto. Abra o link exatamente como recebeu.');
    }
  }

  protected conferir(): void {
    if (!this.token || this.cpf.invalid || this.enviando()) {
      this.cpf.markAsTouched();
      return;
    }
    this.enviando.set(true);
    this.erro.set(null);
    this.servico.resumo(this.token, this.cpf.value).subscribe({
      next: (r) => {
        this.resumo.set(r);
        this.enviando.set(false);
      },
      error: (e: unknown) => {
        this.erro.set(mensagemDeErro(e));
        this.enviando.set(false);
      },
    });
  }

  protected pronto(): boolean {
    const assinatura = this.metodo() === 'DESENHO' ? !!this.desenho() : !!this.nomeDigitado.trim();
    return assinatura && this.declaracao() && !this.enviando();
  }

  protected assinar(): void {
    if (!this.token || !this.pronto()) {
      return;
    }
    this.enviando.set(true);
    this.erro.set(null);
    const assinatura =
      this.metodo() === 'DESENHO'
        ? { metodo: 'DESENHO' as const, imagem: this.desenho(), nomeDigitado: null }
        : {
            metodo: 'NOME_DIGITADO' as const,
            imagem: null,
            nomeDigitado: this.nomeDigitado.trim(),
          };
    this.servico.assinar(this.token, this.cpf.value, assinatura).subscribe({
      next: () => {
        this.assinado.set(true);
        this.resumo.set(null);
        this.token = null;
        this.enviando.set(false);
      },
      error: (e: unknown) => {
        this.erro.set(mensagemDeErro(e));
        this.enviando.set(false);
      },
    });
  }
}
