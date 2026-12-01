import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCardModule } from '@angular/material/card';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatExpansionModule } from '@angular/material/expansion';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatStepperModule } from '@angular/material/stepper';
import { ActivatedRoute } from '@angular/router';
import { Observable } from 'rxjs';
import {
  AssinaturaFicha,
  ConviteAberto,
  DadosCadastro,
  FichaAssinada,
  FichaCadastro,
  FormularioCadastro,
  MetodoAssinatura,
  PARENTESCOS,
  Parentesco,
  RespostaAnamnese,
  RevisaoCadastro,
} from '../../core/models/cadastro.model';
import { formatarEspera, mensagemDeErro } from '../../core/models/erro.model';
import { CadastroPublicoService } from '../../core/services/cadastro-publico.service';
import { CepService, cepCompleto, preencherVazios } from '../../core/services/cep.service';
import { CpfMaskDirective, formatarCpf } from '../../shared/cpf-mask/cpf-mask.directive';
import { QuadroAssinaturaComponent } from '../../shared/assinatura/quadro-assinatura.component';
import { LogoComponent } from '../../shared/logo/logo.component';
import { tokenDoFragmento } from '../../shared/token-do-link';
import {
  AnamneseFormComponent,
  pendentes,
  respostasPreenchidas,
  respostasVazias,
} from './anamnese-form.component';
import { pendenciasDaFicha } from './pendencias-ficha';

type Etapa =
  'carregando' | 'invalido' | 'codigo' | 'quiosque' | 'preenchendo' | 'revisado' | 'assinado';

/**
 * Cadastro do paciente pelo convite (CONTEXTO §4.2, D-091, D-100): confirma a identidade (código no e-mail
 * ou quiosque), confere os dados, responde a ficha de saúde e decide sobre os termos. Nada fica guardado no
 * navegador; a ficha só é gravada com a assinatura.
 */
@Component({
  selector: 'app-cadastro-page',
  imports: [
    FormsModule,
    ReactiveFormsModule,
    MatButtonModule,
    MatButtonToggleModule,
    MatCardModule,
    MatCheckboxModule,
    MatExpansionModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressSpinnerModule,
    MatSelectModule,
    MatStepperModule,
    CpfMaskDirective,
    LogoComponent,
    AnamneseFormComponent,
    QuadroAssinaturaComponent,
  ],
  templateUrl: './cadastro.page.html',
  styleUrls: ['../pagina-publica.scss', './cadastro.page.scss'],
})
export class CadastroPage implements OnInit, OnDestroy {
  private readonly cep = inject(CepService);
  private readonly servico = inject(CadastroPublicoService);
  private readonly rota = inject(ActivatedRoute);
  private readonly fb = inject(FormBuilder).nonNullable;

  protected readonly parentescos = PARENTESCOS;
  protected readonly etapa = signal<Etapa>('carregando');
  protected readonly erro = signal<string | null>(null);
  protected readonly enviando = signal(false);
  protected readonly convite = signal<ConviteAberto | null>(null);
  protected readonly codigoEnviadoPara = signal<string | null>(null);
  protected readonly avisoReenvio = signal<string | null>(null);
  protected readonly formulario = signal<FormularioCadastro | null>(null);
  protected readonly revisao = signal<RevisaoCadastro | null>(null);
  protected readonly fichaRevisada = signal<FichaCadastro | null>(null);
  protected readonly metodo = signal<MetodoAssinatura>('DESENHO');
  protected readonly desenho = signal<string | null>(null);
  protected readonly declaracao = signal(false);
  /** Validade escolhida (D-118): começa no padrão da clínica; o paciente pode escolher um prazo menor. */
  protected readonly validadeMeses = signal<number | null>(null);
  protected readonly assinada = signal<FichaAssinada | null>(null);
  protected readonly nomeDigitado = this.fb.control('', Validators.maxLength(150));

