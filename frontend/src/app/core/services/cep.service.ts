import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { AbstractControl } from '@angular/forms';
import { Observable, catchError, map, of } from 'rxjs';

/** Endereço achado pelo CEP (D-119). */
export interface EnderecoCep {
  cep: string;
  logradouro: string | null;
  bairro: string | null;
  cidade: string | null;
  uf: string | null;
}

/** Só os 8 dígitos, ou null se ainda não estiver completo. */
export function cepCompleto(valor: string | null | undefined): string | null {
  const digitos = (valor ?? '').replace(/\D/g, '');
  return digitos.length === 8 ? digitos : null;
}

/**
 * Preenche rua, bairro, cidade e UF a partir do CEP — só os campos que estão vazios: nunca apaga o que a pessoa já
 * digitou (D-119). {@code grupo} precisa ter os controles logradouro, bairro, cidade e uf.
 */
export function preencherVazios(grupo: AbstractControl, e: EnderecoCep): void {
  const campos: [string, string | null][] = [
    ['logradouro', e.logradouro],
    ['bairro', e.bairro],
    ['cidade', e.cidade],
    ['uf', e.uf],
  ];
  for (const [nome, valor] of campos) {
    const controle = grupo.get(nome);
    if (controle && valor && !String(controle.value ?? '').trim()) {
      controle.setValue(valor);
      controle.markAsDirty();
    }
  }
}

/**
 * Consulta o endereço pelo CEP no backend (que pergunta ao ViaCEP só com os dígitos — D-119). Não achou, serviço fora
 * ou desligado: devolve null e a pessoa digita o endereço normalmente — nunca mostra erro.
 */
@Injectable({ providedIn: 'root' })
export class CepService {
  private readonly http = inject(HttpClient);

  /** @param publico cadastro do paciente (sem login) ou tela interna */
  buscar(cep: string, publico: boolean): Observable<EnderecoCep | null> {
    const url = publico ? `/api/v1/publico/cep/${cep}` : `/api/v1/cep/${cep}`;
    return this.http.get<EnderecoCep>(url, { observe: 'response' }).pipe(
      map((r) => (r.status === 200 ? r.body : null)),
      catchError(() => of(null)),
    );
  }
}
