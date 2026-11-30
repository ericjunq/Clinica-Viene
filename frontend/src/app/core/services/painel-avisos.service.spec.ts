import { PainelAvisosService } from './painel-avisos.service';

describe('PainelAvisosService', () => {
  afterEach(() => vi.useRealTimers());

  it('empilha avisos: um novo não apaga o anterior', () => {
    const painel = new PainelAvisosService();
    painel.mostrar({ tipo: 'chegada', texto: 'Paciente chegou', acoes: [{ rotulo: 'Ciente' }] });
    painel.mostrar({ tipo: 'info', texto: 'Horário bloqueado', acoes: [{ rotulo: 'OK' }] });
    expect(painel.avisos().map((a) => a.texto)).toEqual(['Paciente chegou', 'Horário bloqueado']);
  });

  it('a ação fecha o aviso e executa', () => {
    const painel = new PainelAvisosService();
    const executar = vi.fn();
    painel.mostrar({ tipo: 'chegada', texto: 'x', acoes: [{ rotulo: 'Ciente', executar }] });
    const [aviso] = painel.avisos();
    painel.agir(aviso, aviso.acoes[0]);
    expect(executar).toHaveBeenCalledOnce();
    expect(painel.avisos()).toEqual([]);
  });

  it('expira os temporários e mantém os de chegada', () => {
    vi.useFakeTimers();
    const painel = new PainelAvisosService();
    painel.mostrar({ tipo: 'chegada', texto: 'fica', acoes: [] });
    painel.mostrar({ tipo: 'info', texto: 'some', acoes: [] }, 15_000);
    vi.advanceTimersByTime(15_000);
    expect(painel.avisos().map((a) => a.texto)).toEqual(['fica']);
  });

  it('no limite, descarta os mais antigos que não sejam de chegada', () => {
    const painel = new PainelAvisosService();
    painel.mostrar({ tipo: 'chegada', texto: 'chegada', acoes: [] });
    for (let i = 1; i <= 6; i++) {
      painel.mostrar({ tipo: 'info', texto: `info ${i}`, acoes: [] });
    }
    const textos = painel.avisos().map((a) => a.texto);
    expect(textos).toHaveLength(6);
    expect(textos[0]).toBe('chegada');
    expect(textos).not.toContain('info 1');
  });
});
