import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Observable } from 'rxjs';
import { mensagemDeErro } from '../../core/models/erro.model';
import {
  Perfil,
  SituacaoSolicitacaoMaster,
  SolicitacaoMaster,
  Usuario,
} from '../../core/models/usuario.model';
import { UsuarioService } from '../../core/services/usuario.service';
import { senhaForteValidator } from '../../core/validators/senha.validator';
import { CpfMaskDirective } from '../../shared/cpf-mask/cpf-mask.directive';

export const ROTULO_SITUACAO_SOLICITACAO: Record<SituacaoSolicitacaoMaster, string> = {
  PENDENTE: 'Aguardando o DEV',
  ATENDIDA: 'Atendida',
  RECUSADA: 'Recusada',
  CANCELADA: 'Cancelada',
};

/**
 * Solicitações de MASTER (D-114, D-117). Só o DEV cria ou promove MASTER: o MASTER pede aqui um novo MASTER ou a
 * promoção de um ADMIN (com justificativa) e acompanha; o DEV vê os pedidos e cria o MASTER (definindo a senha
 * provisória), aprova a promoção ou recusa.
 */
@Component({
  selector: 'app-solicitacoes-master',
  imports: [
    DatePipe,
    FormsModule,
    ReactiveFormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    CpfMaskDirective,
  ],
  templateUrl: './solicitacoes-master.component.html',
  styleUrl: './solicitacoes-master.component.scss',
})
export class SolicitacoesMasterComponent implements OnInit {
  private readonly usuarioService = inject(UsuarioService);
  private readonly avisos = inject(MatSnackBar);
  private readonly fb = inject(FormBuilder);

  /** Perfil de quem está na tela: MASTER pede; DEV atende. */
  readonly perfil = input.required<Perfil>();
  /** Usuários da tela (o MASTER escolhe o ADMIN a promover). */
  readonly usuarios = input<Usuario[]>([]);
  /** Um MASTER foi criado ou promovido: a lista de usuários recarrega. */
  readonly masterCriado = output<void>();

  protected readonly admins = computed(() =>
    this.usuarios().filter((u) => u.perfil === 'ADMIN' && u.status === 'ATIVO'),
  );
  /** Formulário aberto pelo MASTER: pedido de novo MASTER ou de promoção. */
  protected readonly promovendo = signal(false);
  protected promocao = { usuarioId: '', justificativa: '' };

  protected readonly rotulo = ROTULO_SITUACAO_SOLICITACAO;
  protected readonly solicitacoes = signal<SolicitacaoMaster[]>([]);
  protected readonly pendentes = computed(() =>
    this.solicitacoes().filter((s) => s.situacao === 'PENDENTE'),
  );
  protected readonly respondidas = computed(() =>
    this.solicitacoes().filter((s) => s.situacao !== 'PENDENTE'),
  );
  protected readonly erro = signal<string | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly pedindo = signal(false);
  /** Solicitação em atendimento (DEV): pede a senha provisória. */
  protected readonly atendendo = signal<string | null>(null);
  protected readonly recusando = signal<string | null>(null);
  protected senha = '';
  protected motivoRecusa = '';

  protected readonly form = this.fb.nonNullable.group({
    nomeCompleto: ['', [Validators.required, Validators.maxLength(150)]],
    cpf: ['', Validators.required],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
    telefone: ['', Validators.maxLength(20)],
    justificativa: ['', [Validators.required, Validators.maxLength(500)]],
  });
  protected readonly senhaControle = this.fb.nonNullable.control('', [
    Validators.required,
    senhaForteValidator,
  ]);

  ngOnInit(): void {
    this.carregar();
  }

  protected ehDev(): boolean {
    return this.perfil() === 'DEV';
  }

  protected abrirPedido(): void {
    this.form.reset();
    this.erro.set(null);
    this.promovendo.set(false);
    this.pedindo.set(true);
  }

  protected abrirPromocao(): void {
    this.promocao = { usuarioId: '', justificativa: '' };
    this.erro.set(null);
    this.pedindo.set(false);
    this.promovendo.set(true);
  }

  protected enviarPromocao(): void {
    const p = this.promocao;
    if (!p.usuarioId || !p.justificativa.trim()) {
      this.erro.set('Escolha o ADMIN e escreva a justificativa.');
      return;
    }
    this.executar(
      this.usuarioService.solicitarPromocaoMaster(p.usuarioId, p.justificativa.trim()),
      'Pedido de promoção enviado ao DEV.',
      () => this.promovendo.set(false),
    );
  }

  /** O DEV aprova a promoção: o ADMIN vira MASTER (as sessões dele caem). */
  protected aprovarPromocao(s: SolicitacaoMaster): void {
    if (!window.confirm(`Promover ${s.nomeCompleto} a MASTER? A pessoa precisará entrar de novo.`))
      return;
    this.executar(
      this.usuarioService.atenderSolicitacaoMaster(s.id, null),
      `${s.nomeCompleto} agora é MASTER.`,
      () => this.masterCriado.emit(),
    );
  }

  protected enviarPedido(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    this.executar(
      this.usuarioService.solicitarMaster({
        nomeCompleto: v.nomeCompleto.trim(),
        cpf: v.cpf,
        email: v.email.trim(),
        telefone: v.telefone.trim() || null,
        justificativa: v.justificativa.trim(),
      }),
      'Pedido enviado ao DEV.',
      () => this.pedindo.set(false),
    );
  }

  protected cancelar(s: SolicitacaoMaster): void {
    if (!window.confirm(`Cancelar o pedido de novo MASTER (${s.nomeCompleto})?`)) return;
    this.executar(this.usuarioService.cancelarSolicitacaoMaster(s.id), 'Pedido cancelado.');
  }

  protected iniciarAtendimento(s: SolicitacaoMaster): void {
    this.senhaControle.reset('');
    this.recusando.set(null);
    this.atendendo.set(s.id);
  }

  protected criarMaster(s: SolicitacaoMaster): void {
    if (this.senhaControle.invalid) {
      this.senhaControle.markAsTouched();
      return;
    }
    this.executar(
      this.usuarioService.atenderSolicitacaoMaster(s.id, this.senhaControle.value),
      `MASTER ${s.nomeCompleto} criado. Repasse a senha provisória (troca obrigatória no primeiro acesso).`,
      () => {
        this.atendendo.set(null);
        this.masterCriado.emit();
      },
    );
  }

  protected iniciarRecusa(s: SolicitacaoMaster): void {
    this.motivoRecusa = '';
    this.atendendo.set(null);
    this.recusando.set(s.id);
  }

  protected recusar(s: SolicitacaoMaster): void {
    this.executar(
      this.usuarioService.recusarSolicitacaoMaster(s.id, this.motivoRecusa.trim() || null),
      'Pedido recusado.',
      () => this.recusando.set(null),
    );
  }

  /** Recarrega (chamado também quando chega um aviso de solicitação). */
  carregar(): void {
    this.usuarioService.solicitacoesMaster().subscribe({
      next: (lista) => this.solicitacoes.set(lista),
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
  }

  private executar(pedido: Observable<unknown>, sucesso: string, depois?: () => void): void {
    this.ocupado.set(true);
    this.erro.set(null);
    pedido.subscribe({
      next: () => {
        this.ocupado.set(false);
        this.avisos.open(sucesso, 'OK', { duration: 5000 });
        depois?.();
        this.carregar();
      },
      error: (e: unknown) => {
        this.ocupado.set(false);
        this.erro.set(mensagemDeErro(e));
      },
    });
  }
}
