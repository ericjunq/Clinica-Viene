import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { UsuarioService } from './usuario.service';

describe('UsuarioService', () => {
  let servico: UsuarioService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    servico = TestBed.inject(UsuarioService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('edita os dados com PUT (sem CPF nem perfil)', async () => {
    const chamada = firstValueFrom(
      servico.atualizar('u1', {
        nomeCompleto: 'Nome',
        email: 'a@exemplo.com',
        telefone: null,
        areaAtuacao: null,
        conselho: null,
        numeroRegistro: null,
        ufRegistro: null,
      }),
    );
    const req = http.expectOne('/api/v1/usuarios/u1');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).not.toHaveProperty('cpf');
    expect(req.request.body).not.toHaveProperty('perfil');
    req.flush({});
    await chamada;
  });

  it('muda o perfil com PATCH levando o registro profissional', async () => {
    const chamada = firstValueFrom(
      servico.alterarPerfil('u1', 'PROFISSIONAL', {
        areaAtuacao: 'PSICOLOGIA',
        conselho: 'CRP',
        numeroRegistro: '123',
        ufRegistro: 'BA',
      }),
    );
    const req = http.expectOne('/api/v1/usuarios/u1/perfil');
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({
      perfil: 'PROFISSIONAL',
      areaAtuacao: 'PSICOLOGIA',
      conselho: 'CRP',
      numeroRegistro: '123',
      ufRegistro: 'BA',
    });
    req.flush({});
    await chamada;
  });

  it('solicita novo MASTER e o DEV atende com a senha provisória (D-114)', async () => {
    const pedir = firstValueFrom(
      servico.solicitarMaster({
        nomeCompleto: 'Sócia',
        cpf: '529.982.247-25',
        email: 's@exemplo.com',
        telefone: null,
        justificativa: 'Nova sócia',
      }),
    );
    const r1 = http.expectOne('/api/v1/solicitacoes-master');
    expect(r1.request.method).toBe('POST');
    expect(r1.request.body.justificativa).toBe('Nova sócia');
    r1.flush({ id: 's1', situacao: 'PENDENTE' });
    await pedir;

    const atender = firstValueFrom(servico.atenderSolicitacaoMaster('s1', 'Senha#Provisoria1'));
    const r2 = http.expectOne('/api/v1/solicitacoes-master/s1/atender');
    expect(r2.request.body).toEqual({ senhaProvisoria: 'Senha#Provisoria1' });
    r2.flush({ id: 's1', situacao: 'ATENDIDA' });
    expect((await atender).situacao).toBe('ATENDIDA');

    const recusar = firstValueFrom(servico.recusarSolicitacaoMaster('s2', null));
    const r3 = http.expectOne('/api/v1/solicitacoes-master/s2/recusar');
    expect(r3.request.body).toEqual({ motivo: null });
    r3.flush({ id: 's2', situacao: 'RECUSADA' });
    await recusar;
  });

  it('pede a promoção de um ADMIN e o DEV aprova sem senha (D-117)', async () => {
    const pedir = firstValueFrom(servico.solicitarPromocaoMaster('u1', 'Vai dividir a gestão'));
    const r1 = http.expectOne('/api/v1/solicitacoes-master/promocao');
    expect(r1.request.body).toEqual({ usuarioId: 'u1', justificativa: 'Vai dividir a gestão' });
    r1.flush({ id: 's3', tipo: 'PROMOCAO', situacao: 'PENDENTE' });
    expect((await pedir).tipo).toBe('PROMOCAO');

    const aprovar = firstValueFrom(servico.atenderSolicitacaoMaster('s3', null));
    const r2 = http.expectOne('/api/v1/solicitacoes-master/s3/atender');
    expect(r2.request.body).toEqual({ senhaProvisoria: null });
    r2.flush({ id: 's3', situacao: 'ATENDIDA' });
    await aprovar;
  });
});
