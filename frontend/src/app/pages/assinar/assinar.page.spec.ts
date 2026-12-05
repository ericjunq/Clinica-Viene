import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute } from '@angular/router';
import { AssinarPage } from './assinar.page';

describe('AssinarPage (D-137)', () => {
  function criar(fragmento: string | null) {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { snapshot: { fragment: fragmento } } },
      ],
    });
    const fixture = TestBed.createComponent(AssinarPage);
    fixture.detectChanges();
    return {
      fixture,
      http: TestBed.inject(HttpTestingController),
      el: fixture.nativeElement as HTMLElement,
    };
  }

  it('sem token avisa que o link está incompleto', () => {
    const { el } = criar(null);
    expect(el.textContent).toContain('Link incompleto');
  });

  it('confere o CPF, mostra os procedimentos e assina com o nome digitado', () => {
    const token = 'a'.repeat(43);
    const { fixture, http, el } = criar(token);
    const pagina = fixture.componentInstance;
    pagina['cpf'].setValue('529.982.247-25');
    pagina['conferir']();
    const resumo = http.expectOne('/api/v1/publico/assinaturas-procedimento/resumo');
    expect(resumo.request.headers.get('X-Assinatura-Procedimento')).toBe(token);
    expect(resumo.request.body).toEqual({ cpf: '529.982.247-25' });
    resumo.flush({
      pacienteNome: 'Ana Teste',
      profissionalNome: 'Dentista Teste',
      atendidoEm: '05/12/2026 às 10:00:00',
      procedimentos: [
        {
          categoriaId: 'c1',
          categoriaCodigo: 'CLINICA',
          categoriaNome: 'Clínica geral',
          descricao: 'Restauração',
          denteRegiao: '36',
        },
      ],
      signatario: 'Ana Teste',
      papel: 'Paciente',
      declaracao: 'Declaro que…',
    });
    fixture.detectChanges();
    expect(el.querySelector('[data-testid="procedimentos"]')?.textContent).toContain('Restauração');

    pagina['metodo'].set('NOME_DIGITADO');
    pagina['nomeDigitado'] = 'Ana Teste';
    expect(pagina['pronto']()).toBe(false);
    pagina['declaracao'].set(true);
    pagina['assinar']();
    const assinar = http.expectOne('/api/v1/publico/assinaturas-procedimento/assinar');
    expect(assinar.request.body).toEqual({
      cpf: '529.982.247-25',
      assinatura: { metodo: 'NOME_DIGITADO', imagem: null, nomeDigitado: 'Ana Teste' },
      declaracao: true,
    });
    assinar.flush({
      nomeSignatario: 'Ana Teste',
      tipoSignatario: 'PACIENTE',
      metodo: 'NOME_DIGITADO',
      assinadoEm: '2026-12-05T13:00:00Z',
    });
    fixture.detectChanges();
    expect(el.querySelector('[data-testid="assinatura-concluida"]')).not.toBeNull();
    http.verify();
  });
});
