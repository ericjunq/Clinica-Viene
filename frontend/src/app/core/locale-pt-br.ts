import { registerLocaleData } from '@angular/common';
import localePt from '@angular/common/locales/pt';

/**
 * Dados de formatação pt-BR (vírgula decimal, "R$") para os pipes com locale explícito ('pt-BR'). Importar este
 * arquivo registra; o app não troca o LOCALE_ID padrão (as telas existentes seguem como estão).
 */
registerLocaleData(localePt, 'pt-BR');
