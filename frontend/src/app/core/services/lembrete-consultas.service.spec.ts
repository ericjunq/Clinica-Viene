import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Agendamento } from '../models/agenda.model';
import { AuthService } from './auth.service';
import { AvisosService } from './avisos.service';
import { LembreteConsultasService, textoDoLembrete } from './lembrete-consultas.service';
import { PainelAvisosService } from './painel-avisos.service';

// 12:00 UTC = 09:00 na clínica
const AGORA = new Date('2026-12-02T12:00:00Z');

function consulta(id: string, inicio: string, status = 'AGENDADO'): Agendamento {
  return {
    id,
    inicio: `2026-12-02T${inicio}:00Z`,
    fim: `2026-12-02T${inicio.replace(/^(\d\d)/, (h) => String(Number(h) + 1).padStart(2, '0'))}:00Z`,
    status,
    paciente: { id: 'p', nomeCompleto: `Paciente ${id}`, fichaPendente: false },
    profissional: { id: 'pr', nome: 'Dentista Um' },
    consultorio: { id: 'c', nome: 'Consultório 1' },
  } as Agendamento;
}

describe('LembreteConsultasService', () => {
  function criar(perfil: 'ADMIN' | 'PROFISSIONAL') {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(AuthService).usuario.set({ perfil } as never);
    return {
      servico: TestBed.inject(LembreteConsultasService),
      painel: TestBed.inject(PainelAvisosService),
      http: TestBed.inject(HttpTestingController),
    };
  }

  beforeEach(() => vi.useFakeTimers({ now: AGORA, toFake: ['Date'] }));
  afterEach(() => vi.useRealTimers());

  it('monta o texto com a hora da clínica e quem atende', () => {
    expect(textoDoLembrete(consulta('a', '12:00'))).toBe(
      '09:00 — Paciente a com Dentista Um (Consultório 1). O paciente já chegou?',
    );
  });

  it('um cartão por consulta que começou, sem um apagar o outro; "Avisar" faz o check-in', () => {
    const { servico, painel, http } = criar('ADMIN');
    servico.iniciar();
    http
      .expectOne((r) => r.url === '/api/v1/agendamentos')
      .flush([consulta('a', '11:30'), consulta('b', '12:00'), consulta('depois', '13:00')]);

    // as duas que já começaram aparecem juntas; a de mais tarde ainda não
    expect(painel.avisos().map((a) => a.texto)).toEqual([
      textoDoLembrete(consulta('a', '11:30')),
      textoDoLembrete(consulta('b', '12:00')),
    ]);
    const [primeiro] = painel.avisos();
    expect(primeiro.acoes[0].rotulo).toBe('Avisar Dentista Um');

    painel.agir(primeiro, primeiro.acoes[0]);
    const checkin = http.expectOne('/api/v1/agendamentos/a/status');
    expect(checkin.request.body).toEqual({ status: 'PACIENTE_CHEGOU' });
    checkin.flush({ id: 'a' });
    // o check-in dispara "agenda alterada" para o dia: recarrega a lista
    http
      .expectOne((r) => r.url === '/api/v1/agendamentos')
      .flush([
        consulta('a', '11:30', 'PACIENTE_CHEGOU'),
        consulta('b', '12:00'),
        consulta('depois', '13:00'),
      ]);

    // conferir de novo não repete nenhum lembrete
    servico.verificar(AGORA);
    expect(painel.avisos()).toHaveLength(1);
    servico.parar();
    expect(painel.avisos()).toEqual([]);
    http.verify();
  });

  it('fecha o lembrete quando a chegada é registrada por outro caminho', () => {
    const { servico, painel, http } = criar('ADMIN');
    servico.iniciar();
    http.expectOne((r) => r.url === '/api/v1/agendamentos').flush([consulta('a', '11:30')]);
    expect(painel.avisos()).toHaveLength(1);

    TestBed.inject(AvisosService).agendaAlterada.next('2026-12-02');
    http
      .expectOne((r) => r.url === '/api/v1/agendamentos')
      .flush([consulta('a', '11:30', 'PACIENTE_CHEGOU')]);
    expect(painel.avisos()).toEqual([]);
    servico.parar();
  });

  it('não lembra quem não faz check-in (profissional)', () => {
    const { servico, painel, http } = criar('PROFISSIONAL');
    servico.iniciar();
    http.expectNone((r) => r.url === '/api/v1/agendamentos');
    expect(painel.avisos()).toEqual([]);
  });
});