  /** Quem assina: o paciente ou, se menor, o responsável legal. */
  protected readonly signatario = computed(() => {
    const ficha = this.fichaRevisada();
    if (!ficha) {
      return '';
    }
    return this.revisao()?.peloResponsavel && ficha.dados.responsavel
      ? ficha.dados.responsavel.nomeCompleto
      : ficha.dados.nomeCompleto;
  });
  protected readonly mostrarPendentes = signal(false);
  protected respostas: Record<string, RespostaAnamnese> = {};
  protected decisoes: Record<string, boolean> = {};

  protected readonly codigo = this.fb.control('', [
    Validators.required,
    Validators.pattern(/^\d{6}$/),
  ]);

  protected readonly dados = this.fb.group({
    nomeCompleto: ['', [Validators.required, Validators.maxLength(150)]],
    cpf: [''],
    dataNascimento: ['', Validators.required],
    email: ['', [Validators.email, Validators.maxLength(254)]],
    telefone: ['', Validators.maxLength(20)],
    endereco: this.fb.group({
      cep: ['', [Validators.required, Validators.pattern(/^\d{5}-?\d{3}$/)]],
      logradouro: ['', [Validators.required, Validators.maxLength(150)]],
      numero: ['', [Validators.required, Validators.maxLength(20)]],
      complemento: ['', Validators.maxLength(80)],
      bairro: ['', [Validators.required, Validators.maxLength(80)]],
      cidade: ['', [Validators.required, Validators.maxLength(80)]],
      uf: ['', [Validators.required, Validators.pattern(/^[A-Za-z]{2}$/)]],
    }),
    responsavel: this.fb.group({
      nomeCompleto: ['', Validators.maxLength(150)],
      cpf: [''],
      parentesco: ['' as Parentesco | ''],
      telefone: ['', Validators.maxLength(20)],
      email: ['', [Validators.email, Validators.maxLength(254)]],
    }),
    comAcompanhante: [false],
    acompanhanteNome: ['', Validators.maxLength(150)],
    acompanhanteMotivo: ['', Validators.maxLength(300)],
  });

  protected readonly temResponsavel = computed(
    () => this.formulario()?.menorDeIdade === true || !!this.formulario()?.dados.responsavel,
  );

  ngOnInit(): void {
    const token = tokenDoFragmento(this.rota.snapshot.fragment);
    // tira o token da barra de endereço e do histórico
    history.replaceState(history.state, '', '/cadastro');
    if (!token) {
      this.invalido('Link de cadastro incompleto. Abra o link exatamente como recebeu.');
      return;
    }
    this.servico.usarConvite(token);
    this.servico.abrir().subscribe({
      next: (convite) => {
        this.convite.set(convite);
        this.etapa.set(convite.precisaCodigo ? 'codigo' : 'quiosque');
      },
      error: (e: unknown) => this.invalido(mensagemDeErro(e)),
    });
  }

  ngOnDestroy(): void {
    this.servico.encerrar();
  }

  protected enviarCodigo(): void {
    this.executar(this.servico.enviarCodigo(), (enviado) => {
      this.codigoEnviadoPara.set(enviado.emailMascarado);
      const espera = Math.max(0, (Date.parse(enviado.podeReenviarEm) - Date.now()) / 1000);
      this.erro.set(null);
      this.avisoReenvio.set(
        `Se não chegar, você pode pedir outro em ${formatarEspera(Math.ceil(espera))}.`,
      );
    });
  }

  protected confirmarCodigo(): void {
    if (this.codigo.invalid) {
      this.codigo.markAsTouched();
      return;
    }
    this.executar(this.servico.confirmarCodigo(this.codigo.value), () => this.carregarFormulario());
  }

  protected comecarNoQuiosque(): void {
    this.executar(this.servico.iniciarQuiosque(), () => this.carregarFormulario());
  }

