import { Page, expect, test } from '@playwright/test';
import { codigoTotp } from './totp';
import { CPF_MASTER, SENHA_MASTER, SENHA_NOVA_MASTER } from './usuarios-e2e';

/**
 * Fluxo completo do cadastro (Fase 2): a MASTER publica a política de privacidade e uma ficha de saúde, faz o
 * pré-cadastro de um paciente sem e-mail e abre o quiosque; o paciente confere os dados, responde a ficha, aceita
 * a política e assina digitando o nome; a recepção gera o QR para o paciente baixar o PDF com o CPF.
 *
 * Depende do projeto "primeiro-acesso" (que cria a MASTER num banco novo).
 */
const CPF_PACIENTE = '39051724888';
const NOME_PACIENTE = 'Paciente Ficticio E2E';

/** Botão visível (o stepper vertical mantém os passos fechados na página). */
/**
 * Troca o dia da agenda e espera ela carregar esse dia. A tela recém-aberta pode montar o campo "Dia" de novo e perder
 * o valor digitado (corrida do teste, mais comum no CI): repete até as colunas mostrarem o dia pedido.
 */
async function irParaDia(page: Page, dia: string) {
  await expect(async () => {
    await page.locator('#agenda-data').fill(dia);
    await expect(page.locator(`.coluna[data-dia="${dia}"]`).first()).toBeVisible({ timeout: 3000 });
  }).toPass({ timeout: 20_000 });
}

function botaoVisivel(page: Page, nome: string) {
  return page.getByRole('button', { name: nome, exact: true }).filter({ visible: true });
}

// Os testes deste arquivo usam a mesma sessão da MASTER, em sequência (o 2FA dela só é cadastrado uma vez).
test.describe.configure({ mode: 'serial' });

let page: Page;

test.beforeAll(async ({ browser }) => {
  page = await browser.newPage();
  page.on('dialog', (dialogo) => void dialogo.accept());

  // primeiro acesso da MASTER: 2FA + troca de senha
  await page.goto('/login');
  await page.locator('#cpf').pressSequentially(CPF_MASTER);
  await page.locator('#senha').fill(SENHA_MASTER);
  await page.getByRole('button', { name: 'Entrar' }).click();
  await expect(page).toHaveURL(/\/dois-fatores/);
  const segredo = (await page.getByTestId('segredo-2fa').textContent())?.trim() ?? '';
  await page.locator('#codigo-cadastro').fill(codigoTotp(segredo));
  await page.getByRole('button', { name: 'Confirmar' }).click();
  await page.getByRole('button', { name: 'Já guardei os códigos' }).click();
  await expect(page).toHaveURL(/\/trocar-senha/);
  await page.locator('#senha-atual').fill(SENHA_MASTER);
  await page.locator('#nova-senha').fill(SENHA_NOVA_MASTER);
  await page.locator('#confirmacao').fill(SENHA_NOVA_MASTER);
  await page.getByRole('button', { name: 'Salvar' }).click();
  await expect(page.getByRole('heading', { name: /Olá,/ })).toBeVisible();
});

test.afterAll(async () => {
  await page?.close();
});

