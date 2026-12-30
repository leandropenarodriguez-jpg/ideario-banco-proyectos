import { ChangeDetectionStrategy, Component, input } from '@angular/core';

export type NombreIcono =
  | 'panel'
  | 'validacion'
  | 'proyectos'
  | 'categorias'
  | 'usuarios'
  | 'perfil'
  | 'repositorio'
  | 'mapa'
  | 'capas'
  | 'configuracion'
  | 'menos'
  | 'brujula'
  | 'campana'
  | 'salir'
  | 'buscar'
  | 'flecha'
  | 'alerta'
  | 'recargar'
  | 'documento'
  | 'descargar'
  | 'check'
  | 'reloj'
  | 'chevron'
  | 'ojo'
  | 'ojo-cerrado'
  | 'copiar'
  | 'cerrar'
  | 'filtro'
  | 'taxonomia'
  | 'mas'
  | 'editar'
  | 'subir'
  | 'apagar'
  | 'papelera'
  | 'analisis'
  | 'credito'
  | 'candado'
  | 'ods-1'
  | 'ods-2'
  | 'ods-3'
  | 'ods-4'
  | 'ods-5'
  | 'ods-6'
  | 'ods-7'
  | 'ods-8'
  | 'ods-9'
  | 'ods-10'
  | 'ods-11'
  | 'ods-12'
  | 'ods-13'
  | 'ods-14'
  | 'ods-15'
  | 'ods-16'
  | 'ods-17'
  | 'ampliar'
  | 'reducir'
  | 'menu';

/**
 * Iconografía propia, autoalojada: trazos de 1.7 px, terminales redondeados.
 * El peso óptico sigue el lenguaje de navegación de Fluent sin copiar ni
 * depender de una biblioteca externa.
 * Inline en plantilla (sin innerHTML) para evitar cualquier vía de inyección.
 */
