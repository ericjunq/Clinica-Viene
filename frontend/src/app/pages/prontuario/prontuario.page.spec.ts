import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import {
  CamposProntuario,
  Prontuario,
  montarRegistro,
  precisaCiencia,
  procedimentosDaConsulta,
  registroVazio,
} from '../../core/models/prontuario.model';
import { ProntuarioPage } from './prontuario.page';

const ODONTO: CamposProntuario = {
  queixa: true,
  evolucao: true,
  conduta: true,
  procedimentos: true,
  denteRegiao: true,
  encaminhamento: false,
  sigiloReforcado: false,
  emergenciaPermitida: true,
};

const PRONTUARIO: Prontuario = {
  pacienteId: 'pa',
  pacienteNome: 'Ana Teste',
  pacienteIdade: 36,
  alertaFicha: 'FICHA_NAO_REVISADA',
  configuracao: {
    id: 'c1',
    area: 'ODONTOLOGIA',
    configurada: true,
    campos: ODONTO,
    textoSigilo: 'Sigilo',
    atualizadaEm: '2026-12-01T12:00:00Z',
  },
  registros: [
    {
      id: 'r1',
      area: 'ODONTOLOGIA',
      profissionalNome: 'Dentista Teste',
      agendamentoId: null,
      atendidoEm: '2026-11-20T13:00:00Z',
      assinadoEm: '2026-11-20T13:30:00Z',
      alertaFicha: null,
      restrito: false,
      conteudo: {
        campos: ODONTO,
        queixa: null,
        evolucao: 'Profilaxia',
        conduta: null,
        encaminhamento: null,
        procedimentos: [],
      },
      integro: true,
      meu: true,
      adendos: [],
      pedeAssinaturaPaciente: false,
      assinaturaPaciente: null,
      enviadoARecepcao: false,
    },
    {
      id: 'r2',
      area: 'PSICOLOGIA',
      profissionalNome: 'Psicóloga Teste',
      agendamentoId: null,
      atendidoEm: '2026-11-10T13:00:00Z',
      assinadoEm: '2026-11-10T13:30:00Z',
      alertaFicha: null,
      restrito: true,
      conteudo: null,
      integro: true,
      meu: false,
      adendos: [],
      pedeAssinaturaPaciente: false,
      assinaturaPaciente: null,
      enviadoARecepcao: false,
    },
  ],
};

const CATEGORIAS = [
  { id: 'cat-imp', areaAtuacao: 'ODONTOLOGIA', codigo: 'IMPLANTE', nome: 'Implante', ativa: true },
  {
    id: 'cat-cli',
    areaAtuacao: 'ODONTOLOGIA',
    codigo: 'CLINICA',
    nome: 'Clínica geral',
    ativa: true,
  },
];

describe('registro de atendimento (D-121)', () => {
  const codigo = (id: string) => CATEGORIAS.find((c) => c.id === id)?.codigo;

  it('itens da consulta viram procedimentos e a ciência só é pedida em cirurgia/implante com alerta', () => {
    const procs = procedimentosDaConsulta([
      { categoriaId: 'cat-imp', descricao: 'Implante 46' },
      { categoriaId: 'cat-cli', descricao: null },
    ]);
    expect(procs[1]).toEqual({ categoriaId: 'cat-cli', descricao: '', denteRegiao: '' });
    expect(precisaCiencia(procs, codigo, 'FICHA_VENCIDA')).toBe(true);
    expect(precisaCiencia(procs, codigo, null)).toBe(false);
    expect(precisaCiencia([procs[1]], codigo, 'SEM_FICHA')).toBe(false);
  });

  it('monta só os campos ligados, sem texto vazio', () => {
    const r = montarRegistro(
      { ...ODONTO, denteRegiao: false },
      { queixa: '  ', evolucao: ' Ok ', conduta: '', encaminhamento: 'ignorado' },
      [
        { categoriaId: 'cat-cli', descricao: ' Restauração ', denteRegiao: '36' },
        { categoriaId: '', descricao: 'sem categoria', denteRegiao: '' },
      ],
      'ag1',
      false,
    );
    expect(r).toEqual({
      agendamentoId: 'ag1',
      queixa: null,
      evolucao: 'Ok',
      conduta: null,
      encaminhamento: null,
      procedimentos: [{ categoriaId: 'cat-cli', descricao: 'Restauração', denteRegiao: null }],
      cienteAlertaFicha: null,
    });
    expect(registroVazio({ ...r, evolucao: null, procedimentos: [] })).toBe(true);
  });
});

