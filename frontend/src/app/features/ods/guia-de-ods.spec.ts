import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';

import { SesionService } from '../../core/auth/sesion.service';
import { OdsService } from '../../core/data/ods.service';
import { ObjetivoDesarrolloSostenible } from '../../core/models/modelos';
import { GuiaDeOds } from './guia-de-ods';

/** Los diecisiete tal como los sirve el backend: número, nombre y color. */
const CATALOGO: ObjetivoDesarrolloSostenible[] = [
  { numero: 1, nombre: 'Fin de la pobreza', color: '#E5243B' },
  { numero: 2, nombre: 'Hambre cero', color: '#DDA63A' },
  { numero: 3, nombre: 'Salud y bienestar', color: '#4C9F38' },
  { numero: 4, nombre: 'Educación de calidad', color: '#C5192D' },
  { numero: 5, nombre: 'Igualdad de género', color: '#FF3A21' },
  { numero: 6, nombre: 'Agua limpia y saneamiento', color: '#26BDE2' },
  { numero: 7, nombre: 'Energía asequible y no contaminante', color: '#FCC30B' },
  { numero: 8, nombre: 'Trabajo decente y crecimiento económico', color: '#A21942' },
  { numero: 9, nombre: 'Industria, innovación e infraestructura', color: '#FD6925' },
  { numero: 10, nombre: 'Reducción de las desigualdades', color: '#DD1367' },
  { numero: 11, nombre: 'Ciudades y comunidades sostenibles', color: '#FD9D24' },
  { numero: 12, nombre: 'Producción y consumo responsables', color: '#BF8B2E' },
  { numero: 13, nombre: 'Acción por el clima', color: '#3F7E44' },
  { numero: 14, nombre: 'Vida submarina', color: '#0A97D9' },
  { numero: 15, nombre: 'Vida de ecosistemas terrestres', color: '#56C02B' },
  { numero: 16, nombre: 'Paz, justicia e instituciones sólidas', color: '#00689D' },
  { numero: 17, nombre: 'Alianzas para lograr los objetivos', color: '#19486A' },
];

interface Interno {
  elegir(numero: number): Promise<void>;
  siguiente(): void;
  anterior(): void;
  alPulsarTecla(evento: KeyboardEvent): void;
}

