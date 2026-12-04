import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { FinanceiroService } from './financeiro.service';

describe('FinanceiroService', () => {
  let servico: FinanceiroService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    servico = TestBed.inject(FinanceiroService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('cria taxa com vigência e repasse por categoria', async () => {
    const taxa = firstValueFrom(
      servico.criarTaxa({
        forma: 'CREDITO',
        parcelas: 3,
        percentual: 6.12,
        valorFixo: null,
        provedor: null,
        vigenciaInicio: '2026-12-04',
      }),
    );
    const r1 = http.expectOne('/api/v1/financeiro/configuracao/taxas');
    expect(r1.request.method).toBe('POST');
    expect(r1.request.body).toMatchObject({
      forma: 'CREDITO',
      parcelas: 3,
      vigenciaInicio: '2026-12-04',
    });
    r1.flush({ id: 't1' });
    await taxa;

    const repasse = firstValueFrom(servico.criarRepasse('cat', 50, '2027-01-01'));
    const r2 = http.expectOne('/api/v1/financeiro/configuracao/repasses');
    expect(r2.request.body).toEqual({
      categoriaId: 'cat',
      percentualProfissional: 50,
      vigenciaInicio: '2027-01-01',
    });
    r2.flush({ id: 'r1' });
    await repasse;
  });

  it('salva a configuração geral com PUT e carrega o exemplo', async () => {
    const geral = firstValueFrom(
      servico.salvarGeral({
        limiteDescontoPercentual: 10,
        modoCalculo: 'GARANTIR_LIQUIDO',
        momentoRepasseCarne: 'CONFORME_PAGAMENTO',
        jurosCarneMensal: 0,
        adminPodeEstornar: false,
      }),
    );
    const r1 = http.expectOne('/api/v1/financeiro/configuracao/geral');
    expect(r1.request.method).toBe('PUT');
    r1.flush({});
    await geral;

    const exemplo = firstValueFrom(servico.carregarExemplo());
    http
      .expectOne('/api/v1/financeiro/configuracao/exemplos')
      .flush({ taxas: 16, repasses: 8, configuracaoGeral: true });
    expect((await exemplo).taxas).toBe(16);
  });

  it('simula o orçamento e um valor avulso (D-129)', async () => {
    const doOrcamento = firstValueFrom(servico.simularOrcamento('o1'));
    http.expectOne({ method: 'GET', url: '/api/v1/orcamentos/o1/simulacao' }).flush({ opcoes: [] });
    await doOrcamento;

    const avulsa = firstValueFrom(servico.simular(1000));
    const req = http.expectOne(
      (r) => r.method === 'GET' && r.url === '/api/v1/financeiro/simulacao',
    );
    expect(req.request.params.get('valor')).toBe('1000.00');
    req.flush({ opcoes: [] });
    await avulsa;
  });
});