describe('ProntuarioPage', () => {
  function criar(agendamento: string | null) {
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
              queryParamMap: convertToParamMap(agendamento ? { agendamento } : {}),
            },
          },
        },
      ],
    });
    const fixture = TestBed.createComponent(ProntuarioPage);
    fixture.detectChanges();
    return {
      fixture,
      http: TestBed.inject(HttpTestingController),
      el: fixture.nativeElement as HTMLElement,
    };
  }

  it('com vínculo: alerta da ficha, consulta pré-preenche, registra com ciência e mostra outra área restrita', () => {
    const { fixture, http, el } = criar('ag1');
    http.expectOne('/api/v1/pacientes/pa/acesso-clinico').flush({
      vinculado: true,
      emergenciaAte: null,
      emergenciaPermitida: true,
      duracaoEmergenciaHoras: 24,
    });
    http.expectOne('/api/v1/pacientes/pa/prontuario').flush(PRONTUARIO);
    http.expectOne('/api/v1/categorias-procedimento?area=ODONTOLOGIA').flush(CATEGORIAS);
    http.expectOne('/api/v1/agendamentos/ag1').flush({
      id: 'ag1',
      itens: [
        {
          categoriaId: 'cat-imp',
          categoriaCodigo: 'IMPLANTE',
          categoriaNome: 'Implante',
          descricao: 'Implante 46',
        },
      ],
    });
    fixture.detectChanges();

    expect(el.querySelector('[data-testid="alerta-ficha"]')?.textContent).toContain(
      'não foi revisada',
    );
    expect(el.querySelectorAll('[data-testid="procedimento"]')).toHaveLength(1);
    expect(el.querySelector('[data-testid="ciencia-ficha"]')).not.toBeNull();
    expect(el.querySelector('[data-testid="idade"]')?.textContent).toContain('36 anos');
    // o profissional não baixa o PDF assinado (traz CPF e contatos — D-139)
    expect(el.textContent).not.toContain('Baixar PDF');
    const registros = el.querySelectorAll('[data-testid="registro"]');
    expect(registros[0].textContent).toContain('Profilaxia');
    expect(registros[1].textContent).toContain('restrito');

    // sem ciência não envia
    const pagina = fixture.componentInstance;
    pagina['registrar']();
    fixture.detectChanges();
    expect(el.textContent).toContain('Confirme que está ciente');

    vi.spyOn(window, 'confirm').mockReturnValue(true);
    pagina['ciente'] = true;
    pagina['texto'].evolucao = 'Implante instalado';
    pagina['registrar']();
    const req = http.expectOne('/api/v1/pacientes/pa/prontuario/registros');
    expect(req.request.body).toEqual({
      agendamentoId: 'ag1',
      queixa: null,
      evolucao: 'Implante instalado',
      conduta: null,
      encaminhamento: null,
      procedimentos: [{ categoriaId: 'cat-imp', descricao: 'Implante 46', denteRegiao: null }],
      cienteAlertaFicha: true,
    });
    // com procedimento, o painel de assinatura do paciente abre na hora (D-135)
    req.flush({
      ...PRONTUARIO.registros[0],
      id: 'r-novo',
      pedeAssinaturaPaciente: true,
      conteudo: {
        ...PRONTUARIO.registros[0].conteudo!,
        procedimentos: [
          {
            categoriaId: 'cat-imp',
            categoriaCodigo: 'IMPLANTE',
            categoriaNome: 'Implante',
            descricao: 'Implante 46',
            denteRegiao: null,
          },
        ],
      },
    });
    http.expectOne('/api/v1/pacientes/pa/prontuario').flush(PRONTUARIO);
    fixture.detectChanges();
    expect(el.querySelector('[data-testid="assinatura-paciente"]')?.textContent).toContain(
      'Implante 46',
    );
    http.verify();
  });

  it('envia os procedimentos à recepção com valor opcional (D-140)', () => {
    const { fixture, http } = criar(null);
    http.expectOne('/api/v1/pacientes/pa/acesso-clinico').flush({
      vinculado: true,
      emergenciaAte: null,
      emergenciaPermitida: true,
      duracaoEmergenciaHoras: 24,
    });
    const comProcedimentos: Prontuario = {
      ...PRONTUARIO,
      registros: [
        {
          ...PRONTUARIO.registros[0],
          conteudo: {
            ...PRONTUARIO.registros[0].conteudo!,
            procedimentos: [
              {
                categoriaId: 'cat-cli',
                categoriaCodigo: 'CLINICA',
                categoriaNome: 'Clínica geral',
                descricao: 'Restauração',
                denteRegiao: '36',
              },
              {
                categoriaId: 'cat-cli',
                categoriaCodigo: 'CLINICA',
                categoriaNome: 'Clínica geral',
                descricao: 'Profilaxia',
                denteRegiao: null,
              },
            ],
          },
        },
      ],
    };
    http.expectOne('/api/v1/pacientes/pa/prontuario').flush(comProcedimentos);
    http.expectOne('/api/v1/categorias-procedimento?area=ODONTOLOGIA').flush(CATEGORIAS);
    fixture.detectChanges();

    const pagina = fixture.componentInstance;
    pagina['abrirEnvio'](comProcedimentos.registros[0]);
    pagina['valoresEnvio'] = [150, null];
    pagina['enviarARecepcao'](comProcedimentos.registros[0]);
    const req = http.expectOne('/api/v1/registros-atendimento/r1/pedido-orcamento');
    expect(req.request.body).toEqual({ valores: ['150.00', null] });
    req.flush({});
    http.expectOne('/api/v1/pacientes/pa/prontuario').flush(comProcedimentos);
    http.verify();
  });

  it('sem vínculo: oferece o acesso de emergência e depois abre o prontuário', () => {
    const { fixture, http, el } = criar(null);
    http.expectOne('/api/v1/pacientes/pa/acesso-clinico').flush({
      vinculado: false,
      emergenciaAte: null,
      emergenciaPermitida: true,
      duracaoEmergenciaHoras: 24,
    });
    fixture.detectChanges();
    expect(el.querySelector('[data-testid="sem-acesso"]')?.textContent).toContain('24 horas');
    const botao = el.querySelector<HTMLButtonElement>('#abrir-emergencia')!;
    expect(botao.disabled).toBe(true);

    fixture.componentInstance['justificativa'] = 'Cobrindo as férias da colega responsável.';
    fixture.componentInstance['abrirEmergencia']();
    const req = http.expectOne('/api/v1/pacientes/pa/acesso-emergencia');
    expect(req.request.body).toEqual({
      justificativa: 'Cobrindo as férias da colega responsável.',
    });
    req.flush({ id: 'e1', fim: '2026-12-02T12:00:00Z' });
    http.expectOne('/api/v1/pacientes/pa/prontuario').flush({ ...PRONTUARIO, registros: [] });
    http.expectOne('/api/v1/categorias-procedimento?area=ODONTOLOGIA').flush(CATEGORIAS);
    fixture.detectChanges();
    expect(el.querySelector('[data-testid="emergencia-vigente"]')).not.toBeNull();
    http.verify();
  });
});
