import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { FichaSaude, FichaSaudeResumo } from '../../core/models/ficha-saude.model';
import { FichaSaudePage } from './ficha-saude.page';

const RESUMO = {
  id: 'f1',
  pacienteId: 'pa',
  pacienteNome: 'Ana Teste',
  pacienteIdade: 41,
  modeloTitulo: 'Ficha odontológica',
  assinadaEm: '2026-12-01T12:00:00Z',
  validadeMeses: 18,
  validaAte: '2028-06-01',
  vencida: false,
  quantidadeAlertas: 1,
  ultimaRevisaoEm: null,
  maisRecente: true,
} as FichaSaudeResumo;

const FICHA: FichaSaude = {
  resumo: RESUMO,
  alertas: [{ pergunta: 'Tem alergia?', resposta: 'Sim — Dipirona', alerta: true }],
  secoes: [
    {
      nome: 'Saúde',
      itens: [{ pergunta: 'Tem alergia?', resposta: 'Sim — Dipirona', alerta: true }],
    },
  ],
  acompanhante: null,
  revisoes: [],
};

describe('FichaSaudePage', () => {
  function criar() {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: {
              paramMap: convertToParamMap({ id: 'pa' }),
              queryParamMap: convertToParamMap({ agendamento: 'ag1' }),
            },
          },
        },
      ],
    });
    const fixture = TestBed.createComponent(FichaSaudePage);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('/api/v1/pacientes/pa/fichas-saude').flush([RESUMO]);
    http.expectOne('/api/v1/fichas-saude/f1').flush(FICHA);
    fixture.detectChanges();
    return { fixture, http, el: fixture.nativeElement as HTMLElement };
  }

  it('abre a ficha mais recente com os alertas clínicos no topo', () => {
    const { el } = criar();
    expect(el.querySelector('h1')?.textContent).toContain('Ana Teste');
    expect(el.querySelector('[data-testid="alertas"]')?.textContent).toContain('Dipirona');
    expect(el.querySelector('[data-testid="validade"]')?.textContent).toContain('Válida até');
    expect(el.querySelector('[data-testid="idade"]')?.textContent).toContain('41 anos');
    expect(el.textContent).not.toContain('PDF assinado');
  });

  it('"Revisei com o paciente" registra a revisão ligada à consulta', () => {
    const { fixture, http } = criar();
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    fixture.componentInstance['revisar'](FICHA);
    const req = http.expectOne('/api/v1/fichas-saude/f1/revisoes');
    expect(req.request.body).toEqual({ agendamentoId: 'ag1' });
    req.flush({ ...RESUMO, ultimaRevisaoEm: '2026-12-01T13:00:00Z' });
    // recarrega a ficha para mostrar a revisão
    http.expectOne('/api/v1/fichas-saude/f1').flush({
      ...FICHA,
      revisoes: [{ profissionalNome: 'Dentista', revisadaEm: '2026-12-01T13:00:00Z' }],
    });
    http.verify();
  });
});
