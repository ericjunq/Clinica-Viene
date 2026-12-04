import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { RepassesDoProfissional, ResumoRepasse } from '../../core/models/financeiro.model';
import { RepassesComponent } from './repasses.component';

const RESUMO: ResumoRepasse = {
  profissionalId: 'p1',
  profissionalNome: 'Dentista Um',
  devido: 600,
  liberado: 433.33,
  pago: 0,
  aPagar: 433.33,
  aguardando: 166.67,
};

describe('RepassesComponent (D-131)', () => {
  function criar() {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(RepassesComponent);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('/api/v1/financeiro/repasses').flush([RESUMO]);
    fixture.detectChanges();
    return { componente: fixture.componentInstance, http, fixture };
  }

  it('mostra o resumo e abre o detalhe do profissional', () => {
    const { componente, http, fixture } = criar();
    expect(fixture.nativeElement.textContent).toContain('Dentista Um');
    componente['abrir'](RESUMO);
    http
      .expectOne('/api/v1/financeiro/repasses/p1')
      .flush({ resumo: RESUMO, repasses: [], acertos: [] } as RepassesDoProfissional);
    expect(componente['aberto']()?.resumo.aPagar).toBe(433.33);
    // clicar de novo fecha
    componente['abrir'](RESUMO);
    expect(componente['aberto']()).toBeNull();
  });

  it('registra o acerto depois de confirmar', () => {
    const { componente, http } = criar();
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    componente['observacao'] = 'PIX';
    componente['acertar']({ resumo: RESUMO, repasses: [], acertos: [] });
    const req = http.expectOne('/api/v1/financeiro/repasses/p1/acertos');
    expect(req.request.body).toEqual({ observacao: 'PIX' });
    req.flush({ resumo: { ...RESUMO, aPagar: 0, pago: 433.33 }, repasses: [], acertos: [] });
    http.expectOne('/api/v1/financeiro/repasses').flush([{ ...RESUMO, aPagar: 0 }]);
    expect(componente['resumos']()[0].aPagar).toBe(0);
    http.verify();
  });
});