describe('GuiaDeOds', () => {
  let autenticado: boolean;

  const montar = async (): Promise<ComponentFixture<GuiaDeOds>> => {
    const fixture = TestBed.createComponent(GuiaDeOds);
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture;
  };

  const interno = (fixture: ComponentFixture<GuiaDeOds>) =>
    fixture.componentInstance as unknown as Interno;

  const texto = (fixture: ComponentFixture<GuiaDeOds>) =>
    fixture.nativeElement.textContent as string;

  const tarjetas = (fixture: ComponentFixture<GuiaDeOds>) =>
    Array.from(
      fixture.nativeElement.querySelectorAll('.tarjeta-ods') as NodeListOf<HTMLButtonElement>,
    );

  beforeEach(() => {
    autenticado = false;

    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: OdsService, useValue: { catalogo: vi.fn().mockResolvedValue(CATALOGO) } },
        {
          provide: SesionService,
          useValue: { autenticado: () => autenticado, usuario: () => null },
        },
      ],
    });
  });

  describe('los diecisiete están, y sin depender del recorrido', () => {
    it('la rejilla los enseña todos de una vez', async () => {
      const fixture = await montar();

      expect(tarjetas(fixture)).toHaveLength(17);
      expect(texto(fixture)).toContain('Vida submarina');
      expect(texto(fixture)).toContain('Alianzas para lograr los objetivos');
    });

    it('cada tarjeta abre su objetivo directamente', async () => {
      const fixture = await montar();

      tarjetas(fixture)[13].click();
      await fixture.whenStable();
      fixture.detectChanges();

      expect(texto(fixture)).toContain('14 de 17');
      expect(texto(fixture)).toContain('Restauración de manglar');
    });
  });

  it('no avanza solo: pase el tiempo que pase, sigue donde lo dejaron', async () => {
    const fixture = await montar();
    await interno(fixture).elegir(6);
    fixture.detectChanges();
    expect(texto(fixture)).toContain('6 de 17');

    vi.useFakeTimers();
    try {
      vi.advanceTimersByTime(60_000);
    } finally {
      vi.useRealTimers();
    }
    fixture.detectChanges();

    expect(texto(fixture)).toContain('6 de 17');
    expect(texto(fixture)).toContain('Agua limpia y saneamiento');
  });

  describe('teclado', () => {
    it('las flechas recorren los diecisiete y dan la vuelta', async () => {
      const fixture = await montar();
      const componente = interno(fixture);

      for (let salto = 0; salto < 16; salto += 1) {
        componente.alPulsarTecla(new KeyboardEvent('keydown', { key: 'ArrowRight' }));
        await fixture.whenStable();
      }
      fixture.detectChanges();
      expect(texto(fixture)).toContain('17 de 17');

      componente.alPulsarTecla(new KeyboardEvent('keydown', { key: 'ArrowRight' }));
      await fixture.whenStable();
      fixture.detectChanges();
      expect(texto(fixture)).toContain('1 de 17');

      componente.alPulsarTecla(new KeyboardEvent('keydown', { key: 'ArrowLeft' }));
      await fixture.whenStable();
      fixture.detectChanges();
      expect(texto(fixture)).toContain('17 de 17');
    });

    it('los dos controles del recorrido se anuncian por su nombre', async () => {
      const fixture = await montar();

      const pasos = Array.from(
        fixture.nativeElement.querySelectorAll('.paso') as NodeListOf<HTMLButtonElement>,
      ).map((boton) => boton.getAttribute('aria-label'));

      expect(pasos).toEqual(['Objetivo anterior', 'Objetivo siguiente']);
    });

    it('el cambio de panel se anuncia a quien no lo ve', async () => {
      const fixture = await montar();
      await interno(fixture).elegir(9);
      fixture.detectChanges();

      const vivo = fixture.nativeElement.querySelector('[aria-live="polite"]') as HTMLElement;
      expect(vivo.textContent).toContain('Objetivo 9 de 17');
    });
  });

  describe('orientación sobre el análisis de proyectos', () => {
    it('no promete que la IA decida por el autor', async () => {
      const fixture = await montar();
      const contenido = texto(fixture);

      expect(contenido).toContain('propone');
      expect(contenido).toContain('señalando el párrafo');
      expect(contenido).toContain('cuándo no está seguro');
      expect(contenido).toContain('No decide por ti');
    });

    it('avisa en los objetivos donde la clasificación automática acierta menos', async () => {
      const fixture = await montar();

      await interno(fixture).elegir(1);
      fixture.detectChanges();
      expect(texto(fixture)).toContain('aciertan menos');

      await interno(fixture).elegir(3);
      fixture.detectChanges();
      expect(texto(fixture)).not.toContain('aciertan menos');
    });

    it('sin sesión ofrece entrar y crear cuenta sin enlaces de tarifas', async () => {
      const fixture = await montar();
      const contenido = texto(fixture);

      expect(contenido).toContain('Entrar');
      expect(contenido).toContain('Crear cuenta');
      expect(contenido).not.toContain('Ver tarifas');
    });

    it('con sesión lleva directamente al panel de proyectos', async () => {
      autenticado = true;

      const fixture = await montar();

      expect(texto(fixture)).toContain('Ir a mis proyectos');
    });
  });

  it('la tinta de cada chapa se decide midiendo, no a ojo', async () => {
    const fixture = await montar();

    const chapas = Array.from(
      fixture.nativeElement.querySelectorAll('.chapa') as NodeListOf<HTMLElement>,
    );
    const amarillo = chapas.find((chapa) => chapa.style.background.includes('252, 195, 11'));
    expect(amarillo?.style.color).toBe('rgb(13, 27, 46)');
  });
});
