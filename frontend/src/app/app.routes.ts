import { Routes } from '@angular/router';
import {
  autenticadoGuard,
  desafioGuard,
  perfilGuard,
  sessaoCompletaGuard,
} from './core/guards/auth.guards';

/** Cada tela é carregada só quando aberta (lazy loading), para o carregamento inicial ficar leve. */
export const routes: Routes = [
  {
    path: 'login',
    loadComponent: () => import('./pages/login/login.page').then((m) => m.LoginPage),
    title: 'Entrar — ClinicaViene',
  },
  {
    path: 'dois-fatores',
    loadComponent: () =>
      import('./pages/dois-fatores/dois-fatores.page').then((m) => m.DoisFatoresPage),
    canActivate: [desafioGuard],
    title: 'Verificação — ClinicaViene',
  },
  {
    path: 'recuperar-senha',
    loadComponent: () =>
      import('./pages/recuperar-senha/recuperar-senha.page').then((m) => m.RecuperarSenhaPage),
    title: 'Recuperar senha — ClinicaViene',
  },
  {
    path: 'trocar-senha',
    loadComponent: () =>
      import('./pages/trocar-senha/trocar-senha.page').then((m) => m.TrocarSenhaPage),
    canActivate: [autenticadoGuard],
    title: 'Trocar senha — ClinicaViene',
  },
  {
    // Cadastro do paciente pelo convite (público; o token vem depois do # — D-100).
    path: 'cadastro',
    loadComponent: () => import('./pages/cadastro/cadastro.page').then((m) => m.CadastroPage),
    title: 'Cadastro — Viene Odontologia & Saúde',
  },
  {
    // Download do documento assinado (ficha ou registro de procedimento) pelo link (público; token depois do # — D-094).
    path: 'documento',
    loadComponent: () => import('./pages/documento/documento.page').then((m) => m.DocumentoPage),
    title: 'Documento assinado — Viene Odontologia & Saúde',
  },
  {
    // O paciente assina o registro de procedimento depois, pelo link (público; token depois do # — D-137).
    path: 'assinar',
    loadComponent: () => import('./pages/assinar/assinar.page').then((m) => m.AssinarPage),
    title: 'Assinatura do atendimento — Viene Odontologia & Saúde',
  },
  {
    path: '',
    loadComponent: () => import('./layout/shell.component').then((m) => m.ShellComponent),
    canActivate: [autenticadoGuard, sessaoCompletaGuard],
    children: [
      {
        path: '',
        loadComponent: () => import('./pages/inicio/inicio.page').then((m) => m.InicioPage),
        title: 'ClinicaViene',
      },
      {
        path: 'usuarios',
        loadComponent: () => import('./pages/usuarios/usuarios.page').then((m) => m.UsuariosPage),
        canActivate: [perfilGuard('DEV', 'MASTER')],
        title: 'Usuários — ClinicaViene',
      },
      {
        path: 'pacientes',
        loadComponent: () =>
          import('./pages/pacientes/pacientes.page').then((m) => m.PacientesPage),
        canActivate: [perfilGuard('ADMIN', 'MASTER')],
        title: 'Pacientes — ClinicaViene',
      },
      {
        // ficha de saúde do paciente para o profissional vinculado (D-088, D-118)
        path: 'pacientes/:id/ficha-saude',
        loadComponent: () =>
          import('./pages/ficha-saude/ficha-saude.page').then((m) => m.FichaSaudePage),
        canActivate: [perfilGuard('PROFISSIONAL')],
        title: 'Ficha de saúde — ClinicaViene',
      },
      {
        // prontuário do paciente para o profissional vinculado ou em emergência (D-121, D-122)
        path: 'pacientes/:id/prontuario',
        loadComponent: () =>
          import('./pages/prontuario/prontuario.page').then((m) => m.ProntuarioPage),
        canActivate: [perfilGuard('PROFISSIONAL')],
        title: 'Prontuário — ClinicaViene',
      },
      {
        path: 'pacientes/:id',
        loadComponent: () => import('./pages/pacientes/paciente.page').then((m) => m.PacientePage),
        canActivate: [perfilGuard('ADMIN', 'MASTER')],
        title: 'Paciente — ClinicaViene',
      },
      {
        path: 'agenda',
        loadComponent: () => import('./pages/agenda/agenda.page').then((m) => m.AgendaPage),
        canActivate: [perfilGuard('ADMIN', 'MASTER', 'PROFISSIONAL')],
        title: 'Agenda — ClinicaViene',
      },
      {
        path: 'agenda/horarios',
        loadComponent: () => import('./pages/agenda/horarios.page').then((m) => m.HorariosPage),
        // o profissional vê "Meus horários": bloqueia os próprios e responde aos pedidos (D-113)
        canActivate: [perfilGuard('ADMIN', 'MASTER', 'PROFISSIONAL')],
        title: 'Horários dos profissionais — ClinicaViene',
      },
      {
        path: 'financeiro',
        loadComponent: () =>
          import('./pages/financeiro/financeiro.page').then((m) => m.FinanceiroPage),
        // descontos a aprovar (D-128), relatório e repasses com acerto (D-131)
        canActivate: [perfilGuard('MASTER')],
        title: 'Financeiro — ClinicaViene',
      },
      {
        // calculadora avulsa: simula um valor sem orçamento (D-129, D-142)
        path: 'calculadora',
        loadComponent: () =>
          import('./pages/financeiro/calculadora.page').then((m) => m.CalculadoraPage),
        canActivate: [perfilGuard('ADMIN', 'MASTER')],
        title: 'Calculadora de pagamento — ClinicaViene',
      },
      {
        // o profissional vê os próprios repasses e baixa o recibo dos acertos (D-142)
        path: 'meus-repasses',
        loadComponent: () =>
          import('./pages/financeiro/meus-repasses.page').then((m) => m.MeusRepassesPage),
        canActivate: [perfilGuard('PROFISSIONAL')],
        title: 'Meus repasses — ClinicaViene',
      },
      {
        path: 'configuracoes',
        loadComponent: () =>
          import('./pages/configuracoes/configuracoes.page').then((m) => m.ConfiguracoesPage),
        // DEV: só a aba Financeiro (D-126)
        canActivate: [perfilGuard('MASTER', 'DEV')],
        title: 'Configurações — ClinicaViene',
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
