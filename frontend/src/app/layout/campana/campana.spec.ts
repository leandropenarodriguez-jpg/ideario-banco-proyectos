import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { SesionService } from '../../core/auth/sesion.service';
import { NotificacionesService } from '../../core/data/notificaciones.service';
import { Notificacion } from '../../core/models/modelos';
import { Campana } from './campana';

interface CampanaInterna {
  abrir(aviso: Notificacion): Promise<void>;
}

const aviso = (parcial: Partial<Notificacion>): Notificacion => ({
  id: '1',
  tipo: 'proyecto_devuelto',
  proyectoId: '42',
  codigoProyecto: 'PRY-2026-0042',
  tituloProyecto: 'Proyecto de prueba',
  cuentaId: null,
  nombreCuenta: null,
  leida: true,
  fecha: '2026-08-20T10:00:00Z',
  ...parcial,
});

describe('Campana · navegación por rol', () => {
  let esAdministrador: ReturnType<typeof signal<boolean>>;
  let esProfesor: ReturnType<typeof signal<boolean>>;
  let navegar: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    esAdministrador = signal(false);
    esProfesor = signal(false);
    navegar = vi.fn().mockResolvedValue(true);

    TestBed.configureTestingModule({
      providers: [
        { provide: SesionService, useValue: { esAdministrador, esProfesor } },
        {
          provide: NotificacionesService,
          useValue: {
            noLeidas: signal(0),
            refrescarConteo: vi.fn().mockResolvedValue(undefined),
            listar: vi.fn().mockResolvedValue([]),
            marcarLeida: vi.fn().mockResolvedValue(undefined),
            eliminar: vi.fn().mockResolvedValue(undefined),
            eliminarTodas: vi.fn().mockResolvedValue(undefined),
            marcarTodasLeidas: vi.fn().mockResolvedValue(undefined),
          },
        },
        { provide: Router, useValue: { navigate: navegar } },
      ],
    });
  });

  const crear = (): CampanaInterna =>
    TestBed.createComponent(Campana).componentInstance as unknown as CampanaInterna;

  it('lleva a un autor a la pantalla de edición de su proyecto, no al área admin', async () => {
    esAdministrador.set(false);
    esProfesor.set(false);
    const campana = crear();

    await campana.abrir(aviso({ tipo: 'proyecto_devuelto', proyectoId: '42' }));

    expect(navegar).toHaveBeenCalledWith(['/autor/proyectos', '42', 'editar']);
  });

  it('lleva a un profesor a su revisión docente cuando entra un proyecto de estudiante a bandeja', async () => {
    esAdministrador.set(false);
    esProfesor.set(true);
    const campana = crear();

    await campana.abrir(aviso({ tipo: 'proyecto_en_bandeja', proyectoId: '77' }));
    await campana.abrir(aviso({ tipo: 'proyecto_en_bandeja', proyectoId: null }));

    expect(navegar).toHaveBeenNthCalledWith(1, ['/autor/validacion', '77']);
    expect(navegar).toHaveBeenNthCalledWith(2, ['/autor/validacion']);
  });

  it('lleva a un administrador al detalle administrativo del proyecto', async () => {
    esAdministrador.set(true);
    esProfesor.set(false);
    const campana = crear();

    await campana.abrir(aviso({ tipo: 'decision_reversible', proyectoId: '99' }));

    expect(navegar).toHaveBeenCalledWith(['/admin/proyectos', '99']);
  });

  it('lleva los avisos de bandeja y cuentas a sus pantallas de gestión', async () => {
    esAdministrador.set(true);
    esProfesor.set(false);
    const campana = crear();

    await campana.abrir(aviso({ tipo: 'proyecto_en_bandeja', proyectoId: '10' }));
    await campana.abrir(aviso({ tipo: 'espera_excesiva', proyectoId: '11' }));
    await campana.abrir(aviso({ tipo: 'cuenta_por_aprobar', proyectoId: null }));

    expect(navegar).toHaveBeenNthCalledWith(1, ['/admin/validacion']);
    expect(navegar).toHaveBeenNthCalledWith(2, ['/admin/validacion']);
    expect(navegar).toHaveBeenNthCalledWith(3, ['/admin/cuentas']);
  });
});
