import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { BloquearConsultorioDialog, DadosBloquearConsultorio } from './bloquear-consultorio.dialog';

describe('BloquearConsultorioDialog', () => {
  function criar() {
    const fechar = vi.fn();
    const dados: DadosBloquearConsultorio = {
      consultorios: [
        { id: 'c1', nome: 'Consultório 1', ativo: true },
        { id: 'c0', nome: 'Antigo', ativo: false },
      ],
      data: '2026-12-02',
      consultorioId: null,
    };
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MAT_DIALOG_DATA, useValue: dados },
        { provide: MatDialogRef, useValue: { close: fechar } },
      ],
    });
    const dialogo = TestBed.createComponent(BloquearConsultorioDialog).componentInstance;
    return { dialogo, http: TestBed.inject(HttpTestingController), fechar };
  }

  it('sugere o primeiro consultório ativo e o dia da agenda', () => {
    const { dialogo } = criar();
    expect(dialogo['form'].consultorioId).toBe('c1');
    expect(dialogo['form'].dataInicio).toBe('2026-12-02');
    expect(dialogo['ativos'].map((c) => c.id)).toEqual(['c1']);
  });

  it('exige motivo e bloqueia no horário da clínica', () => {
    const { dialogo, http, fechar } = criar();
    dialogo['bloquear']();
    expect(dialogo['erro']()).toBe('Informe o motivo do bloqueio.');
    http.expectNone('/api/v1/bloqueios-consultorio');

    dialogo['form'].motivo = ' Manutenção ';
    dialogo['bloquear']();
    const req = http.expectOne('/api/v1/bloqueios-consultorio');
    expect(req.request.body).toEqual({
      consultorioId: 'c1',
      inicio: '2026-12-02T11:00:00.000Z',
      fim: '2026-12-02T15:00:00.000Z',
      motivo: 'Manutenção',
    });
    req.flush({ id: 'b1' });
    expect(fechar).toHaveBeenCalledWith({ id: 'b1' });
  });

  it('mostra a recusa do backend (consulta marcada no período)', () => {
    const { dialogo, http, fechar } = criar();
    dialogo['form'].motivo = 'Manutenção';
    dialogo['bloquear']();
    http
      .expectOne('/api/v1/bloqueios-consultorio')
      .flush(
        { detail: 'Há 1 consulta(s) marcada(s) nesse consultório nesse período (02/12 09:00).' },
        { status: 422, statusText: 'Unprocessable' },
      );
    expect(dialogo['erro']()).toContain('09:00');
    expect(fechar).not.toHaveBeenCalled();
  });
});
