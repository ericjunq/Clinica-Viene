import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { SimulacaoPagamento } from '../../core/models/financeiro.model';
import { CalculadoraPage, lerValor } from './calculadora.page';

const SIMULACAO: SimulacaoPagamento = {
  orcamentoId: null,
  base: 1000,
  modoCalculo: 'GARANTIR_LIQUIDO',
  jurosCarneMensal: 0,
  aguardandoAprovacao: false,
  opcoes: [
    {
      forma: 'PIX',
      numeroParcelas: 1,
      carne: false,
      percentualTaxa: 0,
      valorFixo: 0,
      valorCobrado: 1000,
      valorTaxa: 0,
      valorJuros: 0,
      valoresParcelas: [1000],
    },
    {
      forma: 'CREDITO',
      numeroParcelas: 3,
      carne: false,
      percentualTaxa: 6.12,
      valorFixo: 0,
      valorCobrado: 1065.19,
      valorTaxa: 65.19,
      valorJuros: 0,
      valoresParcelas: [355.07, 355.06, 355.06],
    },
  ],
};

describe('CalculadoraPage (D-142)', () => {
  it('lê o valor em reais como a recepção digita', () => {
    expect(lerValor('1.250,50')).toBe(1250.5);
    expect(lerValor('R$ 1250,5')).toBe(1250.5);
    expect(lerValor('1250.50')).toBe(1250.5);
    expect(lerValor('1000')).toBe(1000);
    expect(lerValor('0')).toBeNull();
    expect(lerValor('10,123')).toBeNull();
    expect(lerValor('abc')).toBeNull();
  });

  it('simula o valor e mostra as formas com total e parcelas', () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(CalculadoraPage);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    const c = fixture.componentInstance;

    c['valor'] = 'abc';
    c['calcular']();
    expect(c['erro']()).toContain('Informe um valor');
    http.expectNone((r) => r.url.includes('/simulacao'));

    c['valor'] = '1.000,00';
    c['calcular']();
    const req = http.expectOne((r) => r.url === '/api/v1/financeiro/simulacao');
    expect(req.request.params.get('valor')).toBe('1000.00');
    req.flush(SIMULACAO);
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('[data-testid="opcao-Crédito 3x"]')?.textContent).toContain(
      'R$ 355,07 + 2× R$ 355,06',
    );
    expect(c['erro']()).toBeNull();
    http.verify();
  });
});
