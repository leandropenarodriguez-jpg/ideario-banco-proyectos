import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';

import { ValidacionService } from '../../../core/data/validacion.service';
import { ObservacionProyecto, PasoHistorial } from '../../../core/models/modelos';
import { ObservacionesDelProyecto } from './observaciones-del-proyecto';

const OBS_VIEJA: ObservacionProyecto = {
  id: '1',
  autor: 'Adriana Castro',
  contenido: 'Falta precisar la metodología de muestreo.',
  fecha: '2026-08-05T10:00:00Z',
};

const OBS_RECIENTE: ObservacionProyecto = {
  id: '2',
  autor: 'Adriana Castro',
  contenido: 'Amplía el presupuesto y adjunta el aval de la facultad.',
  fecha: '2026-08-10T15:30:00Z',
};

const HISTORIAL: PasoHistorial[] = [
  {
    estadoAnterior: 'en_revision',
    estadoNuevo: 'devuelto',
    autor: 'Adriana Castro',
    automatica: false,
    autorrevision: false,
    fecha: '2026-08-10T15:30:00Z',
  },
];

describe('ObservacionesDelProyecto', () => {
  const observaciones = vi.fn();
  const historial = vi.fn();

  beforeEach(() => {
    observaciones.mockReset();
    historial.mockReset();
    TestBed.configureTestingModule({
      providers: [{ provide: ValidacionService, useValue: { observaciones, historial } }],
    });
  });

  it('oculta el panel en un borrador sin observaciones y lo muestra cuando el docente deja seguimiento', async () => {
    observaciones.mockResolvedValueOnce([]);
    const fixture = TestBed.createComponent(ObservacionesDelProyecto);
    fixture.componentRef.setInput('proyectoId', '15');
    fixture.componentRef.setInput('estado', 'borrador');
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(observaciones).toHaveBeenCalledWith('15');
    expect(fixture.nativeElement.querySelector('.panel-obs')).toBeNull();

    observaciones.mockResolvedValueOnce([OBS_RECIENTE]);
    fixture.componentRef.setInput('proyectoId', '16');
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.panel-obs')).not.toBeNull();
    expect(fixture.nativeElement.textContent).toContain(OBS_RECIENTE.contenido);
  });

  it('en un proyecto devuelto destaca la última observación y permite desplegar anteriores', async () => {
    observaciones.mockResolvedValue([OBS_VIEJA, OBS_RECIENTE]);

    const fixture = TestBed.createComponent(ObservacionesDelProyecto);
    fixture.componentRef.setInput('proyectoId', '15');
    fixture.componentRef.setInput('estado', 'devuelto');
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const texto = fixture.nativeElement.textContent as string;
    expect(texto).toContain('Devuelto para ajustes');
    expect(texto).toContain(OBS_RECIENTE.contenido);
    expect(texto).not.toContain(OBS_VIEJA.contenido);

    const botonAnteriores = fixture.nativeElement.querySelector(
      '.obs-anteriores__toggle',
    ) as HTMLButtonElement;
    botonAnteriores.click();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain(OBS_VIEJA.contenido);
  });

  it('carga el historial bajo demanda al abrir la sección y permite reintentar ante error', async () => {
    observaciones.mockRejectedValueOnce(new Error('Sin red'));
    observaciones.mockResolvedValueOnce([OBS_RECIENTE]);
    historial.mockResolvedValue(HISTORIAL);

    const fixture = TestBed.createComponent(ObservacionesDelProyecto);
    fixture.componentRef.setInput('proyectoId', '15');
    fixture.componentRef.setInput('estado', 'devuelto');
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('No se pudieron cargar las observaciones');
    (fixture.nativeElement.querySelector('.panel-obs__error button') as HTMLButtonElement).click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain(OBS_RECIENTE.contenido);
    expect(historial).not.toHaveBeenCalled();

    const btnHistorial = Array.from(
      fixture.nativeElement.querySelectorAll('button') as NodeListOf<HTMLButtonElement>,
    ).find((b) => b.textContent?.includes('Ver historial'));
    btnHistorial?.click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(historial).toHaveBeenCalledWith('15');
    expect(fixture.nativeElement.textContent).toContain('Historial de estados');
    expect(fixture.nativeElement.textContent).toContain('Adriana Castro');
  });
});
