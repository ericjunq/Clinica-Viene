import {
  OpcaoPagamento,
  Taxa,
  arredondarMeioParaPar,
  linhasDeTaxa,
  previaDesconto,
  resumoParcelas,
  rotuloOpcao,
  rotuloTaxa,
} from './financeiro.model';

function taxa(parcial: Partial<Taxa>): Taxa {
  return {
    id: 'x',
    forma: 'CREDITO',
    parcelas: 1,
    percentual: 3.15,
    valorFixo: 0,
    provedor: null,
    vigenciaInicio: '2026-12-04',
    situacao: 'VIGENTE',
    criadoPor: null,
    criadoEm: '2026-12-04T10:00:00Z',
    ...parcial,
  };
}

describe('financeiro — taxas', () => {
  it('agrupa por forma/parcelas com a vigente e a próxima agendada, na ordem das formas', () => {
    const linhas = linhasDeTaxa([
      taxa({ id: 'c3', parcelas: 3, percentual: 6.12 }),
      taxa({
        id: 'c3-jan',
        parcelas: 3,
        percentual: 6.5,
        situacao: 'AGENDADA',
        vigenciaInicio: '2027-01-01',
      }),
      taxa({
        id: 'c3-dez',
        parcelas: 3,
        percentual: 6.3,
        situacao: 'AGENDADA',
        vigenciaInicio: '2026-12-20',
      }),
      taxa({ id: 'antiga', parcelas: 3, situacao: 'ANTERIOR' }),
      taxa({ id: 'pix', forma: 'PIX', percentual: 0 }),
      taxa({ id: 'c1' }),
    ]);
    expect(linhas.map((l) => rotuloTaxa(l.forma, l.parcelas))).toEqual([
      'PIX',
      'Crédito 1x',
      'Crédito 3x',
    ]);
    const c3 = linhas[2];
    expect(c3.vigente?.id).toBe('c3');
    expect(c3.agendada?.id).toBe('c3-dez');
  });
});

describe('financeiro — prévia do desconto', () => {
  it('calcula em % e em reais e avisa quando passa do limite', () => {
    expect(previaDesconto(1000, 'PERCENTUAL', 10, 10)).toEqual({
      valorDesconto: 100,
      valorFinal: 900,
      percentual: 10,
      acimaDoLimite: false,
    });
    expect(previaDesconto(1000, 'VALOR', 150, 10).acimaDoLimite).toBe(true);
    expect(previaDesconto(1000, null, null, 10).valorFinal).toBe(1000);
  });

  it('arredonda meio para o par, como o backend', () => {
    expect(arredondarMeioParaPar(0.125)).toBe(0.12);
    expect(arredondarMeioParaPar(0.135)).toBe(0.14);
    expect(arredondarMeioParaPar(33.3333)).toBe(33.33);
  });
});

describe('simulação de pagamento (D-129)', () => {
  function opcao(parcial: Partial<OpcaoPagamento>): OpcaoPagamento {
    return {
      forma: 'PIX',
      numeroParcelas: 1,
      carne: false,
      percentualTaxa: 0,
      valorFixo: 0,
      valorCobrado: 0,
      valorTaxa: 0,
      valorJuros: 0,
      valoresParcelas: [],
      ...parcial,
    };
  }

  it('dá nome a cada opção', () => {
    expect(rotuloOpcao(opcao({ forma: 'PIX' }))).toBe('PIX');
    expect(rotuloOpcao(opcao({ forma: 'CREDITO', numeroParcelas: 3 }))).toBe('Crédito 3x');
    expect(rotuloOpcao(opcao({ forma: 'BOLETO' }))).toBe('Boleto à vista');
    expect(rotuloOpcao(opcao({ forma: 'BOLETO', numeroParcelas: 4, carne: true }))).toBe(
      'Carnê 4x',
    );
  });

  it('agrupa parcelas iguais em sequência', () => {
    expect(resumoParcelas([355.07, 355.06, 355.06])).toBe('R$ 355,07 + 2× R$ 355,06');
    expect(resumoParcelas([...Array(11).fill(95.13), 95.12])).toBe('11× R$ 95,13 + R$ 95,12');
    expect(resumoParcelas([1000])).toBe('R$ 1.000,00');
  });
});
