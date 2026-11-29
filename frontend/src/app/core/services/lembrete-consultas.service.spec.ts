import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Subject } from 'rxjs';
import { Agendamento } from '../models/agenda.model';
import { AuthService } from './auth.service';
import { LembreteConsultasService, textoDoLembrete } from './lembrete-consultas.service';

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
  let acoes: Subject<void>[];
  let fechamentos: Subject<void>[];
  let abrir: ReturnType<typeof vi.fn>;

  function criar(perfil: 'ADMIN' | 'PROFISSIONAL') {
    acoes = [];
    fechamentos = [];
    abrir = vi.fn(() => {
      const acao = new Subject<void>();
      const fechou = new Subject<void>();
      acoes.push(acao);
      fechamentos.push(fechou);
      return { onAction: () => acao, afterDismissed: () => fechou };
    });
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MatSnackBar, useValue: { open: abrir } },
      ],
    });
    TestBed.inject(AuthService).usuario.set({ perfil } as never);
    return {
      servico: TestBed.inject(LembreteConsultasService),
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

  it('lembra uma consulta por vez, uma vez cada, e "Avisar" faz o check-in', () => {
    const { servico, http } = criar('ADMIN');
    servico.iniciar();
    http
      .expectOne((r) => r.url === '/api/v1/agendamentos')
      .flush([consulta('a', '11:30'), consulta('b', '12:00'), consulta('depois', '13:00')]);

    // as duas que já começaram entram na fila; aparece só a primeira
    expect(abrir).toHaveBeenCalledTimes(1);
    expect(abrir.mock.calls[0][1]).toBe('Avisar Dentista Um');

    acoes[0].next();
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

    // fechou o primeiro: mostra o segundo; conferir de novo não repete nenhum
    fechamentos[0].next();
    expect(abrir).toHaveBeenCalledTimes(2);
    expect(abrir.mock.calls[1][0]).toContain('Paciente b');
    fechamentos[1].next();
    servico.verificar(AGORA);
    expect(abrir).toHaveBeenCalledTimes(2);
    servico.parar();
    http.verify();
  });

  it('não lembra quem não faz check-in (profissional)', () => {
    const { servico, http } = criar('PROFISSIONAL');
    servico.iniciar();
    http.expectNone((r) => r.url === '/api/v1/agendamentos');
    expect(abrir).not.toHaveBeenCalled();
  });
});