  /** Confere a ficha inteira no servidor; tudo certo, segue para a assinatura. */
  protected revisar(): void {
    const f = this.formulario();
    if (!f) {
      return;
    }
    if (this.dados.invalid) {
      this.dados.markAllAsTouched();
      this.erro.set('Confira os campos destacados em "Seus dados".');
      return;
    }
    if (pendentes(f.anamnese.perguntas, this.respostas).length) {
      this.mostrarPendentes.set(true);
      this.erro.set('Ainda há perguntas da ficha de saúde sem resposta.');
      return;
    }
    if (!this.politicaAceita()) {
      this.erro.set('Para continuar, marque que leu a política de privacidade.');
      return;
    }
    const ficha = this.ficha(f);
    this.executar(this.servico.revisar(ficha), (revisao) => {
      this.revisao.set(revisao);
      this.fichaRevisada.set(ficha);
      this.etapa.set('revisado');
    });
  }

  /** Volta ao preenchimento para corrigir algo antes de assinar. */
  protected corrigir(): void {
    this.erro.set(null);
    this.etapa.set('preenchendo');
  }

  protected podeAssinar(): boolean {
    const assinatura =
      this.metodo() === 'DESENHO' ? !!this.desenho() : !!this.nomeDigitado.value.trim();
    return assinatura && this.declaracao() && !this.enviando();
  }

  protected assinar(): void {
    const ficha = this.fichaRevisada();
    if (!ficha || !this.podeAssinar()) {
      return;
    }
    const assinatura: AssinaturaFicha =
      this.metodo() === 'DESENHO'
        ? { metodo: 'DESENHO', imagem: this.desenho(), nomeDigitado: null }
        : { metodo: 'NOME_DIGITADO', imagem: null, nomeDigitado: this.nomeDigitado.value.trim() };
    const comValidade: FichaCadastro = { ...ficha, validadeMeses: this.validadeMeses() };
    this.executar(this.servico.assinar(comValidade, assinatura), (assinada) => {
      this.assinada.set(assinada);
      this.etapa.set('assinado');
      // nada do preenchimento fica na memória do aparelho (pode ser o quiosque da clínica)
      this.servico.encerrar();
      this.respostas = {};
      this.dados.reset();
      this.fichaRevisada.set(null);
      this.desenho.set(null);
    });
  }

  /**
   * O que ainda falta para conferir a ficha (Melhorias): "Conferir ficha" fica bloqueado enquanto houver pendência, e
   * a lista aparece logo abaixo do botão. O backend confere tudo de novo.
   */
  private ultimoCep: string | null = null;

  /** CEP completo (8 números): preenche rua, bairro, cidade e UF que estiverem vazios (D-119). */
  protected buscarCep(): void {
    const grupo = this.dados.get('endereco');
    const cep = cepCompleto(grupo?.get('cep')?.value);
    if (!grupo || !cep || cep === this.ultimoCep) return;
    this.ultimoCep = cep;
    this.cep.buscar(cep, true).subscribe((e) => e && preencherVazios(grupo, e));
  }

  protected pendenciasFicha(): string[] {
    const f = this.formulario();
    return f ? pendenciasDaFicha(f, this.dados.valid, this.respostas, this.decisoes) : [];
  }

  protected politicaAceita(): boolean {
    return (this.formulario()?.termos ?? [])
      .filter((t) => t.obrigatorio)
      .every((t) => this.decisoes[t.id]);
  }

  protected campoInvalido(caminho: string): boolean {
    const controle = this.dados.get(caminho);
    return !!controle && controle.invalid && controle.touched;
  }

  private carregarFormulario(): void {
    this.enviando.set(true);
    this.servico.formulario().subscribe({
      next: (f) => {
        this.preencher(f);
        this.formulario.set(f);
        this.validadeMeses.set(f.validade.padraoMeses);
        this.etapa.set('preenchendo');
        this.enviando.set(false);
      },
      error: (e: unknown) => {
        this.erro.set(mensagemDeErro(e));
        this.enviando.set(false);
      },
    });
  }

