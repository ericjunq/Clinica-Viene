import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { RepassesDoProfissional } from '../../core/models/financeiro.model';
import { MeusRepassesPage } from './meus-repasses.page';

const DADOS: RepassesDoProfissional = {
  resumo: {
    profissionalId: 'p1',
    profissionalNome: 'Dentista Um',
    devido: 600,
    liberado: 600,
    pago: 600,
    aPagar: 0,
    aguardando: 0,
  },
  repasses: [],
  acertos: [
    {
      id: 'a1',
      valor: 600,
      observacao: 'Transferência',
      registradoPor: 'Dona',
      registradoEm: '2026-12-08T13:00:00Z',
    },
  ],
};

describe('MeusRepassesPage (D-142)', () => {
  it('mostra os próprios repasses e baixa o recibo do acerto', () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(MeusRepassesPage);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('/api/v1/financeiro/meus-repasses').flush(DADOS);
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('[data-testid="meu-acerto"]')?.textContent).toContain('600,00');

    const criar = vi.spyOn(URL, 'createObjectURL').mockReturnValue('blob:recibo');
    vi.spyOn(URL, 'revokeObjectURL').mockImplementation(() => undefined);
    fixture.componentInstance['recibo'](DADOS.acertos[0]);
    const req = http.expectOne('/api/v1/financeiro/acertos/a1/recibo');
    expect(req.request.responseType).toBe('blob');
    req.flush(new Blob(['%PDF-'], { type: 'application/pdf' }));
    expect(criar).toHaveBeenCalled();
    http.verify();
  });
});