@Component({
  selector: 'app-icono',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host {
      display: inline-flex;
      line-height: 0;
      flex-shrink: 0;
    }
  `,
  template: `
    <svg
      xmlns="http://www.w3.org/2000/svg"
      [attr.width]="tamano()"
      [attr.height]="tamano()"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      stroke-width="1.7"
      stroke-linecap="round"
      stroke-linejoin="round"
      aria-hidden="true"
    >
      @switch (nombre()) {
        @case ('panel') {
          <rect x="3" y="3" width="7" height="7" rx="1" />
          <rect x="14" y="3" width="7" height="7" rx="1" />
          <rect x="3" y="14" width="7" height="7" rx="1" />
          <rect x="14" y="14" width="7" height="7" rx="1" />
        }
        @case ('validacion') {
          <path d="M22 12h-6l-2 3h-4l-2-3H2" />
          <path
            d="M5.45 5.11 2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z"
          />
        }
        @case ('proyectos') {
          <path
            d="M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z"
          />
        }
        @case ('categorias') {
          <path
            d="M12.586 2.586A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l6.58-6.58a2.426 2.426 0 0 0 0-3.42z"
          />
          <circle cx="7.5" cy="7.5" r="0.5" fill="currentColor" />
        }
        @case ('usuarios') {
          <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" />
          <circle cx="9" cy="7" r="4" />
          <path d="M22 21v-2a4 4 0 0 0-3-3.87" />
          <path d="M16 3.13a4 4 0 0 1 0 7.75" />
        }
        @case ('perfil') {
          <circle cx="12" cy="8" r="4" />
          <path d="M4 21a8 8 0 0 1 16 0" />
        }
        @case ('repositorio') {
          <path d="M12 7v14" />
          <path
            d="M3 18a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h5a4 4 0 0 1 4 4 4 4 0 0 1 4-4h5a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1h-6a3 3 0 0 0-3 3 3 3 0 0 0-3-3z"
          />
        }
        @case ('mapa') {
          <path
            d="M20 10c0 4.993-5.539 10.193-7.399 11.799a1 1 0 0 1-1.202 0C9.539 20.193 4 14.993 4 10a8 8 0 0 1 16 0"
          />
          <circle cx="12" cy="10" r="3" />
        }
        @case ('capas') {
          <path d="m12 2 9 5-9 5-9-5 9-5Z" />
          <path d="m3 12 9 5 9-5" />
          <path d="m3 17 9 5 9-5" />
        }
        @case ('configuracion') {
          <path
            d="M10 3h4l.6 2.2 1.45.84 2.15-.62 2 3.46-1.55 1.58v1.68l1.55 1.58-2 3.46-2.15-.62-1.45.84L14 21h-4l-.6-2.2-1.45-.84-2.15.62-2-3.46 1.55-1.58v-1.68L3.8 9.88l2-3.46 2.15.62 1.45-.84L10 3Z"
          />
          <circle cx="12" cy="12" r="2.7" />
        }
        @case ('menos') {
          <path d="M5 12h14" />
        }
        @case ('brujula') {
          <circle cx="12" cy="12" r="9" />
          <path d="m15.5 8.5-2 5-5 2 2-5 5-2Z" />
          <path d="M12 3v2M12 19v2M3 12h2M19 12h2" />
        }
        @case ('campana') {
          <path d="M10.268 21a2 2 0 0 0 3.464 0" />
          <path
            d="M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326"
          />
        }
        @case ('salir') {
          <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
          <polyline points="16 17 21 12 16 7" />
          <line x1="21" x2="9" y1="12" y2="12" />
        }
        @case ('buscar') {
          <circle cx="11" cy="11" r="8" />
          <path d="m21 21-4.3-4.3" />
        }
        @case ('flecha') {
          <path d="M5 12h14" />
          <path d="m12 5 7 7-7 7" />
        }
        @case ('alerta') {
          <path d="m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3" />
          <path d="M12 9v4" />
          <path d="M12 17h.01" />
        }
        @case ('recargar') {
          <path d="M21 12a9 9 0 1 1-9-9c2.52 0 4.93 1 6.74 2.74L21 8" />
          <path d="M21 3v5h-5" />
        }
        @case ('documento') {
          <path d="M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z" />
          <path d="M14 2v4a2 2 0 0 0 2 2h4" />
          <path d="M10 9H8" />
          <path d="M16 13H8" />
          <path d="M16 17H8" />
        }
        @case ('descargar') {
          <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
          <polyline points="7 10 12 15 17 10" />
          <line x1="12" x2="12" y1="15" y2="3" />
        }
        @case ('check') {
          <path d="M20 6 9 17l-5-5" />
        }
        @case ('reloj') {
          <circle cx="12" cy="12" r="10" />
          <polyline points="12 6 12 12 16 14" />
        }
        @case ('chevron') {
          <path d="m9 18 6-6-6-6" />
        }
        <!--
          Las cuatro esquinas, saliendo o entrando. No se usa el más y el menos
          del zoom: en una columna de botones donde el de arriba amplía el marco
          y el de debajo acerca el mapa, dos signos iguales serían dos cosas
          distintas con la misma cara.
        -->
        @case ('ampliar') {
          <path d="M8 3H5a2 2 0 0 0-2 2v3" />
          <path d="M16 3h3a2 2 0 0 1 2 2v3" />
          <path d="M21 16v3a2 2 0 0 1-2 2h-3" />
          <path d="M3 16v3a2 2 0 0 0 2 2h3" />
        }
        @case ('reducir') {
          <path d="M8 3v3a2 2 0 0 1-2 2H3" />
          <path d="M16 3v3a2 2 0 0 0 2 2h3" />
          <path d="M16 21v-3a2 2 0 0 1 2-2h3" />
          <path d="M8 21v-3a2 2 0 0 0-2-2H3" />
        }
        @case ('ojo') {
          <path
            d="M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0"
          />
          <circle cx="12" cy="12" r="3" />
        }
        @case ('ojo-cerrado') {
          <path d="m3 3 18 18" />
          <path d="M10.6 10.6a2 2 0 0 0 2.8 2.8" />
          <path d="M9.9 4.2A10.7 10.7 0 0 1 21.94 11.65a1 1 0 0 1 0 .7 10.9 10.9 0 0 1-2.2 3.35" />
          <path d="M6.2 6.2a10.8 10.8 0 0 0-4.14 5.45 1 1 0 0 0 0 .7A10.75 10.75 0 0 0 16.5 18.5" />
        }
        @case ('copiar') {
          <rect x="9" y="9" width="12" height="12" rx="2" />
          <path d="M6 15H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h8a2 2 0 0 1 2 2v1" />
        }
        @case ('cerrar') {
          <path d="M18 6 6 18" />
          <path d="m6 6 12 12" />
        }
        @case ('filtro') {
          <polygon points="22 3 2 3 10 12.46 10 19 14 21 14 12.46 22 3" />
        }
        @case ('taxonomia') {
          <rect x="9" y="2" width="6" height="5" rx="1" />
          <rect x="2" y="17" width="6" height="5" rx="1" />
          <rect x="16" y="17" width="6" height="5" rx="1" />
          <path d="M12 7v3" />
          <path d="M5 17v-3a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v3" />
        }
        @case ('mas') {
          <path d="M12 5v14" />
          <path d="M5 12h14" />
        }
        @case ('editar') {
          <path
            d="M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z"
          />
          <path d="m15 5 4 4" />
        }
        @case ('subir') {
          <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
          <polyline points="17 8 12 3 7 8" />
          <line x1="12" x2="12" y1="3" y2="15" />
        }
        @case ('papelera') {
          <path d="M3 6h18" />
          <path d="M8 6V4h8v2" />
          <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6" />
          <path d="M10 11v6M14 11v6" />
        }
        @case ('apagar') {
          <path d="M12 2v10" />
          <path d="M18.4 6.6a9 9 0 1 1-12.77.04" />
        }
        <!--
          Crédito. Una moneda con su cifra dentro, no un billete ni un carrito:
          lo que se compra aquí no es una cosa que se lleva, es una unidad de
          uso. El aro interior la separa de cualquier círculo de estado.
        -->
        @case ('credito') {
          <circle cx="12" cy="12" r="8.5" />
          <circle cx="12" cy="12" r="4.5" />
        }
        <!--
          Candado cerrado. Es lo que no está abierto todavía, y por eso el arco
          va entero: un candado abierto diría lo contrario de lo que pasa.
        -->
        @case ('candado') {
          <rect x="4.5" y="10.5" width="15" height="10" rx="2" />
          <path d="M8 10.5V7.5a4 4 0 0 1 8 0v3" />
        }
        <!--
          Análisis por IA. Es un procesador y no una varita ni unas chispas: lo
          que hay que comunicar es que esto lo hizo una máquina y que por eso se
          audita, no que sea mágico.
        -->
        @case ('analisis') {
          <rect x="5" y="5" width="14" height="14" rx="2" />
          <rect x="9" y="9" width="6" height="6" />
          <path d="M9 2v3" />
          <path d="M15 2v3" />
          <path d="M9 19v3" />
          <path d="M15 19v3" />
          <path d="M2 9h3" />
          <path d="M2 15h3" />
          <path d="M19 9h3" />
          <path d="M19 15h3" />
        }
        <!--
          Los pictogramas ODS son metáforas editoriales de Ideario. No
          reproducen ni adaptan la iconografía de Naciones Unidas.
        -->
        @case ('ods-1') {
          <path d="M3 11.5 12 4l9 7.5" />
          <path d="M6 10v10h12V10" />
          <path d="M9 20v-5h6v5" />
          <path d="M4 7h3M5.5 5.5v3" />
        }
        @case ('ods-2') {
          <path d="M12 21V8" />
          <path d="M12 11c-4 0-6-2.2-6-5 4 0 6 2.2 6 5Z" />
          <path d="M12 15c4 0 6-2.2 6-5-4 0-6 2.2-6 5Z" />
          <path d="M8 21h8" />
        }
        @case ('ods-3') {
          <path
            d="M20.5 9.2c0 5-8.5 10.3-8.5 10.3S3.5 14.2 3.5 9.2A4.7 4.7 0 0 1 12 6.4a4.7 4.7 0 0 1 8.5 2.8Z"
          />
          <path d="M7.5 12h2l1.2-2.5 2.1 5 1.2-2.5h2.5" />
        }
        @case ('ods-4') {
          <path d="M3 5.5h5a4 4 0 0 1 4 4v10a4 4 0 0 0-4-4H3Z" />
          <path d="M21 5.5h-5a4 4 0 0 0-4 4v10a4 4 0 0 1 4-4h5Z" />
          <path d="m17.5 3 2 2-4.5 4.5-2.5.5.5-2.5L17.5 3Z" />
        }
        @case ('ods-5') {
          <circle cx="8" cy="8" r="3" />
          <circle cx="16" cy="8" r="3" />
          <path d="M8 11v8M5.5 16h5M16 11v8M13.5 14h5" />
          <path d="M10.5 5.5h3M10.5 8h3" />
        }
        @case ('ods-6') {
          <path d="M12 3s5 5.4 5 9a5 5 0 0 1-10 0c0-3.6 5-9 5-9Z" />
          <path d="M3 18c2-1 4-1 6 0s4 1 6 0 4-1 6 0" />
          <path d="M4 21c2-1 4-1 6 0s4 1 6 0 3.5-1 5 0" />
        }
        @case ('ods-7') {
          <circle cx="12" cy="12" r="4.5" />
          <path
            d="M12 2v2M12 20v2M2 12h2M20 12h2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M19.1 4.9l-1.4 1.4M6.3 17.7l-1.4 1.4"
          />
          <path d="m13 7-3 5h3l-2 5 4-6h-3l1-4Z" />
        }
        @case ('ods-8') {
          <rect x="3" y="7" width="18" height="12" rx="2" />
          <path d="M9 7V4h6v3M3 12h18M10 12v2h4v-2" />
          <path d="m15 5 3-3m0 0v3m0-3h-3" />
        }
        @case ('ods-9') {
          <path d="M3 20V9l5 3V8l5 3V5l4 2v13Z" />
          <path d="M3 20h18M7 16h2M12 16h2" />
          <circle cx="19" cy="9" r="2" />
          <path d="M19 6V4M22 9h-1M19 12v2" />
        }
        @case ('ods-10') {
          <path d="M3 8h12M12 5l3 3-3 3" />
          <path d="M21 16H9M12 13l-3 3 3 3" />
          <path d="M5 12h14" />
        }
        @case ('ods-11') {
          <path d="M3 21V9h6v12M9 21V4h7v17M16 21v-9h5v9" />
          <path d="M5.5 12h1M5.5 16h1M12 8h1M12 12h1M12 16h1M18.5 15h1" />
          <path d="M2 21h20" />
        }
        @case ('ods-12') {
          <path d="m8 8 4-2 4 2-4 2-4-2Z" />
          <path d="M8 8v5l4 2 4-2V8" />
          <path d="M7 4.5A8 8 0 0 1 19.5 9M17 7l2.5 2L22 6.5" />
          <path d="M17 19.5A8 8 0 0 1 4.5 15M7 17l-2.5-2L2 17.5" />
        }
        @case ('ods-13') {
          <path d="M9 5a3 3 0 0 1 6 0v8.3a5 5 0 1 1-6 0V5Z" />
          <path d="M12 8v7M12 18h.01" />
          <path d="M17.5 6.5h3M18.5 9h3" />
        }
        @case ('ods-14') {
          <path d="M5 13c3.2-4 7.2-4 11 0-3.8 4-7.8 4-11 0Z" />
          <path d="m16 13 4-3v6l-4-3ZM9 13h.01" />
          <path d="M3 6c2-1 4-1 6 0s4 1 6 0 4-1 6 0" />
          <path d="M3 20c2-1 4-1 6 0s4 1 6 0 4-1 6 0" />
        }
        @case ('ods-15') {
          <path d="M12 21v-8" />
          <path d="M12 13 8 9M12 16l4-4" />
          <path
            d="M12 3c-4 0-7 3-7 7 0 2.5 1.5 4 4 4 1.2 0 2.2-.4 3-1.2.8.8 1.8 1.2 3 1.2 2.5 0 4-1.5 4-4 0-4-3-7-7-7Z"
          />
          <path d="M4 21h16" />
        }
        @case ('ods-16') {
          <path d="M12 3 4 7h16l-8-4Z" />
          <path d="M6 10v7M10 10v7M14 10v7M18 10v7M3 21h18M4 17h16" />
          <path d="M9 7h6" />
        }
        @case ('ods-17') {
          <circle cx="12" cy="5" r="3" />
          <circle cx="6" cy="17" r="3" />
          <circle cx="18" cy="17" r="3" />
          <path d="m10.6 7.6-3.2 6.8M13.4 7.6l3.2 6.8M9 17h6" />
        }
        @case ('menu') {
          <line x1="4" y1="6.5" x2="20" y2="6.5" />
          <line x1="4" y1="12" x2="20" y2="12" />
          <line x1="4" y1="17.5" x2="20" y2="17.5" />
        }
      }
    </svg>
  `,
})
export class Icono {
  readonly nombre = input.required<NombreIcono>();
  readonly tamano = input(18);
}
