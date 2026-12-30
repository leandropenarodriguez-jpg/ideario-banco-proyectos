import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ETIQUETA_ESTADO, EstadoProyecto } from '../../../core/models/modelos';
import { EstadoBadge } from './estado-badge';

/**
 * Se saca del mapa de rótulos en vez de escribirse aquí: `Record` obliga a que
 * el mapa tenga los ocho, así que un estado nuevo entra solo en la prueba. Una
 * lista copiada a mano se queda corta el día que se añada uno y nadie se entera.
 */
const TODOS = Object.keys(ETIQUETA_ESTADO) as EstadoProyecto[];

describe('insignia de estado', () => {
  let fixture: ComponentFixture<EstadoBadge>;

  async function montar(estado: EstadoProyecto) {
    await TestBed.configureTestingModule({ imports: [EstadoBadge] }).compileComponents();

    fixture = TestBed.createComponent(EstadoBadge);
    fixture.componentRef.setInput('estado', estado);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  /**
   * El color nunca va solo: quien no distingue el verde del ámbar —o mira la
   * pantalla en escala de grises— tiene que poder leer el estado igual.
   */
  it('escribe siempre el rótulo del estado', async () => {
    const raiz = await montar('publicado');

    expect(raiz.textContent?.trim()).toBe('Publicado');
  });

  /**
   * El SCSS pinta el relleno, el canto y el punto a partir de esta clase. Si el
   * nombre se despeinara, la insignia saldría **sin píldora** y sin error: es
   * justo lo que le pasó a la tarjeta cuando su punto se quedó sin estilo.
   */
  it('lleva la clase del estado, que es de donde cuelga su color', async () => {
    const raiz = await montar('en_revision');

    const badge = raiz.querySelector('.badge');
    expect(badge?.classList.contains('estado-en_revision')).toBe(true);
  });

  /**
   * Los ocho, no los cinco de siempre. Un estado sin clase propia hereda el
   * `var()` vacío y se queda transparente, y los que menos se ven en pantalla
   * —archivado, rechazado— son justo los que nadie comprobaría a mano.
   */
  it('cubre los ocho estados con rótulo y clase', async () => {
    for (const estado of TODOS) {
      const raiz = await montar(estado);

      expect(raiz.textContent?.trim()).toBe(ETIQUETA_ESTADO[estado]);
      expect(raiz.querySelector(`.badge.estado-${estado}`)).not.toBeNull();
      TestBed.resetTestingModule();
    }
  });

  /** El punto es decoración: el lector de pantalla ya tiene el rótulo. */
  it('esconde el punto de los lectores de pantalla', async () => {
    const raiz = await montar('aprobado');

    expect(raiz.querySelector('.dot')?.getAttribute('aria-hidden')).toBe('true');
  });
});
