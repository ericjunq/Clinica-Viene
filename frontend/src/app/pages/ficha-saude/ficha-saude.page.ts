import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { mensagemDeErro } from '../../core/models/erro.model';
import { FichaSaude, FichaSaudeResumo } from '../../core/models/ficha-saude.model';
import { FichaSaudeService } from '../../core/services/ficha-saude.service';

/**
 * Ficha de saúde do paciente para o profissional vinculado (D-088, D-118): alertas clínicos no topo, validade, as
 * respostas e "Revisei a ficha de saúde com o paciente". Toda leitura é auditada no backend.
 */
@Component({
  selector: 'app-ficha-saude-page',
  imports: [DatePipe, RouterLink, MatButtonModule, MatIconModule],
  templateUrl: './ficha-saude.page.html',
  styleUrl: './ficha-saude.page.scss',
})
export class FichaSaudePage implements OnInit {
  private readonly servico = inject(FichaSaudeService);
  private readonly avisos = inject(MatSnackBar);
  private readonly rota = inject(ActivatedRoute).snapshot;
  private readonly pacienteId = this.rota.paramMap.get('id') ?? '';
  /** Consulta de onde o profissional veio (a revisão fica ligada a ela). */
  private readonly agendamentoId = this.rota.queryParamMap.get('agendamento');

  protected readonly fichas = signal<FichaSaudeResumo[]>([]);
  protected readonly ficha = signal<FichaSaude | null>(null);
  protected readonly carregando = signal(true);
  protected readonly erro = signal<string | null>(null);
  protected readonly ocupado = signal(false);

  ngOnInit(): void {
    this.servico.listar(this.pacienteId).subscribe({
      next: (lista) => {
        this.fichas.set(lista);
        this.carregando.set(false);
        const atual = lista.find((f) => f.maisRecente) ?? lista[0];
        if (atual) this.abrir(atual.id);
      },
      error: (e: unknown) => {
        this.carregando.set(false);
        this.erro.set(mensagemDeErro(e));
      },
    });
  }

  protected abrir(id: string): void {
    this.erro.set(null);
    this.servico.ler(id).subscribe({
      next: (f) => this.ficha.set(f),
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
  }

  protected revisar(f: FichaSaude): void {
    if (
      !window.confirm(
        'Confirmar que você revisou esta ficha de saúde com o paciente? O registro fica no prontuário.',
      )
    ) {
      return;
    }
    this.ocupado.set(true);
    this.servico.revisar(f.resumo.id, this.agendamentoId).subscribe({
      next: () => {
        this.ocupado.set(false);
        this.avisos.open('Revisão registrada.', 'OK', { duration: 3000 });
        this.abrir(f.resumo.id);
        this.fichas.update((lista) =>
          lista.map((x) =>
            x.id === f.resumo.id ? { ...x, ultimaRevisaoEm: new Date().toISOString() } : x,
          ),
        );
      },
      error: (e: unknown) => {
        this.ocupado.set(false);
        this.erro.set(mensagemDeErro(e));
      },
    });
  }

  /** Baixa o PDF assinado (o navegador salva; nada fica em cache — o backend manda no-store). */
  protected baixarPdf(f: FichaSaude): void {
    this.servico.pdf(f.resumo.id).subscribe({
      next: (blob) => {
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = 'ficha-de-saude.pdf';
        a.click();
        URL.revokeObjectURL(url);
      },
      error: (e: unknown) => this.erro.set(mensagemDeErro(e)),
    });
  }
}
