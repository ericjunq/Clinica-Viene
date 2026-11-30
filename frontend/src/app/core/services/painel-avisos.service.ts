import { Injectable, signal } from '@angular/core';

export type TipoAvisoNaTela = 'chegada' | 'lembrete' | 'info';

export interface AcaoAviso {
  rotulo: string;
  /** Destacado (botão cheio). */
  principal?: boolean;
  /** Executado ao clicar; o aviso fecha em seguida. */
  executar?: () => void;
}

export interface AvisoNaTela {
  id: string;
  tipo: TipoAvisoNaTela;
  texto: string;
  acoes: AcaoAviso[];
}

/** Quantos avisos ficam visíveis ao mesmo tempo (os mais antigos saem primeiro, exceto os de chegada). */
const MAXIMO_VISIVEIS = 6;

/**
 * Painel de avisos da área logada: avisos em tempo real (chegada do paciente, horários, solicitações) e lembretes
 * da recepção ficam **empilhados** — um não apaga o outro, ao contrário do snackbar, que mostra um por vez. Os de
 * chegada só saem pela ação ("Ciente"); os demais podem expirar.
 */
@Injectable({ providedIn: 'root' })
export class PainelAvisosService {
  readonly avisos = signal<AvisoNaTela[]>([]);
  private proximoId = 0;
  private readonly relogios = new Map<string, ReturnType<typeof setTimeout>>();

  /** Mostra um aviso; {@code duracaoMs} ausente = fica até a pessoa agir. Devolve o id (para fechar depois). */
  mostrar(aviso: Omit<AvisoNaTela, 'id'>, duracaoMs?: number): string {
    const id = `aviso-${++this.proximoId}`;
    let lista = [...this.avisos(), { ...aviso, id }];
    // limite: descarta os mais antigos que não sejam de chegada (esses esperam o "Ciente")
    while (lista.length > MAXIMO_VISIVEIS) {
      const descartavel = lista.find((a) => a.tipo !== 'chegada');
      if (!descartavel) break;
      lista = lista.filter((a) => a !== descartavel);
      this.limparRelogio(descartavel.id);
    }
    this.avisos.set(lista);
    if (duracaoMs) {
      this.relogios.set(
        id,
        setTimeout(() => this.fechar(id), duracaoMs),
      );
    }
    return id;
  }

  fechar(id: string): void {
    this.limparRelogio(id);
    this.avisos.update((lista) => lista.filter((a) => a.id !== id));
  }

  /** Clique numa ação: fecha o aviso e executa. */
  agir(aviso: AvisoNaTela, acao: AcaoAviso): void {
    this.fechar(aviso.id);
    acao.executar?.();
  }

  limpar(): void {
    this.relogios.forEach((r) => clearTimeout(r));
    this.relogios.clear();
    this.avisos.set([]);
  }

  private limparRelogio(id: string): void {
    const relogio = this.relogios.get(id);
    if (relogio) clearTimeout(relogio);
    this.relogios.delete(id);
  }
}
