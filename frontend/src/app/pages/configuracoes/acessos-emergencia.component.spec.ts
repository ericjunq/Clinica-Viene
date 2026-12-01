import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AcessoEmergencia } from '../../core/models/prontuario.model';
import { AcessosEmergenciaComponent } from './acessos-emergencia.component';

const ACESSO: AcessoEmergencia = {
  id: 'e1',
  pacienteId: 'pa',
  pacienteNome: 'Ana Teste',
  profissionalId: 'pr',
  profissionalNome: 'Dentista Teste',
  inicio: '2026-12-01T12:00:00Z',
  fim: '2026-12-02T12:00:00Z',
  vigente: true,
  justificativa: 'Cobrindo as férias da colega; paciente com urgência.',
  conferencia: null,
  usos: [
    { quando: '2026-12-01T12:05:00Z', recurso: 'Ficha de saúde' },
    { quando: '2026-12-01T12:06:00Z', recurso: 'Prontuário' },
  ],
};

describe('AcessosEmergenciaComponent (D-125)', () => {
  function criar() {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(AcessosEmergenciaComponent);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('/api/v1/acessos-emergencia').flush([ACESSO]);
    fixture.detectChanges();
    return { fixture, http, el: fixture.nativeElement as HTMLElement };
  }

  it('mostra motivo e usos e registra "Conferido"', () => {
    const { fixture, http, el } = criar();
    const item = el.querySelector('[data-testid="acesso-e1"]')!;
    expect(item.textContent).toContain('Cobrindo as férias da colega');
    expect(item.textContent).toContain('Aberto 2×');
    expect(item.textContent).toContain('A conferir');

    const conferido = Array.from(item.querySelectorAll('button')).find(
      (b) => b.textContent?.trim() === 'Conferido',
    )!;
    conferido.click();
    const req = http.expectOne('/api/v1/acessos-emergencia/e1/conferencia');
    expect(req.request.body).toEqual({ situacao: 'CONFERIDO', comentario: null });
    req.flush({
      ...ACESSO,
      conferencia: {
        situacao: 'CONFERIDO',
        comentario: null,
        conferidoPorNome: 'Dona',
        conferidoEm: '2026-12-01T13:00:00Z',
      },
    });
    fixture.detectChanges();
    expect(el.querySelector('[data-testid="acesso-e1"]')?.textContent).toContain(
      'Conferido por Dona',
    );
    http.verify();
  });

  it('questionar exige comentário', () => {
    const { fixture, http, el } = criar();
    fixture.componentInstance['questionar'](ACESSO);
    fixture.detectChanges();
    const registrar = Array.from(el.querySelectorAll('button')).find((b) =>
      b.textContent?.includes('Registrar questionamento'),
    )!;
    expect(registrar.disabled).toBe(true);
    fixture.componentInstance['comentario'] = 'Confirmar a urgência';
    fixture.componentInstance['conferir'](ACESSO, 'QUESTIONADO');
    const req = http.expectOne('/api/v1/acessos-emergencia/e1/conferencia');
    expect(req.request.body).toEqual({
      situacao: 'QUESTIONADO',
      comentario: 'Confirmar a urgência',
    });
    req.flush({ ...ACESSO });
    http.verify();
  });
});