test('MASTER configura, cadastra o paciente, ele assina no quiosque e baixa o PDF', async ({
  browser,
}) => {
  test.setTimeout(180_000);

  // configurações: publica a política de privacidade de exemplo
  await page.getByRole('link', { name: 'Configurações' }).click();
  await page.getByRole('button', { name: 'Carregar textos de exemplo' }).click();
  await expect(page.getByText('rascunho').first()).toBeVisible();
  await page.getByRole('button', { name: 'Publicar' }).first().click();
  await expect(page.getByText('vigente').first()).toBeVisible();

  // configurações: ficha de saúde com uma pergunta de alerta, publicada
  await page.getByRole('tab', { name: 'Fichas de saúde' }).click();
  await page.getByRole('button', { name: 'Nova ficha' }).click();
  await page.locator('#modelo-titulo').fill('Ficha E2E');
  const pergunta = page.getByTestId('pergunta-1');
  await pergunta
    .getByLabel('Pergunta (como o paciente lê)')
    .fill('Tem alergia a algum medicamento?');
  await pergunta.getByText('Alerta para o profissional').click();
  await page.getByRole('button', { name: 'Salvar rascunho' }).click();
  await expect(page.getByText(/Odontologia · v1 · Ficha E2E · 1 perguntas/)).toBeVisible();
  await page.getByRole('button', { name: 'Publicar' }).click();
  await expect(page.getByText('vigente')).toBeVisible();

  // pré-cadastro do paciente (sem e-mail)
  await page.getByRole('link', { name: 'Pacientes' }).click();
  await page.getByRole('button', { name: 'Novo paciente' }).click();
  // o diálogo leva o foco ao primeiro campo ao terminar de abrir: espera, senão o texto cai no campo errado
  await expect(page.locator('#paciente-nome')).toBeFocused();
  await page.locator('#paciente-nome').fill(NOME_PACIENTE);
  await page.locator('#paciente-nascimento').fill('1990-05-20');
  await page.locator('#paciente-cpf').pressSequentially(CPF_PACIENTE);
  await page.locator('#paciente-telefone').fill('77999990000');
  await page.getByRole('button', { name: 'Cadastrar' }).click();
  await expect(page.getByRole('heading', { name: NOME_PACIENTE })).toBeVisible();

  // convite no aparelho da clínica (quiosque)
  await page.getByRole('tab', { name: 'Convite' }).click();
  await page.getByText('Conferi o documento com foto do paciente').click();
  await page.getByRole('button', { name: 'Abrir quiosque' }).click();
  const linkConvite = (await page.getByTestId('link-convite').textContent())?.trim() ?? '';
  expect(linkConvite).toMatch(/\/cadastro#[A-Za-z0-9_-]+$/);

  // o paciente preenche num aparelho separado (outro navegador, sem a sessão da recepção)
  const tablet = await browser.newContext();
  const paciente = await tablet.newPage();
  await paciente.goto(linkConvite.slice(linkConvite.indexOf('/cadastro')));
  await paciente.getByRole('button', { name: 'Começar' }).click();
  await paciente.getByRole('textbox', { name: 'CEP', exact: true }).fill('45000-000');
  await paciente.getByRole('textbox', { name: 'UF', exact: true }).fill('BA');
  await paciente.getByRole('textbox', { name: 'Rua', exact: true }).fill('Rua Fictícia');
  await paciente.getByRole('textbox', { name: 'Número', exact: true }).fill('100');
  await paciente.getByRole('textbox', { name: 'Bairro', exact: true }).fill('Centro');
  await paciente.getByRole('textbox', { name: 'Cidade', exact: true }).fill('Vitória da Conquista');
  await botaoVisivel(paciente, 'Próximo').click();
  await paciente.getByRole('radio', { name: 'Não' }).check();
  await botaoVisivel(paciente, 'Próximo').click();
  await paciente.getByText('Li e estou ciente da política de privacidade').click();
  await botaoVisivel(paciente, 'Próximo').click();
  await paciente.getByRole('button', { name: 'Conferir ficha' }).click();
  await expect(paciente.getByText('Ficha conferida')).toBeVisible();
  // validade da ficha (D-118): 12 meses a partir da assinatura, com a ciência na tela
  await expect(paciente.getByTestId('ciencia-validade')).toContainText('vale por 12 meses');
  await paciente.getByText('Digitar o nome').click();
  await paciente.locator('#nome-assinatura').fill(NOME_PACIENTE);
  await paciente.locator('#declaracao').getByRole('checkbox').check();
  await paciente.getByRole('button', { name: 'Assinar ficha' }).click();
  await expect(paciente.getByText('Ficha assinada com sucesso')).toBeVisible();
  await expect(paciente.getByText('Pode devolver o aparelho à recepção.')).toBeVisible();

  // a recepção acha o paciente na busca, vê a ficha assinada (sem abrir o PDF) e gera o QR de download
  await page.getByRole('link', { name: 'Pacientes' }).first().click();
  await expect(page).toHaveURL(/\/pacientes$/);
  // a tela recém-aberta pode ser montada de novo e perder o texto digitado: repete até a busca achar o paciente
  await expect(async () => {
    await page.locator('#busca-paciente').fill('Paciente Ficticio');
    await page.getByRole('button', { name: 'Buscar' }).click();
    await expect(page.getByRole('cell', { name: NOME_PACIENTE })).toBeVisible({ timeout: 3000 });
  }).toPass({ timeout: 20_000 });
  await page.getByRole('cell', { name: NOME_PACIENTE }).click();
  await expect(page.getByRole('heading', { name: NOME_PACIENTE })).toBeVisible();
  await page.getByRole('tab', { name: 'Documentos' }).click();
  await expect(page.getByText('Ficha de cadastro assinada')).toBeVisible();
  await page.getByRole('button', { name: 'Mostrar QR para baixar' }).click();
  await expect(page.getByAltText('QR code para baixar a ficha')).toBeVisible();
  const linkEntrega = (await page.getByTestId('link-entrega').textContent())?.trim() ?? '';
  expect(linkEntrega).toMatch(/\/documento#[A-Za-z0-9_-]+$/);

  // o paciente baixa no celular dele informando o CPF
  await paciente.goto(linkEntrega.slice(linkEntrega.indexOf('/documento')));
  await paciente.locator('#cpf').pressSequentially(CPF_PACIENTE);
  const [download] = await Promise.all([
    paciente.waitForEvent('download'),
    paciente.getByRole('button', { name: 'Baixar PDF' }).click(),
  ]);
  expect(download.suggestedFilename()).toMatch(/\.pdf$/);

  // a recepção gera outro link e o cancela (ex.: e-mail errado): ele não baixa mais (D-141)
  await page.getByRole('button', { name: 'Mostrar QR para baixar' }).click();
  await expect(page.getByTestId('link-entrega')).not.toHaveText(linkEntrega);
  const linkCancelado = (await page.getByTestId('link-entrega').textContent())?.trim() ?? '';
  await page.getByTestId('ver-links').click();
  const maisNovo = page.getByTestId('entrega-ATIVO').first();
  await maisNovo.getByRole('button', { name: 'Cancelar link', exact: true }).click();
  await page.locator('#motivo-cancelar-link').fill('Link mostrado por engano');
  await maisNovo.getByRole('button', { name: 'Cancelar link', exact: true }).click();
  await expect(page.getByTestId('entrega-CANCELADO')).toContainText('Link mostrado por engano');
  // página nova: só o # muda entre os dois links, e a mesma página não recarregaria
  const pacienteDeNovo = await tablet.newPage();
  await pacienteDeNovo.goto(linkCancelado.slice(linkCancelado.indexOf('/documento')));
  await pacienteDeNovo.locator('#cpf').pressSequentially(CPF_PACIENTE);
  await pacienteDeNovo.getByRole('button', { name: 'Baixar PDF' }).click();
  await expect(pacienteDeNovo.getByText(/inválido ou expirou/)).toBeVisible();
  await tablet.close();

  // privacidade e histórico refletem a ficha assinada
  await page.getByRole('tab', { name: 'Privacidade' }).click();
  await expect(page.getByText('Ciente', { exact: true })).toBeVisible();
  await page.getByRole('tab', { name: 'Histórico' }).click();
  await expect(page.getByText('Paciente (aparelho da clínica)').first()).toBeVisible();
});

/** Dia da semana (rótulo da tela) de uma data aaaa-mm-dd. */
const DIAS = ['Domingo', 'Segunda', 'Terça', 'Quarta', 'Quinta', 'Sexta', 'Sábado'];

test('agenda: profissional, horários, consulta marcada no calendário, check-in e aviso em tempo real', async ({
  browser,
}) => {
  test.setTimeout(180_000);
  // mesmo dia da semana, daqui a 7 dias (sempre no futuro), na hora da clínica (UTC−3)
  const hojeClinica = new Date(Date.now() - 3 * 3600_000);
  const alvo = new Date(hojeClinica.getTime() + 7 * 86400_000).toISOString().slice(0, 10);
  const diaSemana = DIAS[new Date(`${alvo}T12:00:00Z`).getUTCDay()];

  // a MASTER cadastra a dentista
  await page.getByRole('link', { name: 'Usuários' }).click();
  await page.getByRole('button', { name: 'Novo usuário' }).click();
  await expect(page.locator('#nome')).toBeFocused();
  await page.locator('#nome').fill('Dentista Ficticia');
  await page.locator('#cpf-novo').pressSequentially('86241307940');
  await page.locator('#email').fill('dentista.e2e@exemplo.com');
  await page.locator('#perfil').click();
  await page.getByRole('option', { name: 'Profissional de saúde' }).click();
  await page.getByRole('combobox', { name: 'Área de atuação' }).click();
  await page.getByRole('option', { name: 'ODONTOLOGIA' }).click();
  await page.getByRole('combobox', { name: 'Conselho' }).click();
  await page.getByRole('option', { name: 'CRO', exact: true }).click();
  await page.locator('#numero').fill('12345');
  await page.getByRole('combobox', { name: 'UF' }).click();
  await page.getByRole('option', { name: 'BA', exact: true }).click();
  await page.locator('#senha-provisoria').fill('Provisoria#Dentista1');
  await page.getByRole('button', { name: 'Criar usuário' }).click();
  await expect(page.getByRole('cell', { name: 'Dentista Ficticia' })).toBeVisible();

  // configurações: consultório e categorias de exemplo
  await page.getByRole('link', { name: 'Configurações' }).click();
  await page.getByRole('tab', { name: 'Consultórios' }).click();
  await page.locator('#novo-consultorio').fill('Consultório 1');
  await page.getByRole('button', { name: 'Adicionar' }).click();
  await expect(page.getByText('Consultório 1')).toBeVisible();
  await page.getByRole('tab', { name: 'Categorias de procedimento' }).click();
  await page.getByRole('button', { name: 'Carregar categorias de exemplo' }).click();
  await expect(page.getByText('ORTODONTIA', { exact: true })).toBeVisible();
  // prontuário da odontologia pelo exemplo pronto (D-120)
  await page.getByRole('tab', { name: 'Prontuário' }).click();
  await page.getByRole('button', { name: 'Usar o exemplo de Odontologia' }).click();
  await page.locator('#salvar-prontuario').click();
  await expect(page.getByTestId('situacao-prontuario')).toContainText('Configuração salva em');

  // horário fixo da dentista nesse dia da semana, 8h–18h
  await page.getByRole('link', { name: 'Agenda' }).click();
  await page.getByRole('link', { name: 'Horários dos profissionais' }).click();
  await page.locator('#horarios-profissional').click();
  await page.getByRole('option', { name: 'Dentista Ficticia' }).click();
  await page.locator('#fixo-dia').click();
  await page.getByRole('option', { name: diaSemana }).click();
  await page.locator('#fixo-fim').fill('18:00');
  await page.getByRole('button', { name: 'Adicionar horário fixo' }).click();
  await expect(page.getByText(`${diaSemana} 08:00–18:00`)).toBeVisible();

  // agenda do dia: clica às 9h na coluna do consultório (faixa começa às 7h; 1,6 px por minuto)
  await page.getByRole('link', { name: '← Agenda' }).click();
  await irParaDia(page, alvo);
  const coluna = page.locator('.coluna[data-coluna="Consultório 1"]');
  await expect(coluna.locator('.livre')).toHaveCount(1);
  await coluna.click({ position: { x: 40, y: (9 * 60 - 7 * 60) * 1.6 + 6 } });

  // marcação: paciente, dentista já escolhida (única atendendo), dois procedimentos
  await expect(page.getByRole('heading', { name: 'Marcar consulta' })).toBeVisible();
  await expect(page.locator('#agendamento-hora')).toHaveValue('09:00');
  await expect(page.locator('#agendamento-busca')).toBeFocused();
  await page.locator('#agendamento-busca').fill('Paciente Ficticio');
  await page.getByRole('button', { name: 'Buscar' }).click();
  await page.getByRole('button', { name: 'Escolher' }).click();
  await page.getByTestId('item-1').getByRole('combobox', { name: 'Categoria' }).click();
  await page.getByRole('option', { name: 'Ortodontia' }).click();
  await page
    .getByTestId('item-1')
    .getByLabel('Descrição (opcional)')
    .fill('Manutenção do aparelho');
  await page.getByRole('button', { name: 'Outro procedimento' }).click();
  await page.getByTestId('item-2').getByRole('combobox', { name: 'Categoria' }).click();
  await page.getByRole('option', { name: /Clínica geral/ }).click();
  await page.getByRole('button', { name: 'Marcar', exact: true }).click();

  const bloco = coluna.locator('.bloco', { hasText: NOME_PACIENTE });
  await expect(bloco).toBeVisible();
  await expect(bloco).toContainText('09:00–09:30');

  // semana da dentista (única profissional, já escolhida): 7 colunas, a consulta na coluna do dia
  await page.getByText('Semana', { exact: true }).click();
  await expect(page.getByTestId('periodo-semana')).toBeVisible();
  await expect(page.locator('.coluna')).toHaveCount(7);
  const colunaDoDia = page.locator(`.coluna[data-dia="${alvo}"]`);
  await expect(colunaDoDia.locator('.livre')).toHaveCount(1);
  await expect(colunaDoDia.locator('.bloco', { hasText: NOME_PACIENTE })).toContainText(
    '09:00–09:30',
  );
  // a semana seguinte não tem a consulta; voltar mostra de novo
  await page.getByRole('button', { name: 'Próxima semana' }).click();
  await expect(page.locator('.bloco', { hasText: NOME_PACIENTE })).toHaveCount(0);
  await page.getByRole('button', { name: 'Semana anterior' }).click();
  await expect(colunaDoDia.locator('.bloco', { hasText: NOME_PACIENTE })).toBeVisible();

  // arrastar para remarcar: 9h → 10h no mesmo dia (60 min = 96 px), com confirmação e motivo
  const caixa = await colunaDoDia.locator('.bloco', { hasText: NOME_PACIENTE }).boundingBox();
  if (!caixa) throw new Error('bloco da consulta não encontrado');
  const x = caixa.x + caixa.width / 2;
  const y = caixa.y + caixa.height / 2;
  await page.mouse.move(x, y);
  await page.mouse.down();
  await page.mouse.move(x, y + 48, { steps: 8 });
  await page.mouse.move(x, y + 96, { steps: 8 });
  await page.mouse.up();
  await expect(page.getByRole('heading', { name: 'Remarcar consulta' })).toBeVisible();
  await expect(page.getByTestId('remarcar-de')).toContainText('09:00–09:30');
  await expect(page.getByTestId('remarcar-para')).toContainText('10:00–10:30');
  await expect(page.locator('#motivo-arraste')).toBeFocused();
  await page.locator('#motivo-arraste').fill('Paciente pediu mais tarde');
  await page.getByRole('button', { name: 'Remarcar', exact: true }).click();
  await expect(page.getByText('Consulta remarcada.')).toBeVisible();
  // a antiga fica cancelada (oculta); a nova aparece às 10h
  await expect(colunaDoDia.locator('.bloco', { hasText: NOME_PACIENTE })).toHaveCount(1);
  await expect(colunaDoDia.locator('.bloco', { hasText: NOME_PACIENTE })).toContainText(
    '10:00–10:30',
  );

  // a dentista entra no sistema (outro navegador) e fica com a agenda aberta
  const contextoDentista = await browser.newContext();
  const dentista = await contextoDentista.newPage();
  await dentista.goto('/login');
  await dentista.locator('#cpf').pressSequentially('86241307940');
  await dentista.locator('#senha').fill('Provisoria#Dentista1');
  await dentista.getByRole('button', { name: 'Entrar' }).click();
  await expect(dentista).toHaveURL(/\/dois-fatores/);
  const segredo = (await dentista.getByTestId('segredo-2fa').textContent())?.trim() ?? '';
  await dentista.locator('#codigo-cadastro').fill(codigoTotp(segredo));
  await dentista.getByRole('button', { name: 'Confirmar' }).click();
  await dentista.getByRole('button', { name: 'Já guardei os códigos' }).click();
  await dentista.locator('#senha-atual').fill('Provisoria#Dentista1');
  await dentista.locator('#nova-senha').fill('Nova#SenhaDentista26');
  await dentista.locator('#confirmacao').fill('Nova#SenhaDentista26');
  await dentista.getByRole('button', { name: 'Salvar' }).click();
  await dentista.getByRole('link', { name: 'Agenda' }).click();
  await irParaDia(dentista, alvo);
  await expect(dentista.locator('.bloco', { hasText: NOME_PACIENTE })).toBeVisible();

  // a recepção faz o check-in pela lista do dia
  await page.getByText('Lista do dia', { exact: true }).click();
  const linha = page.getByTestId(`consulta-${NOME_PACIENTE}`);
  await expect(linha).toContainText('Ortodontia');
  await linha.getByRole('button', { name: 'Avisar Dentista Ficticia' }).click();
  await expect(linha).toContainText('Chegou');

  // a dentista recebe o aviso na hora e a agenda dela se atualiza
  await expect(dentista.getByText(`Paciente chegou: ${NOME_PACIENTE}`)).toBeVisible({
    timeout: 10_000,
  });
  await dentista.getByRole('button', { name: 'Ciente', exact: true }).click();
  // um único aviso: depois do "Ciente" não sobra nenhum no painel
  await expect(dentista.getByTestId('aviso')).toHaveCount(0);
  // o "Ciente" fica registrado e a recepção vê na lista do dia, sem recarregar
  await expect(linha.getByTestId('ciente')).toBeVisible({ timeout: 10_000 });
  await expect(dentista.locator('.bloco', { hasText: NOME_PACIENTE })).toContainText('Chegou');

  // ela inicia o atendimento pelos detalhes da consulta
  await dentista.locator('.bloco', { hasText: NOME_PACIENTE }).click();
  await dentista.getByRole('button', { name: 'Iniciar atendimento' }).click();
  await expect(dentista.getByRole('button', { name: 'Concluir' })).toBeVisible();

  // o check-in abriu o vínculo: a dentista lê a ficha de saúde e registra a revisão com o paciente (D-118)
  await dentista.getByRole('link', { name: 'Ficha de saúde', exact: true }).click();
  await expect(
    dentista.getByRole('heading', { name: `Ficha de saúde — ${NOME_PACIENTE}` }),
  ).toBeVisible();
  await expect(dentista.getByTestId('validade')).toContainText('Válida até');
  dentista.once('dialog', (d) => void d.accept());
  await dentista.getByRole('button', { name: 'Revisei a ficha de saúde com o paciente' }).click();
  await expect(dentista.getByTestId('revisada')).toContainText('Revisada com o paciente');
  await dentista.getByRole('link', { name: '← Agenda' }).click();

  // registro do atendimento no prontuário, pré-preenchido com os itens da consulta (D-121)
  await irParaDia(dentista, alvo);
  await dentista.locator('.bloco', { hasText: NOME_PACIENTE }).click();
  await dentista.getByRole('link', { name: 'Prontuário', exact: true }).click();
  await expect(
    dentista.getByRole('heading', { name: `Prontuário — ${NOME_PACIENTE}` }),
  ).toBeVisible();
  await expect(dentista.getByTestId('procedimento')).toHaveCount(2);
  await expect(dentista.getByTestId('procedimento').first().getByLabel('Descrição')).toHaveValue(
    'Manutenção do aparelho',
  );
  await dentista.getByTestId('procedimento').nth(1).getByLabel('Descrição').fill('Profilaxia');
  await dentista.locator('#reg-evolucao').fill('Aparelho ajustado; boa higiene.');
  dentista.once('dialog', (d) => void d.accept());
  await dentista.locator('#registrar-atendimento').click();
  await expect(dentista.getByText('Atendimento registrado.')).toBeVisible();
  // com procedimentos, o paciente assina na hora, no mesmo aparelho (D-135, D-136)
  const painelAssinatura = dentista.getByTestId('assinatura-paciente');
  await expect(painelAssinatura).toContainText('Manutenção do aparelho');
  await expect(painelAssinatura).not.toContainText('Aparelho ajustado'); // anotação clínica não aparece
  await painelAssinatura.getByText('Digitar o nome', { exact: true }).click();
  await dentista.locator('#nome-assinatura-paciente').fill(NOME_PACIENTE);
  await dentista.locator('#declaracao-procedimento input').check();
  await dentista.locator('#assinar-procedimento').click();
  await expect(dentista.getByText('Assinatura do paciente registrada.')).toBeVisible();
  const registro = dentista.getByTestId('registro').first();
  await expect(registro).toContainText('Aparelho ajustado; boa higiene.');
  await expect(registro).toContainText('Manutenção do aparelho');
  await expect(registro.getByTestId('assinado-paciente')).toContainText(
    `Assinado por ${NOME_PACIENTE}`,
  );

  // a dentista envia os procedimentos à recepção, com o valor de um deles (D-140)
  await registro.getByRole('button', { name: 'Enviar à recepção' }).click();
  await expect(dentista.getByTestId('envio-recepcao')).toContainText('Manutenção do aparelho');
  await dentista.getByTestId('valor-envio-0').fill('200');
  await dentista.locator('#enviar-recepcao').click();
  await expect(registro.getByTestId('enviado-recepcao')).toBeVisible();
  // a MASTER (recepção) é avisada na hora e vê o pedido na aba Orçamentos do paciente
  const avisoPedido = page.getByTestId('aviso').filter({ hasText: 'para orçamento' });
  await expect(avisoPedido).toBeVisible({ timeout: 10_000 });
  await avisoPedido.getByRole('button', { name: 'Ver', exact: true }).click();
  await page.getByRole('tab', { name: 'Orçamentos' }).click();
  await expect(page.getByTestId('pedidos-orcamento')).toContainText('Manutenção do aparelho');
  await expect(page.getByTestId('valor-pedido-0')).toHaveValue('200');
  await page.getByRole('link', { name: 'Agenda' }).first().click();
  // correção só por adendo
  await registro.getByRole('button', { name: 'Adicionar adendo' }).click();
  await dentista.locator('#texto-adendo').fill('Orientado retorno em 30 dias.');
  await registro.getByRole('button', { name: 'Salvar adendo' }).click();
  await expect(registro.getByTestId('adendo')).toContainText('Orientado retorno em 30 dias.');

  // alternativa (D-137): sem dar tempo de assinar na hora, o link vai para o paciente assinar depois
  await dentista.getByRole('button', { name: 'Adicionar procedimento' }).click();
  const novoProcedimento = dentista.getByTestId('procedimento').first();
  await novoProcedimento.getByRole('combobox', { name: 'Categoria' }).click();
  await dentista.getByRole('option', { name: /Clínica geral/ }).click();
  await novoProcedimento.getByLabel('Descrição').fill('Polimento final');
  await dentista.locator('#reg-evolucao').fill('Polimento após o ajuste.');
  dentista.once('dialog', (d) => void d.accept());
  await dentista.locator('#registrar-atendimento').click();
  await dentista
    .getByTestId('assinatura-paciente')
    .getByRole('button', { name: 'Assinar depois' })
    .click();
  const pendente = dentista.getByTestId('registro').first();
  await expect(pendente.getByTestId('aguardando-assinatura')).toBeVisible();
  await pendente.getByRole('button', { name: 'Link para assinar depois' }).click();
  await pendente.getByRole('button', { name: 'Mostrar QR code' }).click();
  const linkAssinatura = (await pendente.locator('.link-texto').textContent())?.trim() ?? '';
  const celular = await browser.newContext();
  const pacienteCelular = await celular.newPage();
  await pacienteCelular.goto(linkAssinatura.slice(linkAssinatura.indexOf('/assinar')));
  await pacienteCelular.locator('#cpf').pressSequentially(CPF_PACIENTE);
  await pacienteCelular.getByRole('button', { name: 'Continuar' }).click();
  await expect(pacienteCelular.getByTestId('procedimentos')).toContainText('Polimento final');
  await pacienteCelular.getByText('Digitar o nome', { exact: true }).click();
  await pacienteCelular.locator('#nome-assinatura').fill(NOME_PACIENTE);
  await pacienteCelular.locator('#declaracao input').check();
  await pacienteCelular.locator('#assinar').click();
  await expect(pacienteCelular.getByTestId('assinatura-concluida')).toBeVisible();
  await celular.close();
  await dentista.reload();
  await expect(
    dentista.getByTestId('registro').first().getByTestId('assinado-paciente'),
  ).toBeVisible();
  await dentista.getByRole('link', { name: '← Agenda' }).click();

  // a MASTER bloqueia um horário da dentista (com justificativa) e ela é avisada na hora (D-113)
  await page.getByRole('link', { name: 'Horários dos profissionais' }).click();
  await page.locator('#horarios-profissional').click();
  await page.getByRole('option', { name: 'Dentista Ficticia' }).click();
  await page.locator('#excecao-tipo').click();
  await page.getByRole('option', { name: /^Bloqueio/ }).click();
  await page.locator('#excecao-data-inicio').fill(alvo);
  await page.locator('#excecao-hora-inicio').fill('16:00');
  await page.locator('#excecao-data-fim').fill(alvo);
  await page.locator('#excecao-hora-fim').fill('17:00');
  await page.locator('#excecao-motivo').fill('Manutenção do equipamento');
  await page.getByRole('button', { name: 'Bloquear', exact: true }).click();
  await expect(page.getByText('Horário bloqueado.')).toBeVisible();
  await expect(dentista.getByText(/bloqueou seu horário de .*16:00–17:00/)).toBeVisible({
    timeout: 10_000,
  });
  // em "Meus horários" ela vê o bloqueio, mas não desfaz o que a MASTER fez
  await dentista.getByRole('link', { name: 'Meus horários' }).click();
  // só na tela (o mesmo texto pode estar no aviso do painel, que some em 15 s)
  await expect(dentista.locator('main').getByText('Manutenção do equipamento')).toBeVisible();
  await expect(dentista.getByRole('button', { name: 'Desfazer' })).toHaveCount(0);
  await contextoDentista.close();

  // a MASTER bloqueia o consultório (manutenção) e o período aparece hachurado na coluna dele
  await page.getByRole('link', { name: '← Agenda' }).click();
  await page.getByRole('button', { name: 'Bloquear consultório' }).click();
  await expect(page.locator('#bloqueio-motivo')).toBeFocused();
  await page.locator('#bloqueio-data-inicio').fill(alvo);
  await page.locator('#bloqueio-hora-inicio').fill('17:00');
  await page.locator('#bloqueio-data-fim').fill(alvo);
  await page.locator('#bloqueio-hora-fim').fill('18:00');
  await page.locator('#bloqueio-motivo').fill('Manutenção da cadeira');
  await page.getByRole('button', { name: 'Bloquear', exact: true }).click();
  await expect(page.getByText('Consultório bloqueado.')).toBeVisible();
  await irParaDia(page, alvo);
  await expect(
    page.locator('.coluna[data-coluna="Consultório 1"] .bloqueado', {
      hasText: 'Manutenção da cadeira',
    }),
  ).toBeVisible();
});

test('MASTER não cria MASTER: pede ao DEV pela tela de usuários (D-114)', async () => {
  await page.getByRole('link', { name: 'Usuários' }).click();
  await page.getByRole('button', { name: 'Novo usuário' }).click();
  await expect(page.locator('#nome')).toBeFocused();
  await page.locator('#perfil').click();
  await expect(page.getByRole('option', { name: /MASTER/ })).toHaveCount(0);
  await page.keyboard.press('Escape');
  await page.getByRole('button', { name: 'Cancelar' }).click();
  await expect(page.getByRole('dialog')).toHaveCount(0);

  await page.getByRole('button', { name: 'Solicitar novo MASTER' }).click();
  await page.locator('#solicitacao-nome').fill('Socia Ficticia');
  await page.locator('#solicitacao-cpf').pressSequentially('27518493691');
  await page.locator('#solicitacao-email').fill('socia.e2e@exemplo.com');
  await page.locator('#solicitacao-justificativa').fill('Nova sócia da clínica');
  await page.getByRole('button', { name: 'Enviar pedido ao DEV' }).click();
  await expect(page.getByTestId('solicitacao-Socia Ficticia')).toContainText('Aguardando o DEV');
});

test('orçamento: MASTER inclui procedimento com desconto (já aprovado) e fecha (D-128)', async () => {
  test.setTimeout(120_000);
  await page.getByRole('link', { name: 'Pacientes' }).first().click();
  await expect(page).toHaveURL(/\/pacientes$/);
  await expect(async () => {
    await page.locator('#busca-paciente').fill('Paciente Ficticio');
    await page.getByRole('button', { name: 'Buscar' }).click();
    await expect(page.getByRole('cell', { name: NOME_PACIENTE })).toBeVisible({ timeout: 3000 });
  }).toPass({ timeout: 20_000 });
  await page.getByRole('cell', { name: NOME_PACIENTE }).click();
  await page.getByRole('tab', { name: 'Orçamentos' }).click();
  await page.getByRole('button', { name: 'Novo orçamento' }).click();

  await page.locator('#orcamento-profissional').click();
  await page.getByRole('option', { name: 'Dentista Ficticia' }).click();
  await page.locator('#orcamento-categoria').click();
  await page.getByRole('option', { name: 'Ortodontia' }).click();
  await page.locator('#orcamento-valor').fill('1000');
  await page.locator('#orcamento-desconto-tipo').click();
  await page.getByRole('option', { name: 'Em %' }).click();
  await page.locator('#orcamento-desconto').fill('20');
  await page.locator('#orcamento-desconto-motivo').fill('Cortesia');
  await expect(page.getByTestId('previa-desconto')).toContainText('800,00');
  await page.getByRole('button', { name: 'Salvar procedimento' }).click();

  // acima do limite (10%), mas dado pela MASTER: já nasce aprovado
  await expect(page.getByTestId('item-orcamento-Ortodontia')).toContainText('desconto aprovado');
  await expect(page.getByTestId('total-orcamento')).toContainText('800,00');
  await page.getByRole('button', { name: 'Fechar orçamento' }).click();
  await expect(page.getByTestId('orcamento').first()).toContainText('fechado');
});

test('pagamento: MASTER carrega as taxas de exemplo e paga o orçamento em PIX + carnê (D-130)', async () => {
  test.setTimeout(120_000);
  // taxas de referência (D-126)
  await page.getByRole('link', { name: 'Configurações' }).click();
  await page.getByRole('tab', { name: 'Financeiro' }).click();
  await page.getByRole('button', { name: 'Carregar exemplo', exact: true }).click();
  await expect(page.getByRole('button', { name: 'Carregar exemplo', exact: true })).toBeHidden();

  // volta ao orçamento fechado do teste anterior (R$ 800)
  await page.getByRole('link', { name: 'Pacientes' }).first().click();
  await expect(page).toHaveURL(/\/pacientes$/);
  await expect(async () => {
    await page.locator('#busca-paciente').fill('Paciente Ficticio');
    await page.getByRole('button', { name: 'Buscar' }).click();
    await expect(page.getByRole('cell', { name: NOME_PACIENTE })).toBeVisible({ timeout: 3000 });
  }).toPass({ timeout: 20_000 });
  await page.getByRole('cell', { name: NOME_PACIENTE }).click();
  await page.getByRole('tab', { name: 'Orçamentos' }).click();
  const pagamentos = page.getByTestId('pagamentos-orcamento').first();
  await expect(pagamentos.getByTestId('sem-pagamento')).toContainText('800,00');

  // parte no PIX
  await pagamentos.getByRole('button', { name: 'Registrar pagamento', exact: true }).click();
  await expect(page.locator('#pagamento-valor')).toHaveValue('800');
  await page.locator('#pagamento-valor').fill('300');
  await pagamentos.getByRole('button', { name: 'Ver formas de pagamento' }).click();
  await pagamentos.getByTestId('escolher-PIX').click();
  await pagamentos.getByRole('button', { name: 'Confirmar pagamento' }).click();
  await expect(pagamentos.getByTestId('sem-pagamento')).toContainText('500,00');

  // o resto no carnê 2x (boleto 5%: R$ 526,32 = 2 × R$ 263,16)
  await pagamentos.getByRole('button', { name: 'Registrar pagamento', exact: true }).click();
  await expect(page.locator('#pagamento-valor')).toHaveValue('500');
  await pagamentos.getByRole('button', { name: 'Ver formas de pagamento' }).click();
  await pagamentos.getByTestId('escolher-Carnê 2x').click();
  await pagamentos.getByRole('button', { name: 'Confirmar pagamento' }).click();
  await expect(pagamentos.getByTestId('sem-pagamento')).toContainText('0,00');
  const carne = pagamentos.getByTestId('pagamento').filter({ hasText: 'Carnê 2x' });
  await expect(carne).toContainText('2× R$ 263,16');

  // recebe a 1ª parcela (o valor já vem sugerido)
  await carne.getByRole('button', { name: 'Registrar recebimento' }).click();
  await expect(page.locator('#recebimento-valor')).toHaveValue('263.16');
  await carne.getByRole('button', { name: 'Confirmar recebimento' }).click();
  await expect(carne).toContainText('1 de 2 pagas');
  await expect(pagamentos.getByTestId('total-recebido')).toContainText('563,16');
});

test('repasse: MASTER vê o liberado da dentista e registra o acerto (D-131)', async () => {
  await page.getByRole('link', { name: 'Financeiro', exact: true }).first().click();
  await expect(page).toHaveURL(/\/financeiro$/);
  await expect(page.getByTestId('relatorio-financeiro')).toBeVisible();
  // Ortodontia 50% sobre R$ 1.000 (valor cheio): PIX 300/800 → 187,50; carnê 500/800 pela metade → 156,25
  const linha = page.getByTestId('repasse-Dentista Ficticia');
  await expect(linha.getByTestId('a-pagar')).toContainText('343,75');
  await linha.getByRole('button', { name: 'Detalhes' }).click();
  // o confirm() é aceito pelo tratador global da página (início do arquivo)
  await page.getByRole('button', { name: /Registrar acerto de R\$ 343,75/ }).click();
  await expect(linha.getByTestId('a-pagar')).toContainText('0,00');
  await expect(page.getByTestId('detalhe-repasse')).toContainText('Acertos');

  // recibo do acerto em PDF e planilha do relatório (D-142)
  const [recibo] = await Promise.all([
    page.waitForEvent('download'),
    page.getByTestId('recibo-acerto').first().click(),
  ]);
  expect(recibo.suggestedFilename()).toMatch(/^recibo-repasse-.*\.pdf$/);
  const [planilha] = await Promise.all([
    page.waitForEvent('download'),
    page.getByTestId('exportar-planilha').click(),
  ]);
  expect(planilha.suggestedFilename()).toMatch(/^relatorio-financeiro-.*\.csv$/);
});

test('calculadora: MASTER simula um valor avulso com as taxas vigentes (D-142)', async () => {
  await page.getByRole('link', { name: 'Calculadora', exact: true }).first().click();
  await expect(page).toHaveURL(/\/calculadora$/);
  await page.locator('#calculadora-valor').fill('1.000,00');
  await page.getByRole('button', { name: 'Calcular', exact: true }).click();
  await expect(page.getByTestId('calculadora-opcoes')).toBeVisible();
  await expect(page.getByTestId('opcao-PIX')).toContainText('R$');
  await expect(page.getByTestId('opcao-Carnê 2x')).toBeVisible();
});
