import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { RegistroAtendimento } from '../../core/models/prontuario.model';
import { AssinaturaPacienteComponent } from './assinatura-paciente.component';

const REGISTRO = {
  id: 'r1',
  area: 'ODONTOLOGIA',
  profissionalNome: 'Dentista Teste',
  agendamentoId: null,
  atendidoEm: '2026-12-05T13:00:00Z',
  assinadoEm: '2026-12-05T13:30:00Z',
  alertaFicha: null,
  restrito: false,
  conteudo: {
    campos: {} as never,
    queixa: 'não deve aparecer na tela do paciente',
    evolucao: null,
    conduta: null,
    encaminhamento: null,
    procedimentos: [
      {
        categoriaId: 'c1',
        categoriaCodigo: 'CLINICA',
        categoriaNome: 'Clínica geral',
        descricao: 'Restauração',
        denteRegiao: '36',
      },
    ],
  },
  integro: true,
  meu: true,
  adendos: [],
  pedeAssinaturaPaciente: true,
  assinaturaPaciente: null,
  enviadoARecepcao: false,
} as RegistroAtendimento;

describe('AssinaturaPacienteComponent (D-136)', () => {
  it('mostra só os procedimentos e envia o nome digitado com a declaração', () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(AssinaturaPacienteComponent);
    fixture.componentRef.setInput('registro', REGISTRO);
    fixture.componentRef.setInput('pacienteNome', 'Ana Teste');
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.textContent).toContain('Restauração');
    expect(el.textContent).not.toContain('não deve aparecer');

    const c = fixture.componentInstance;
    const emitido: unknown[] = [];
    c.assinado.subscribe((a) => emitido.push(a));
    c['metodo'].set('NOME_DIGITADO');
    c['nomeDigitado'] = ' Ana Teste ';
    expect(c['pronto']()).toBe(false); // falta a declaração
    c['declaracao'].set(true);
    expect(c['pronto']()).toBe(true);
    c['assinar']();

    const http = TestBed.inject(HttpTestingController);
    const req = http.expectOne('/api/v1/registros-atendimento/r1/assinatura-paciente');
    expect(req.request.body).toEqual({
      assinatura: { metodo: 'NOME_DIGITADO', imagem: null, nomeDigitado: 'Ana Teste' },
      declaracao: true,
    });
    req.flush({
      nomeSignatario: 'Ana Teste',
      tipoSignatario: 'PACIENTE',
      metodo: 'NOME_DIGITADO',
      assinadoEm: '2026-12-05T13:31:00Z',
    });
    expect(emitido).toHaveLength(1);
    http.verify();
  });
});
