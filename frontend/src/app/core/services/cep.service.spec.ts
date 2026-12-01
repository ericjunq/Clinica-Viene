import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { FormControl, FormGroup } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { CepService, cepCompleto, preencherVazios } from './cep.service';

describe('endereço pelo CEP (D-119)', () => {
  it('só consulta com os 8 números', () => {
    expect(cepCompleto('45000-00')).toBeNull();
    expect(cepCompleto('45000-000')).toBe('45000000');
  });

  it('preenche só os campos vazios (não apaga o que a pessoa digitou)', () => {
    const grupo = new FormGroup({
      logradouro: new FormControl('Rua que a pessoa digitou'),
      bairro: new FormControl(''),
      cidade: new FormControl(''),
      uf: new FormControl(''),
    });
    preencherVazios(grupo, {
      cep: '45000000',
      logradouro: 'Rua Fictícia',
      bairro: 'Centro',
      cidade: 'Vitória da Conquista',
      uf: 'BA',
    });
    expect(grupo.getRawValue()).toEqual({
      logradouro: 'Rua que a pessoa digitou',
      bairro: 'Centro',
      cidade: 'Vitória da Conquista',
      uf: 'BA',
    });
  });

  it('usa a rota pública no cadastro e devolve null quando não acha ou dá erro', async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const servico = TestBed.inject(CepService);
    const http = TestBed.inject(HttpTestingController);

    const achado = firstValueFrom(servico.buscar('45000000', true));
    http.expectOne('/api/v1/publico/cep/45000000').flush({ cep: '45000000', uf: 'BA' });
    expect((await achado)?.uf).toBe('BA');

    const naoAchou = firstValueFrom(servico.buscar('99999999', false));
    http.expectOne('/api/v1/cep/99999999').flush(null, { status: 204, statusText: 'No Content' });
    expect(await naoAchou).toBeNull();

    const erro = firstValueFrom(servico.buscar('12345678', true));
    http
      .expectOne('/api/v1/publico/cep/12345678')
      .flush(null, { status: 429, statusText: 'Too Many Requests' });
    expect(await erro).toBeNull();
    http.verify();
  });
});
