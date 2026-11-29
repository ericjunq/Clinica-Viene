import { Agendamento, StatusAgendamento } from './agenda.model';
import { agruparConsultasDoDia, consultasParaLembrar } from './consultas-do-dia';

/** Consulta no dia 02/12/2026 entre as horas (UTC) dadas. */
function consulta(id: string, inicio: string, fim: string, status: StatusAgendamento): Agendamento {
  return {
    id,
    inicio: `2026-12-02T${inicio}:00Z`,
    fim: `2026-12-02T${fim}:00Z`,
    status,
  } as Agendamento;
}

// 12:00 UTC = 09:00 na clínica
const AGORA = new Date('2026-12-02T12:00:00Z');

describe('consultas do dia (tela inicial da recepção)', () => {
  it('distribui todas as consultas do dia pelos grupos, em ordem de horário', () => {
    const grupos = agruparConsultasDoDia(
      [
        consulta('tarde', '18:00', '18:30', 'AGENDADO'),
        consulta('ja-chegou', '11:30', '12:00', 'PACIENTE_CHEGOU'),
        consulta('comeca-ja', '12:10', '12:40', 'CONFIRMADO'),
        consulta('em-curso', '11:45', '12:15', 'AGENDADO'),
        consulta('daqui-1h', '13:00', '13:30', 'AGENDADO'),
        consulta('concluida', '10:00', '10:30', 'CONCLUIDO'),
        consulta('sem-chegada', '10:30', '11:00', 'AGENDADO'),
        consulta('faltou', '09:00', '09:30', 'FALTOU'),
        consulta('cancelada', '12:00', '12:30', 'CANCELADO'),
      ],
      AGORA,
    );
    expect(grupos.agora.map((a) => a.id)).toEqual(['ja-chegou', 'em-curso', 'comeca-ja']);
    expect(grupos.proximas.map((a) => a.id)).toEqual(['daqui-1h']);
    expect(grupos.maisTarde.map((a) => a.id)).toEqual(['tarde']);
    expect(grupos.passaram.map((a) => a.id)).toEqual(['faltou', 'concluida', 'sem-chegada']);
  });

  it('lembra só das consultas em aberto que já começaram, uma vez cada', () => {
    const lista = [
      consulta('em-curso', '11:45', '12:15', 'AGENDADO'),
      consulta('comeca-agora', '12:00', '12:30', 'CONFIRMADO'),
      consulta('ainda-nao', '12:15', '12:45', 'AGENDADO'),
      consulta('ja-chegou', '11:50', '12:20', 'PACIENTE_CHEGOU'),
      consulta('acabou', '11:00', '11:30', 'AGENDADO'),
    ];
    expect(consultasParaLembrar(lista, AGORA, new Set()).map((a) => a.id)).toEqual([
      'em-curso',
      'comeca-agora',
    ]);
    expect(consultasParaLembrar(lista, AGORA, new Set(['em-curso'])).map((a) => a.id)).toEqual([
      'comeca-agora',
    ]);
  });
});
