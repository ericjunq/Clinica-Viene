import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AvisoChegada, AvisosService, enderecoWebSocket, textoDoAviso } from './avisos.service';
import { PainelAvisosService } from './painel-avisos.service';

const AVISO: AvisoChegada = {
  tipo: 'PACIENTE_CHEGOU',
  agendamentoId: 'a1',
  pacienteNome: 'Ana Teste',
  consultorioNome: 'Consultório 1',
  inicio: '2026-12-02T12:00:00Z',
  chegadaEm: '2026-12-02T11:55:00Z',
};

describe('aviso de chegada — Ciente', () => {
  function criar() {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    return {
      servico: TestBed.inject(AvisosService),
      painel: TestBed.inject(PainelAvisosService),
      http: TestBed.inject(HttpTestingController),
    };
  }

  it('fica no painel até "Ciente" e, ao clicar, registra no sistema', () => {
    const { servico, painel, http } = criar();

    servico['mostrar'](AVISO);
    const [aviso] = painel.avisos();
    expect(aviso).toMatchObject({ tipo: 'chegada', texto: textoDoAviso(AVISO) });
    expect(aviso.acoes.map((a) => a.rotulo)).toEqual(['Ciente']);
    // nada é registrado só por mostrar
    http.expectNone('/api/v1/agendamentos/a1/aviso-chegada/ciente');

    painel.agir(aviso, aviso.acoes[0]);
    const req = http.expectOne('/api/v1/agendamentos/a1/aviso-chegada/ciente');
    expect(req.request.method).toBe('POST');
    req.flush({ id: 'a1' });
    expect(painel.avisos()).toEqual([]);
    http.verify();
  });

  it('um aviso de horários não apaga o de chegada que espera o "Ciente"', () => {
    const { servico, painel } = criar();
    servico['mostrar'](AVISO);
    servico['mostrar']({
      tipo: 'HORARIO_BLOQUEADO',
      referenciaId: 'e1',
      texto: 'A MASTER bloqueou seu horário',
    });
    expect(painel.avisos().map((a) => a.tipo)).toEqual(['chegada', 'info']);
  });
});

describe('avisos em tempo real', () => {
  it('usa ws/wss na mesma origem do app', () => {
    expect(enderecoWebSocket({ protocol: 'http:', host: 'localhost:4200' })).toBe(
      'ws://localhost:4200/api/v1/ws',
    );
    expect(enderecoWebSocket({ protocol: 'https:', host: 'clinica.exemplo' })).toBe(
      'wss://clinica.exemplo/api/v1/ws',
    );
  });

  it('monta o texto do aviso de chegada com a hora da clínica', () => {
    expect(textoDoAviso(AVISO)).toBe(
      'Paciente chegou: Ana Teste — Consultório 1 (consulta das 09:00)',
    );
  });
});
