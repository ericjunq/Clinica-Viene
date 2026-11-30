import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { HorariosPage } from './horarios.page';

describe('HorariosPage — bloqueios (D-113)', () => {
  function criar(perfil: 'ADMIN' | 'MASTER' | 'PROFISSIONAL') {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(AuthService).usuario.set({ id: 'eu', perfil } as never);
    const fixture = TestBed.createComponent(HorariosPage);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    // cargas iniciais
    http.match('/api/v1/consultorios').forEach((r) => r.flush([]));
    http.match('/api/v1/profissionais').forEach((r) => r.flush([]));
    http
      .match('/api/v1/profissionais/eu/horarios')
      .forEach((r) => r.flush({ profissional: { id: 'eu' }, fixos: [], excecoes: [] }));
    http.match('/api/v1/profissionais/eu/pedidos-bloqueio').forEach((r) => r.flush([]));
    const pagina = fixture.componentInstance;
    if (perfil !== 'PROFISSIONAL') {
      pagina['escolherProfissional']('p1');
      http.expectOne('/api/v1/profissionais/p1/horarios').flush({ fixos: [], excecoes: [] });
      http.expectOne('/api/v1/profissionais/p1/pedidos-bloqueio').flush([]);
    }
    pagina['excecao'] = {
      tipo: 'AUSENCIA',
      consultorioId: '',
      dataInicio: '2026-12-02',
      horaInicio: '09:00',
      dataFim: '2026-12-02',
      horaFim: '10:00',
      motivo: '',
    };
    return { pagina, http };
  }

  it('exige justificativa para bloquear', () => {
    const { pagina, http } = criar('MASTER');
    pagina['adicionarExcecao']();
    expect(pagina['erro']()).toBe('Informe a justificativa do bloqueio.');
    http.expectNone('/api/v1/profissionais/p1/excecoes');
  });

  it('a recepção envia um pedido de bloqueio ao profissional', () => {
    const { pagina, http } = criar('ADMIN');
    pagina['excecao'].motivo = 'Curso';
    pagina['adicionarExcecao']();
    const req = http.expectOne('/api/v1/profissionais/p1/pedidos-bloqueio');
    expect(req.request.body).toEqual({
      consultorioId: null,
      inicio: '2026-12-02T12:00:00.000Z',
      fim: '2026-12-02T13:00:00.000Z',
      motivo: 'Curso',
    });
    http.expectNone('/api/v1/profissionais/p1/excecoes');
  });

  it('o MASTER bloqueia direto', () => {
    const { pagina, http } = criar('MASTER');
    pagina['excecao'].motivo = 'Manutenção';
    pagina['adicionarExcecao']();
    expect(http.expectOne('/api/v1/profissionais/p1/excecoes').request.body).toMatchObject({
      tipo: 'AUSENCIA',
      motivo: 'Manutenção',
    });
  });

  it('o profissional bloqueia o próprio horário e só desfaz os bloqueios que ele fez', () => {
    const { pagina, http } = criar('PROFISSIONAL');
    pagina['excecao'].motivo = 'Exame';
    pagina['adicionarExcecao']();
    expect(http.expectOne('/api/v1/profissionais/eu/excecoes').request.body).toMatchObject({
      tipo: 'AUSENCIA',
      motivo: 'Exame',
    });
    const bloqueio = { tipo: 'AUSENCIA', feitaPeloProfissional: true } as never;
    const doMaster = { tipo: 'AUSENCIA', feitaPeloProfissional: false } as never;
    expect(pagina['podeDesfazer'](bloqueio)).toBe(true);
    expect(pagina['podeDesfazer'](doMaster)).toBe(false);
  });
});
