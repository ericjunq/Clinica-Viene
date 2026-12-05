import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { PedidoOrcamento } from '../../core/models/financeiro.model';
import { PedidosOrcamentoComponent } from './pedidos-orcamento.component';

const PEDIDO: PedidoOrcamento = {
  id: 'pd1',
  pacienteId: 'pa',
  profissionalId: 'pr',
  profissionalNome: 'Dentista Teste',
  enviadoEm: '2026-12-05T13:00:00Z',
  situacao: 'PENDENTE',
  orcamentoId: null,
  itens: [
    {
      id: 'i1',
      ordem: 1,
      categoriaId: 'c1',
      categoriaNome: 'Clínica geral',
      descricao: 'Restauração',
      valorSugerido: 150,
    },
    {
      id: 'i2',
      ordem: 2,
      categoriaId: 'c1',
      categoriaNome: 'Clínica geral',
      descricao: 'Profilaxia',
      valorSugerido: null,
    },
  ],
};

describe('PedidosOrcamentoComponent (D-140)', () => {
  it('pede o valor que falta e cria o orçamento com os valores na ordem dos itens', () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(PedidosOrcamentoComponent);
    fixture.componentRef.setInput('pacienteId', 'pa');
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('/api/v1/pacientes/pa/pedidos-orcamento').flush([PEDIDO]);
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('[data-testid="pedidos-orcamento"]')?.textContent).toContain(
      'Restauração',
    );

    const c = fixture.componentInstance;
    expect(c['completo'](PEDIDO)).toBe(false); // falta o valor da profilaxia
    c['definirValor']('pd1', 1, 90);
    expect(c['completo'](PEDIDO)).toBe(true);
    let criado = false;
    c.orcamentoCriado.subscribe(() => (criado = true));
    c['criar'](PEDIDO);
    const req = http.expectOne('/api/v1/pedidos-orcamento/pd1/orcamento');
    expect(req.request.body).toEqual({ valores: ['150.00', '90.00'] });
    req.flush({ id: 'o1' });
    http.expectOne('/api/v1/pacientes/pa/pedidos-orcamento').flush([]);
    expect(criado).toBe(true);
    http.verify();
  });
});
