import { Taxa, linhasDeTaxa, rotuloTaxa } from './financeiro.model';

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
