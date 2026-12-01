import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Vinculo } from '../../core/models/vinculo.model';
import { VinculosPacienteComponent } from './vinculos-paciente.component';

const ATIVO = {
  id: 'v1',
  profissionalId: 'p1',
  profissionalNome: 'Dentista Um',
  ativo: true,
  origem: 'CHECKIN',
  inicio: '2026-12-02T12:00:00Z',
  motivo: 'Chegada',
} as Vinculo;

describe('VinculosPacienteComponent', () => {
  function criar() {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(VinculosPacienteComponent);
    fixture.componentRef.setInput('pacienteId', 'pa');
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('/api/v1/pacientes/pa/vinculos').flush([ATIVO]);
    http.expectOne('/api/v1/profissionais').flush([
      { id: 'p1', nomeCompleto: 'Dentista Um' },
      { id: 'p2', nomeCompleto: 'Dentista Dois' },
    ]);
    fixture.detectChanges();
    return { componente: fixture.componentInstance, http };
  }

  it('só oferece profissionais que ainda não têm vínculo ativo', () => {
    const { componente } = criar();
    expect(componente['semVinculo']().map((p) => p.id)).toEqual(['p2']);
  });

  it('exige motivo e transfere para outro profissional', () => {
    const { componente, http } = criar();
    componente['abrir']({ tipo: 'transferir', vinculo: ATIVO });
    componente['form'].profissionalId = 'p2';
    componente['confirmar']();
    expect(componente['erro']()).toBe('Informe o motivo.');
    http.expectNone('/api/v1/vinculos/v1/transferir');

    componente['form'].motivo = 'Férias';
    componente['confirmar']();
    const req = http.expectOne('/api/v1/vinculos/v1/transferir');
    expect(req.request.body).toEqual({ profissionalId: 'p2', motivo: 'Férias' });
    req.flush({ id: 'v2' });
    // recarrega a lista
    http.expectOne('/api/v1/pacientes/pa/vinculos').flush([]);
    http.verify();
  });
});
