import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Agendamento, StatusAgendamento } from '../../core/models/agenda.model';
import { ConsultasDoDiaComponent } from './consultas-do-dia.component';

// 12:00 UTC = 09:00 na clínica
const AGORA = new Date('2026-12-02T12:00:00Z');

function consulta(id: string, inicio: string, fim: string, status: StatusAgendamento): Agendamento {
  return {
    id,
    inicio: `2026-12-02T${inicio}:00Z`,
    fim: `2026-12-02T${fim}:00Z`,
    status,
    paciente: { id: 'p' + id, nomeCompleto: `Paciente ${id}`, fichaPendente: false },
    profissional: { id: 'pr', nome: 'Dentista Um' },
    consultorio: { id: 'c', nome: 'Consultório 1' },
    itens: [],
    avisoCienteEm: null,
  } as unknown as Agendamento;
}

describe('ConsultasDoDiaComponent', () => {
  beforeEach(() => vi.useFakeTimers({ now: AGORA, toFake: ['Date'] }));
  afterEach(() => vi.useRealTimers());

  function criar() {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(ConsultasDoDiaComponent);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    const req = http.expectOne((r) => r.url === '/api/v1/agendamentos');
    // só o dia de hoje (na clínica)
    expect(req.request.params.get('de')).toBe('2026-12-02');
    expect(req.request.params.get('ate')).toBe('2026-12-02');
    req.flush([
      consulta('agora', '12:00', '12:30', 'AGENDADO'),
      consulta('depois', '13:00', '13:30', 'CONFIRMADO'),
      consulta('tarde', '19:00', '19:30', 'AGENDADO'),
      consulta('cedo', '10:00', '10:30', 'CONCLUIDO'),
    ]);
    fixture.detectChanges();
    return { fixture, http, el: fixture.nativeElement as HTMLElement };
  }

  it('mostra todas as consultas do dia, cada uma no seu grupo', () => {
    const { el } = criar();
    const doGrupo = (g: string) =>
      Array.from(el.querySelectorAll(`[data-grupo="${g}"] .consulta strong`)).map((s) =>
        s.textContent?.trim(),
      );
    expect(doGrupo('agora')).toEqual(['Paciente agora']);
    expect(doGrupo('proximas')).toEqual(['Paciente depois']);
    expect(doGrupo('maisTarde')).toEqual(['Paciente tarde']);
    expect(doGrupo('passaram')).toEqual(['Paciente cedo']);
    // só as em aberto (e não passadas) têm o botão de avisar
    expect(el.querySelectorAll('button').length).toBe(3);
  });

  it('"Avisar {profissional}" faz o check-in da consulta', () => {
    const { el, http } = criar();
    const botao = el.querySelector<HTMLButtonElement>('[data-grupo="agora"] button');
    expect(botao?.textContent).toContain('Avisar Dentista Um');
    botao?.click();
    const req = http.expectOne('/api/v1/agendamentos/agora/status');
    expect(req.request.body).toEqual({ status: 'PACIENTE_CHEGOU' });
    req.flush({ id: 'agora' });
    // a agenda do dia mudou: recarrega
    http.expectOne((r) => r.url === '/api/v1/agendamentos').flush([]);
    http.verify();
  });
});
