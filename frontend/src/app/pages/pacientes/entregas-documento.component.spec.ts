import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { EntregaDocumento } from '../../core/models/paciente.model';
import { EntregasDocumentoComponent } from './entregas-documento.component';

const ATIVO: EntregaDocumento = {
  id: 'e1',
  criadaEm: '2026-12-08T13:00:00Z',
  expiraEm: '2026-12-15T13:00:00Z',
  downloads: 1,
  maximoDownloads: 5,
  tentativasCpf: 0,
  ultimoDownloadEm: '2026-12-08T14:00:00Z',
  situacao: 'ATIVO',
  canceladoEm: null,
  canceladoPor: null,
  motivoCancelamento: null,
};

const URL = '/api/v1/pacientes/pa/documentos/d1/entregas';

describe('EntregasDocumentoComponent (D-141)', () => {
  function criar() {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(EntregasDocumentoComponent);
    fixture.componentRef.setInput('pacienteId', 'pa');
    fixture.componentRef.setInput('documentoId', 'd1');
    fixture.detectChanges();
    return { fixture, http: TestBed.inject(HttpTestingController) };
  }

  it('só carrega o histórico quando aberto e mostra a situação de cada link', () => {
    const { fixture, http } = criar();
    http.expectNone(URL);
    const el = fixture.nativeElement as HTMLElement;
    (el.querySelector('[data-testid="ver-links"]') as HTMLButtonElement).click();
    fixture.detectChanges();
    http.expectOne(URL).flush([ATIVO, { ...ATIVO, id: 'e0', situacao: 'EXPIRADO' }]);
    fixture.detectChanges();
    expect(el.querySelector('[data-testid="entrega-ATIVO"]')?.textContent).toContain(
      '1 de 5 downloads',
    );
    expect(el.querySelector('[data-testid="entrega-EXPIRADO"]')?.textContent).toContain('Expirado');
    http.verify();
  });

  it('cancela um link ativo com o motivo e troca a linha pela resposta', () => {
    const { fixture, http } = criar();
    const c = fixture.componentInstance;
    c['alternar']();
    http.expectOne(URL).flush([ATIVO]);
    c['cancelando'].set('e1');
    c['motivo'] = '  E-mail errado  ';
    c['cancelar'](ATIVO);
    const req = http.expectOne(`${URL}/e1/cancelar`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ motivo: 'E-mail errado' });
    req.flush({
      ...ATIVO,
      situacao: 'CANCELADO',
      canceladoEm: '2026-12-08T15:00:00Z',
      canceladoPor: 'Recepção',
      motivoCancelamento: 'E-mail errado',
    });
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('[data-testid="entrega-CANCELADO"]')?.textContent).toContain(
      'E-mail errado',
    );
    expect(c['cancelando']()).toBeNull();
    http.verify();
  });

  it('recarrega o histórico aberto quando a tela gera um link novo', () => {
    const { fixture, http } = criar();
    fixture.componentInstance['alternar']();
    http.expectOne(URL).flush([]);
    fixture.componentRef.setInput('versao', 1);
    fixture.detectChanges();
    http.expectOne(URL).flush([ATIVO]);
    http.verify();
  });
});
