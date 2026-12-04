import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { RelatorioFinanceiroComponent } from './relatorio-financeiro.component';

describe('RelatorioFinanceiroComponent (D-131)', () => {
  it('gera do dia 1º do mês até hoje e com o período escolhido', () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(RelatorioFinanceiroComponent);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    const primeiro = http.expectOne((r) => r.url === '/api/v1/financeiro/relatorio');
    const inicio = primeiro.request.params.get('inicio')!;
    expect(inicio.endsWith('-01')).toBe(true);
    expect(primeiro.request.params.get('fim')!.slice(0, 7)).toBe(inicio.slice(0, 7));
    primeiro.flush({
      recebido: 1300,
      estornado: 0,
      recebidoLiquido: 1300,
      taxas: 0,
      porForma: [{ forma: 'PIX', recebido: 1300, estornado: 0 }],
      emAberto: 250,
      atrasado: 0,
      parcelasAtrasadas: 0,
      acertosNoPeriodo: 0,
      repasses: [],
    });
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('1.300,00');

    const componente = fixture.componentInstance;
    componente['inicio'] = '2027-01-01';
    componente['fim'] = '2027-01-31';
    componente['gerar']();
    const req = http.expectOne((r) => r.url === '/api/v1/financeiro/relatorio');
    expect(req.request.params.get('inicio')).toBe('2027-01-01');
    expect(req.request.params.get('fim')).toBe('2027-01-31');
    req.flush({ porForma: [] });
    http.verify();
  });
});
