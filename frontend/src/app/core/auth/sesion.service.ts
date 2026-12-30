import { Injectable, computed, signal } from '@angular/core';

import { Rol } from '../models/modelos';

/** Identidad del usuario autenticado, tal como la devuelve el backend. */
export interface UsuarioSesion {
  readonly id: string;
  readonly nombre: string;
  readonly correo: string;
  readonly rol: Rol;
  /**
   * Marca de propietario del software.
   *
   * **Decide qué se dibuja y jamás qué se permite.** Quien autoriza es el
   * backend, que la comprueba por identidad contra la fila del usuario en cada
   * operación. Alguien que cambie este valor en su navegador solo consigue ver
   * botones que le responderán 403.
   */
  readonly nivelSuperior: boolean;
  /** Docente a cargo elegido por el estudiante al registrarse, si aplica. */
  readonly tutorId?: string | number | null;
}

const CLAVE_TOKEN = 'ideario.token';
const CLAVE_REFRESCO = 'ideario.refresco';

/**
 * Custodia del token de acceso y de la identidad en curso.
 *
 * El token se guarda en `sessionStorage`, no en `localStorage`: muere al
 * cerrar la pestaña y no queda accesible desde otras del mismo origen. El rol
 * que aquí se conserva sirve solo para decidir qué se dibuja; **nunca** es un
 * control de acceso — el backend autoriza cada petición por su cuenta.
 */
@Injectable({ providedIn: 'root' })
export class SesionService {
  private readonly tokenActual = signal<string | null>(this.leerTokenGuardado());
  private readonly refrescoActual = signal<string | null>(
    sessionStorage.getItem(CLAVE_REFRESCO),
  );
  private readonly usuarioActual = signal<UsuarioSesion | null>(null);

  readonly usuario = this.usuarioActual.asReadonly();
  readonly autenticado = computed(() => this.tokenActual() !== null);

  /** Solo para decidir qué se dibuja; ver {@link UsuarioSesion.nivelSuperior}. */
  readonly esNivelSuperior = computed(() => this.usuarioActual()?.nivelSuperior === true);

  /**
   * Solo para decidir qué se dibuja y adónde se deja navegar. El rol viaja en
   * la sesión del navegador y por tanto es manipulable: quien autoriza es el
   * backend, que lo comprueba contra la fila del usuario en cada petición.
   */
  readonly esAdministrador = computed(() => this.usuarioActual()?.rol === 'administrador');
  readonly esProfesor = computed(() => this.usuarioActual()?.rol === 'profesor');
  readonly esEstudiante = computed(() => this.usuarioActual()?.rol === 'estudiante');

  token(): string | null {
    return this.tokenActual();
  }

  /**
   * El token de refresco. El de acceso dura quince minutos y sin este no había
   * forma de renovarlo: pasado ese cuarto de hora toda petición viajaba con un
   * token muerto y el backend respondía 401 **incluso en las rutas públicas**,
   * porque un `Bearer` inválido falla la autenticación antes de llegar al
   * permiso. En el mapa eso se veía como datos que desaparecen solos.
   */
  refresco(): string | null {
    return this.refrescoActual();
  }

  iniciar(token: string, usuario: UsuarioSesion, refresco?: string | null): void {
    sessionStorage.setItem(CLAVE_TOKEN, token);
    this.tokenActual.set(token);
    this.usuarioActual.set(usuario);
    this.guardarRefresco(refresco ?? null);
  }

  /** Sustituye el par tras renovar, sin tocar la identidad ya cargada. */
  renovar(token: string, refresco: string | null): void {
    sessionStorage.setItem(CLAVE_TOKEN, token);
    this.tokenActual.set(token);
    this.guardarRefresco(refresco);
  }

  /**
   * Repone la identidad al recargar la página.
   *
   * El token vive en `sessionStorage` y sobrevive a un F5, pero la identidad no:
   * sin esto, tras recargar hay sesión válida y `usuario()` nulo, y todo lo que
   * dependa del rol o de la marca —el sidebar, los guards— decide con la señal
   * a medio resolver.
   */
  restaurarIdentidad(usuario: UsuarioSesion): void {
    this.usuarioActual.set(usuario);
  }

  cerrar(): void {
    sessionStorage.removeItem(CLAVE_TOKEN);
    sessionStorage.removeItem(CLAVE_REFRESCO);
    this.tokenActual.set(null);
    this.refrescoActual.set(null);
    this.usuarioActual.set(null);
  }

  private guardarRefresco(refresco: string | null): void {
    if (refresco) {
      sessionStorage.setItem(CLAVE_REFRESCO, refresco);
    } else {
      sessionStorage.removeItem(CLAVE_REFRESCO);
    }
    this.refrescoActual.set(refresco);
  }

  private leerTokenGuardado(): string | null {
    return sessionStorage.getItem(CLAVE_TOKEN);
  }
}
