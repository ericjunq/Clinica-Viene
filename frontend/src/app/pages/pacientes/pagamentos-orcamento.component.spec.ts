import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { OpcaoPagamento, Pagamento, PagamentosOrcamento } from '../../core/models/financeiro.model';
import { PagamentosOrcamentoComponent } from './pagamentos-orcamento.component';

const VAZIO: PagamentosOrcamento = {
  orcamentoId: 'o1',
  totalOrcamento: 1000,
  totalComPagamento: 0,
  semPagamento: 1000,
  totalCobrado: 0,
  totalRecebido: 0,
  totalEmAberto: 0,
  pagamentos: [],
};

const CREDITO_3X = {
  forma: 'CREDITO',
  numeroParcelas: 3,
  carne: false,
  valorCobrado: 639.11,
  valoresParcelas: [213.04, 213.04, 213.03],
} as OpcaoPagamento;

const CARNE_4X = {
  forma: 'BOLETO',
  numeroParcelas: 4,
  carne: true,
  valorCobrado: 600,
  valoresParcelas: [150, 150, 150, 150],
} as OpcaoPagamento;

describe('PagamentosOrcamentoComponent (D-130)', () => {
  function criar(dados: PagamentosOrcamento = VAZIO, permissaoEstorno = false) {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(PagamentosOrcamentoComponent);
    fixture.componentRef.setInput('orcamentoId', 'o1');
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('/api/v1/orcamentos/o1/pagamentos').flush(dados);
    http
      .expectOne('/api/v1/financeiro/configuracao/geral')
      .flush({ adminPodeEstornar: permissaoEstorno });
    fixture.detectChanges();
    return { componente: fixture.componentInstance, http, fixture };
  }

  it('simula a parte informada e registra a forma escolhida', () => {
    const { componente, http } = criar();
    componente['abrirNovo']();
    expect(componente['valor']).toBe(1000);
    componente['valor'] = 600;
    componente['verFormas']();
    const sim = http.expectOne((r) => r.url === '/api/v1/financeiro/simulacao');
    expect(sim.request.params.get('valor')).toBe('600.00');
    sim.flush({ base: 600, opcoes: [CREDITO_3X, CARNE_4X] });

    componente['escolhida'].set(CREDITO_3X);
    componente['registrar']();
    const req = http.expectOne('/api/v1/orcamentos/o1/pagamentos');
    expect(req.request.body).toEqual({
      forma: 'CREDITO',
      numeroParcelas: 3,
      valor: 600,
      primeiroVencimento: null,
    });
    req.flush({ ...VAZIO, semPagamento: 400 });
    expect(componente['dados']()?.semPagamento).toBe(400);
    expect(componente['novo']()).toBe(false);
    http.verify();
  });

  it('no carnê manda o primeiro vencimento', () => {
    const { componente, http } = criar();
    componente['abrirNovo']();
    componente['verFormas']();
    http
      .expectOne((r) => r.url === '/api/v1/financeiro/simulacao')
      .flush({
        base: 1000,
        opcoes: [CARNE_4X],
      });
    componente['escolhida'].set(CARNE_4X);
    componente['primeiroVencimento'] = '2027-01-15';
    componente['registrar']();
    const req = http.expectOne('/api/v1/orcamentos/o1/pagamentos');
    expect(req.request.body.primeiroVencimento).toBe('2027-01-15');
    expect(req.request.body.numeroParcelas).toBe(4);
    req.flush(VAZIO);
  });

  it('sugere o saldo da próxima parcela e só o MASTER estorna o que já foi recebido', () => {
    const carne = {
      id: 'p1',
      forma: 'BOLETO',
      numeroParcelas: 2,
      carne: true,
      situacao: 'PARCIAL',
      valorRecebido: 100,
      valoresParcelas: [250, 250],
      parcelas: [
        {
          id: 'x1',
          numero: 1,
          valor: 250,
          valorPago: 100,
          vencimento: '2027-01-10',
          situacao: 'ATRASADA',
        },
        {
          id: 'x2',
          numero: 2,
          valor: 250,
          valorPago: 0,
          vencimento: '2027-02-10',
          situacao: 'PENDENTE',
        },
      ],
      lancamentos: [],
    } as unknown as Pagamento;
    const { componente, http } = criar({ ...VAZIO, pagamentos: [carne] });
    componente['abrirRecebimento'](carne);
    expect(componente['valorRecebido']).toBe(150);
    // usuário de teste não é MASTER
    expect(componente['podeCancelar'](carne)).toBe(false);
    expect(componente['podeCancelar']({ ...carne, valorRecebido: 0 })).toBe(true);

    componente['receber'](carne);
    const req = http.expectOne('/api/v1/pagamentos/p1/recebimentos');
    expect(req.request.body).toEqual({ valor: 150, observacao: null });
    req.flush(VAZIO);
  });

  it('a recepção estorna quando o MASTER liga a permissão (D-131)', () => {
    const quitado = {
      id: 'p2',
      forma: 'PIX',
      numeroParcelas: 1,
      situacao: 'QUITADO',
      valorRecebido: 100,
      valoresParcelas: [100],
      parcelas: [],
      lancamentos: [],
    } as unknown as Pagamento;
    const { componente } = criar({ ...VAZIO, pagamentos: [quitado] }, true);
    expect(componente['podeCancelar'](quitado)).toBe(true);
  });
});
