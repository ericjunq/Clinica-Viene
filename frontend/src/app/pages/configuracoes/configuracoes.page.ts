import { Component, computed, inject } from '@angular/core';
import { MatTabsModule } from '@angular/material/tabs';
import { CategoriasComponent } from './categorias.component';
import { ConsultoriosComponent } from './consultorios.component';
import { FinanceiroConfigComponent } from './financeiro-config.component';
import { AuthService } from '../../core/services/auth.service';
import { ModelosAnamneseComponent } from './modelos-anamnese.component';
import { ProntuarioConfigComponent } from './prontuario-config.component';
import { TermosComponent } from './termos.component';

/**
 * Configurações do MASTER: termos LGPD e fichas de saúde (D-089), consultórios e categorias de procedimento (D-106),
 * prontuário por área (D-120) e financeiro (D-126). O DEV vê só a aba Financeiro.
 */
@Component({
  selector: 'app-configuracoes-page',
  imports: [
    MatTabsModule,
    TermosComponent,
    ModelosAnamneseComponent,
    ConsultoriosComponent,
    CategoriasComponent,
    ProntuarioConfigComponent,
    FinanceiroConfigComponent,
  ],
  template: `
    <h1>Configurações</h1>
    <mat-tab-group animationDuration="0ms" mat-stretch-tabs="false">
      @if (ehMaster()) {
        <mat-tab label="Termos e consentimentos"><app-termos /></mat-tab>
        <mat-tab label="Fichas de saúde"><app-modelos-anamnese /></mat-tab>
        <mat-tab label="Consultórios"><app-consultorios /></mat-tab>
        <mat-tab label="Categorias de procedimento"><app-categorias /></mat-tab>
        <mat-tab label="Prontuário"><app-prontuario-config /></mat-tab>
      }
      <!-- financeiro: MASTER e DEV (D-126) -->
      <mat-tab label="Financeiro"><app-financeiro-config /></mat-tab>
    </mat-tab-group>
  `,
})
export class ConfiguracoesPage {
  private readonly usuario = inject(AuthService).usuario;
  protected readonly ehMaster = computed(() => this.usuario()?.perfil === 'MASTER');
}
