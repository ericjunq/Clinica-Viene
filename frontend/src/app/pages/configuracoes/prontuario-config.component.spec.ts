import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import {
  CamposProntuario,
  ConfiguracaoProntuario,
  problemasDaConfiguracao,
} from '../../core/models/prontuario.model';
import { ProntuarioConfigComponent } from './prontuario-config.component';

const SO_EVOLUCAO: CamposProntuario = {
  queixa: false,
  evolucao: true,
  conduta: false,
  procedimentos: false,
  denteRegiao: false,
  encaminhamento: false,
  sigiloReforcado: false,
  emergenciaPermitida: false,
};

const ODONTO: CamposProntuario = {
  ...SO_EVOLUCAO,
  queixa: true,
  conduta: true,
  procedimentos: true,
  denteRegiao: true,
  emergenciaPermitida: true,
};

function configuracao(
  area: 'ODONTOLOGIA' | 'PSICOLOGIA',
  configurada: boolean,
): ConfiguracaoProntuario {
  return {
    id: configurada ? 'c1' : null,
    area,
    configurada,
    campos: configurada ? ODONTO : SO_EVOLUCAO,
    textoSigilo: 'Sigilo reforçado: registre apenas o necessário.',
    atualizadaEm: configurada ? '2026-12-01T12:00:00Z' : null,
  };
}

describe('configuração do prontuário (D-120)', () => {
  it('pede ao menos um campo e dente/região só com procedimentos', () => {
    expect(problemasDaConfiguracao(SO_EVOLUCAO)).toEqual([]);
    expect(
      problemasDaConfiguracao({ ...SO_EVOLUCAO, evolucao: false, sigiloReforcado: true }),
    ).toHaveLength(1);
    expect(problemasDaConfiguracao({ ...SO_EVOLUCAO, denteRegiao: true })[0]).toContain(
      'procedimentos',
    );
  });

  function criar() {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(ProntuarioConfigComponent);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http
      .expectOne('/api/v1/configuracoes-prontuario')
      .flush([configuracao('ODONTOLOGIA', true), configuracao('PSICOLOGIA', false)]);
    http.expectOne('/api/v1/acessos-emergencia').flush([
      {
        id: 'e1',
        pacienteId: 'pa',
        pacienteNome: 'Ana Teste',
        profissionalId: 'pr',
        profissionalNome: 'Dentista Teste',
        inicio: '2026-12-01T12:00:00Z',
        fim: '2026-12-02T12:00:00Z',
        vigente: true,
        justificativa: 'Cobrindo férias da colega',
        conferencia: null,
        usos: [],
      },
    ]);
    http.expectOne('/api/v1/configuracoes-prontuario/exemplos').flush({
      PSICOLOGIA: { ...SO_EVOLUCAO, encaminhamento: true, sigiloReforcado: true },
    });
    fixture.detectChanges();
    return { fixture, http, el: fixture.nativeElement as HTMLElement };
  }

  it('mostra a configuração salva e só libera Salvar quando algo muda', () => {
    const { fixture, http, el } = criar();
    const salvar = () => el.querySelector<HTMLButtonElement>('#salvar-prontuario')!;
    expect(el.querySelector('[data-testid="situacao-prontuario"]')?.textContent).toContain(
      'salva em',
    );
    expect(salvar().disabled).toBe(true);
    expect(el.querySelector('[data-testid="acessos-emergencia"]')?.textContent).toContain(
      'Dentista Teste',
    );

    // desligar procedimentos desliga dente/região junto
    fixture.componentInstance['alterar']('procedimentos', false);
    fixture.detectChanges();
    expect(fixture.componentInstance['campos']().denteRegiao).toBe(false);
    expect(salvar().disabled).toBe(false);

    salvar().click();
    const req = http.expectOne('/api/v1/configuracoes-prontuario/ODONTOLOGIA');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ ...ODONTO, procedimentos: false, denteRegiao: false });
    req.flush({ ...configuracao('ODONTOLOGIA', true), campos: req.request.body });
    fixture.detectChanges();
    expect(salvar().disabled).toBe(true);
    http.verify();
  });

  it('área não configurada: avisa o padrão, oferece o exemplo e alerta emergência na psicologia', () => {
    const { fixture, el } = criar();
    fixture.componentInstance['selecionar']('PSICOLOGIA');
    fixture.detectChanges();
    expect(el.querySelector('[data-testid="situacao-prontuario"]')?.textContent).toContain(
      'ainda não configurada',
    );
    const exemplo = Array.from(el.querySelectorAll('button')).find((b) =>
      b.textContent?.includes('Usar o exemplo'),
    );
    exemplo!.click();
    fixture.detectChanges();
    expect(fixture.componentInstance['campos']().sigiloReforcado).toBe(true);
    expect(el.querySelector('[data-testid="aviso-emergencia-psicologia"]')).toBeNull();

    fixture.componentInstance['alterar']('emergenciaPermitida', true);
    fixture.detectChanges();
    expect(el.querySelector('[data-testid="aviso-emergencia-psicologia"]')).not.toBeNull();
  });
});
