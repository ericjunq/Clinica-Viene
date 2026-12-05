import { Component, input } from '@angular/core';

/**
 * Marca Viene (D-082, D-134): monograma oficial + "VIENE / ODONTOLOGIA & SAÚDE".
 * O monograma é o contorno extraído da arte oficial da clínica (foto da fachada, `docs/identidade/`), em vetor —
 * fica nítido em qualquer tamanho. O nome segue a arte: letras finas e bem espaçadas.
 */
@Component({
  selector: 'app-logo',
  template: `
    <div
      class="logo"
      [class.compacto]="compacto()"
      role="img"
      aria-label="Viene Odontologia & Saúde"
    >
      <svg class="monograma" viewBox="0 0 100 87.67" aria-hidden="true">
        <path
          fill-rule="evenodd"
          d="M78.39 0.69 L81.47 0.85 L83.91 1.28 L85.81 1.80 L88.04 2.69 L89.74 3.52 L91.03 4.30 L92.56 5.42 L94.80 7.44 L95.53 8.21 L98.16 12.15 L98.69 13.23 L99.25 14.86 L99.37 16.13 L99.26 17.41 L98.92 18.44 L98.13 20.08 L94.55 26.18 L78.38 52.51 L73.01 60.98 L65.85 72.71 L62.03 78.67 L60.87 80.40 L59.81 81.75 L57.93 83.56 L55.49 85.27 L52.99 86.46 L51.69 86.88 L51.01 87.00 L47.73 87.00 L45.08 86.43 L42.94 85.58 L41.69 84.87 L40.01 83.67 L38.72 82.42 L37.73 81.23 L35.77 78.46 L33.93 75.57 L30.49 70.49 L25.36 62.37 L25.09 61.71 L25.18 61.37 L25.34 61.23 L26.04 61.05 L30.18 61.12 L32.95 61.01 L37.21 61.00 L38.56 61.16 L39.13 61.50 L39.61 62.07 L43.20 67.80 L44.72 69.97 L45.56 70.97 L46.38 71.66 L47.16 72.14 L47.81 72.40 L48.52 72.50 L49.39 72.49 L50.17 72.34 L50.99 72.01 L51.96 71.49 L52.61 70.99 L53.20 70.30 L54.57 68.22 L61.23 57.26 L66.60 49.03 L75.15 35.46 L79.20 28.80 L82.81 23.19 L85.08 19.24 L85.41 18.41 L85.63 17.47 L85.66 16.73 L85.54 16.14 L85.22 15.42 L84.71 14.66 L84.09 14.01 L83.33 13.39 L82.46 12.87 L81.57 12.50 L79.43 11.99 L76.87 11.95 L75.96 12.08 L74.57 12.41 L72.62 13.12 L71.22 13.90 L70.07 14.72 L68.56 15.97 L67.37 17.20 L66.11 19.05 L60.09 28.70 L58.37 31.24 L52.04 41.27 L49.81 45.02 L48.38 47.16 L46.75 49.11 L45.04 50.62 L43.90 51.45 L42.21 52.41 L40.35 53.20 L38.88 53.68 L36.39 54.21 L33.29 54.32 L31.08 54.22 L27.79 53.60 L25.42 52.87 L23.16 51.67 L21.36 50.47 L19.68 49.04 L18.39 47.57 L16.57 45.13 L12.35 38.75 L11.08 36.67 L9.45 34.38 L2.14 22.57 L1.34 20.72 L0.79 18.74 L0.65 17.84 L0.65 16.26 L0.79 15.25 L1.32 13.35 L2.23 11.27 L2.84 10.16 L4.39 8.13 L5.26 7.17 L7.42 5.28 L9.56 3.85 L11.94 2.66 L14.14 1.87 L17.06 1.23 L18.43 1.10 L21.64 1.02 L25.75 1.16 L28.23 1.67 L29.71 2.14 L32.48 3.29 L34.57 4.43 L37.52 6.66 L40.02 9.01 L41.80 11.37 L43.32 13.88 L44.34 16.43 L44.45 17.46 L44.23 18.24 L43.39 19.71 L39.16 25.97 L38.84 26.34 L38.48 26.54 L38.08 26.57 L37.69 26.42 L36.79 25.48 L34.27 21.78 L32.82 19.30 L31.42 17.14 L30.10 15.35 L29.34 14.62 L28.16 13.72 L27.20 13.18 L26.14 12.74 L23.87 12.02 L22.00 11.82 L19.93 11.93 L17.77 12.53 L15.97 13.38 L14.96 14.21 L13.97 15.63 L13.30 17.38 L13.23 18.41 L13.39 19.28 L13.79 20.25 L14.84 22.20 L19.38 29.41 L21.22 31.95 L24.11 36.55 L25.73 38.84 L27.22 40.34 L28.27 41.15 L29.07 41.61 L30.04 42.02 L30.87 42.23 L32.06 42.44 L33.02 42.42 L35.33 42.07 L37.29 41.38 L38.79 40.34 L40.25 38.70 L42.10 35.93 L43.58 33.39 L46.73 28.36 L56.48 13.10 L58.51 10.18 L59.57 8.94 L60.67 7.85 L61.98 6.74 L64.37 4.98 L66.89 3.47 L68.50 2.66 L71.07 1.78 L74.78 0.88 L75.70 0.77 L78.28 0.70 Z"
        />
      </svg>
      @if (!somenteMonograma()) {
        <div class="nome" aria-hidden="true">
          <span class="viene">VIENE</span>
          <span class="subtitulo">ODONTOLOGIA &amp; SAÚDE</span>
        </div>
      }
    </div>
  `,
  styles: `
    .logo {
      display: inline-flex;
      align-items: center;
      gap: 0.9rem;
      color: var(--viene-caramelo);
    }
    .monograma {
      width: 3.4rem;
      height: auto;
      fill: currentColor;
    }
    .nome {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      line-height: 1.05;
    }
    .viene {
      font-family: 'Montserrat', sans-serif;
      font-size: 2.3rem;
      font-weight: 300;
      letter-spacing: 0.42em;
      margin-right: -0.42em;
      color: var(--viene-marrom);
    }
    .subtitulo {
      margin-top: 0.3rem;
      font-family: 'Montserrat', sans-serif;
      font-size: 0.68rem;
      font-weight: 400;
      letter-spacing: 0.32em;
      color: var(--viene-marrom);
    }
    .compacto {
      gap: 0.6rem;
    }
    .compacto .monograma {
      width: 2.3rem;
    }
    .compacto .viene {
      font-size: 1.45rem;
    }
    .compacto .subtitulo {
      margin-top: 0.15rem;
      font-size: 0.45rem;
    }
  `,
})
export class LogoComponent {
  readonly compacto = input(false);
  readonly somenteMonograma = input(false);
}