  private preencher(f: FormularioCadastro): void {
    const d = f.dados;
    this.dados.reset({
      nomeCompleto: d.nomeCompleto,
      cpf: d.cpf ? formatarCpf(d.cpf) : '',
      dataNascimento: d.dataNascimento,
      email: d.email ?? '',
      telefone: d.telefone ?? '',
      endereco: {
        cep: d.endereco?.cep ?? '',
        logradouro: d.endereco?.logradouro ?? '',
        numero: d.endereco?.numero ?? '',
        complemento: d.endereco?.complemento ?? '',
        bairro: d.endereco?.bairro ?? '',
        cidade: d.endereco?.cidade ?? '',
        uf: d.endereco?.uf ?? '',
      },
      responsavel: {
        nomeCompleto: d.responsavel?.nomeCompleto ?? '',
        cpf: d.responsavel?.cpf ? formatarCpf(d.responsavel.cpf) : '',
        parentesco: d.responsavel?.parentesco ?? '',
        telefone: d.responsavel?.telefone ?? '',
        email: d.responsavel?.email ?? '',
      },
      comAcompanhante: false,
      acompanhanteNome: '',
      acompanhanteMotivo: '',
    });
    const responsavel = this.dados.controls.responsavel.controls;
    if (f.menorDeIdade || d.responsavel) {
      responsavel.nomeCompleto.addValidators(Validators.required);
      responsavel.cpf.addValidators(Validators.required);
      responsavel.parentesco.addValidators(Validators.required);
    }
    this.respostas = respostasVazias(f.anamnese.perguntas);
    // consentimentos opcionais vêm desmarcados (D-093)
    this.decisoes = Object.fromEntries(f.termos.map((t) => [t.id, false]));
  }

  private ficha(f: FormularioCadastro): FichaCadastro {
    const v = this.dados.getRawValue();
    const vazio = (s: string) => (s.trim() ? s.trim() : null);
    const r = v.responsavel;
    const dados: DadosCadastro = {
      nomeCompleto: v.nomeCompleto.trim(),
      cpf: vazio(v.cpf),
      dataNascimento: v.dataNascimento,
      email: vazio(v.email),
      telefone: vazio(v.telefone),
      endereco: {
        cep: vazio(v.endereco.cep),
        logradouro: vazio(v.endereco.logradouro),
        numero: vazio(v.endereco.numero),
        complemento: vazio(v.endereco.complemento),
        bairro: vazio(v.endereco.bairro),
        cidade: vazio(v.endereco.cidade),
        uf: vazio(v.endereco.uf)?.toUpperCase() ?? null,
      },
      responsavel:
        this.temResponsavel() && r.parentesco
          ? {
              nomeCompleto: r.nomeCompleto.trim(),
              cpf: r.cpf,
              parentesco: r.parentesco,
              telefone: vazio(r.telefone),
              email: vazio(r.email),
            }
          : null,
    };
    return {
      dados,
      modeloAnamneseId: f.anamnese.id,
      respostas: respostasPreenchidas(this.respostas, f.anamnese.perguntas),
      termos: f.termos.map((t) => ({ termoVersaoId: t.id, aceito: !!this.decisoes[t.id] })),
      acompanhante:
        v.comAcompanhante && v.acompanhanteNome.trim()
          ? { nome: v.acompanhanteNome.trim(), motivo: vazio(v.acompanhanteMotivo) }
          : null,
    };
  }

  private executar<T>(chamada: Observable<T>, sucesso: (resultado: T) => void): void {
    if (this.enviando()) {
      return;
    }
    this.enviando.set(true);
    this.erro.set(null);
    chamada.subscribe({
      next: (resultado) => {
        this.enviando.set(false);
        sucesso(resultado);
      },
      error: (e: unknown) => {
        this.erro.set(mensagemDeErro(e));
        this.enviando.set(false);
      },
    });
  }

  private invalido(mensagem: string): void {
    this.erro.set(mensagem);
    this.etapa.set('invalido');
  }
}
