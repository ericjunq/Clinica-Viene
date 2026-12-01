import { FormularioCadastro } from '../../core/models/cadastro.model';
import { pendenciasDaFicha } from './pendencias-ficha';

function formulario(termos: { id: string; obrigatorio: boolean }[]): FormularioCadastro {
  return {
    anamnese: {
      id: 'm1',
      titulo: 'Ficha',
      versao: 1,
      perguntas: [
        { codigo: 'alergia', texto: 'Tem alergia?', tipo: 'SIM_NAO', obrigatoria: true },
        { codigo: 'obs', texto: 'Observações', tipo: 'TEXTO_LONGO', obrigatoria: false },
      ],
    },
    termos,
  } as unknown as FormularioCadastro;
}

const POLITICA = { id: 't1', obrigatorio: true };

describe('pendências para conferir a ficha (Melhorias)', () => {
  it('libera quando os dados estão certos, as obrigatórias respondidas e a política marcada', () => {
    expect(
      pendenciasDaFicha(
        formulario([POLITICA]),
        true,
        { alergia: { valor: 'NAO', valores: [], detalhe: null } },
        { t1: true },
      ),
    ).toEqual([]);
  });

  it('lista dados inválidos, perguntas sem resposta e política não marcada', () => {
    const faltando = pendenciasDaFicha(formulario([POLITICA]), false, {}, { t1: false });
    expect(faltando).toHaveLength(3);
    expect(faltando[1]).toContain('1 pergunta obrigatória');
    expect(faltando[2]).toContain('política de privacidade');
  });

  it('avisa quando a clínica não publicou a política (não dá para concluir)', () => {
    const faltando = pendenciasDaFicha(
      formulario([]),
      true,
      { alergia: { valor: 'SIM', valores: [], detalhe: null } },
      {},
    );
    expect(faltando).toEqual([
      'A clínica ainda não publicou a política de privacidade: avise a recepção antes de continuar.',
    ]);
  });
});
