import { Agendamento, StatusAgendamento } from './agenda.model';

/**
 * Consultas do dia para a recepção (D-112): agrupadas pelo momento, para todas ficarem à vista na tela inicial, e
 * escolha das que pedem lembrete ("já chegou?"). Funções puras, testadas.
 */

export type GrupoConsultas = 'agora' | 'proximas' | 'maisTarde' | 'passaram';

export const TITULO_GRUPO: Record<GrupoConsultas, string> = {
  agora: 'Agora',
  proximas: 'Próximas 2 horas',
  maisTarde: 'Mais tarde hoje',
  passaram: 'Já passaram',
};

const MINUTO = 60_000;
/** Consulta que começa em até 15 min já entra em "Agora". */
const ANTECEDENCIA_AGORA = 15 * MINUTO;
const JANELA_PROXIMAS = 2 * 60 * MINUTO;

const EM_ABERTO: StatusAgendamento[] = ['AGENDADO', 'CONFIRMADO'];
const EM_CURSO: StatusAgendamento[] = ['PACIENTE_CHEGOU', 'EM_ATENDIMENTO'];

/** Ainda dá para avisar o profissional (check-in): agendada ou confirmada. */
export function podeAvisarChegada(a: Agendamento): boolean {
  return EM_ABERTO.includes(a.status);
}

/**
 * Agrupa as consultas do dia (canceladas ficam de fora), cada grupo em ordem de horário:
 * - agora: paciente já chegou / em atendimento, ou consulta em aberto que começa em até 15 min e ainda não acabou;
 * - proximas: em aberto, começando nas próximas 2 h;
 * - maisTarde: em aberto, depois disso;
 * - passaram: concluídas, faltas e as que terminaram sem registro de chegada.
 */
export function agruparConsultasDoDia(
  lista: Agendamento[],
  agora: Date,
): Record<GrupoConsultas, Agendamento[]> {
  const grupos: Record<GrupoConsultas, Agendamento[]> = {
    agora: [],
    proximas: [],
    maisTarde: [],
    passaram: [],
  };
  const t = agora.getTime();
  [...lista]
    .filter((a) => a.status !== 'CANCELADO')
    .sort((a, b) => a.inicio.localeCompare(b.inicio))
    .forEach((a) => {
      const inicio = new Date(a.inicio).getTime();
      const fim = new Date(a.fim).getTime();
      if (EM_CURSO.includes(a.status)) {
        grupos.agora.push(a);
      } else if (!EM_ABERTO.includes(a.status) || fim <= t) {
        grupos.passaram.push(a);
      } else if (inicio <= t + ANTECEDENCIA_AGORA) {
        grupos.agora.push(a);
      } else if (inicio <= t + JANELA_PROXIMAS) {
        grupos.proximas.push(a);
      } else {
        grupos.maisTarde.push(a);
      }
    });
  return grupos;
}

/** Consultas em aberto cujo horário já começou (e não acabou) e que ainda não foram lembradas. */
export function consultasParaLembrar(
  lista: Agendamento[],
  agora: Date,
  jaLembradas: ReadonlySet<string>,
): Agendamento[] {
  const t = agora.getTime();
  return lista
    .filter(
      (a) =>
        podeAvisarChegada(a) &&
        !jaLembradas.has(a.id) &&
        new Date(a.inicio).getTime() <= t &&
        new Date(a.fim).getTime() > t,
    )
    .sort((a, b) => a.inicio.localeCompare(b.inicio));
}
