import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { environment } from '../../../environments/environment';
import {
  AnalisisProyecto,
  ConfiguracionDeAnalisis,
  ModoDeAnalisis,
  ResultadoDelAnalisis,
} from '../models/modelos';

/** Lo que devuelve el lanzamiento: el análisis encolado, todavía sin resultado. */
interface Lanzamiento {
  readonly id: string;
  readonly estado: string;
}

/**
 * Análisis por IA (bloque 2.A).
 *
 * <p>El lanzamiento responde **202** y no trae resultado: el análisis tarda
 * —extraer, trocear y llamar al modelo por bloque— y esperarlo en la petición
 * bloquearía un hilo del servidor durante un minuto. La pantalla consulta
 * después hasta que el estado sea terminal.
 *
 * <p>`resultado` y `resultadoOriginal` llegan como texto JSON y se interpretan
 * aquí, no en el componente: el contrato del backend es una columna `jsonb` y
 * quien sabe qué forma tiene es esta capa.
 */
@Injectable({ providedIn: 'root' })
export class AnalisisService {
  private readonly http = inject(HttpClient);

  /** @returns el identificador del análisis encolado */
  async lanzar(proyectoId: string): Promise<string> {
    const respuesta = await firstValueFrom(
      this.http.post<Lanzamiento>(`${environment.apiUrl}/proyectos/${proyectoId}/analisis`, {}),
    );
    return respuesta.id;
  }

  /** 404 si el proyecto no tiene ningún análisis todavía. */
  vigente(proyectoId: string): Promise<AnalisisProyecto> {
    return firstValueFrom(
      this.http.get<AnalisisProyecto>(`${environment.apiUrl}/proyectos/${proyectoId}/analisis`),
    );
  }

  /** La edición se guarda junto al original, que queda recuperable. */
  editar(analisisId: string, resultado: ResultadoDelAnalisis): Promise<AnalisisProyecto> {
    return firstValueFrom(
      this.http.put<AnalisisProyecto>(
        `${environment.apiUrl}/analisis/${analisisId}/edicion`,
        JSON.stringify(resultado),
        { headers: { 'Content-Type': 'application/json' } },
      ),
    );
  }

  configuracion(): Promise<ConfiguracionDeAnalisis> {
    return firstValueFrom(
      this.http.get<ConfiguracionDeAnalisis>(`${environment.apiUrl}/configuracion/analisis`),
    );
  }

  /**
   * Cambiar el modo exige nivel superior **y** confirmar la contraseña: entregar
   * decisiones a una máquina no puede quedar a un clic de una sesión abierta y
   * desatendida. La contraseña se pide aquí y no se guarda en ningún sitio.
   */
  cambiarModo(modo: ModoDeAnalisis, password: string): Promise<ConfiguracionDeAnalisis> {
    return firstValueFrom(
      this.http.put<ConfiguracionDeAnalisis>(`${environment.apiUrl}/configuracion/analisis`, {
        modo,
        password,
      }),
    );
  }

  /**
   * La rúbrica guardada, ya interpretada. Devuelve nulo si el análisis no tiene
   * resultado —pendiente, en proceso o fallido— o si lo guardado no encaja: eso
   * último sería un fallo nuestro, y es mejor mostrar «no hay análisis» que
   * reventar la ficha entera del proyecto.
   */
  rubricaDe(analisis: AnalisisProyecto | null): ResultadoDelAnalisis | null {
    return this.interpretar(analisis?.resultado);
  }

  /**
   * Lo que dijo la máquina, sin la edición encima. Es lo que permite comparar,
   * que es la única razón por la que se guardan los dos.
   */
  rubricaOriginalDe(analisis: AnalisisProyecto | null): ResultadoDelAnalisis | null {
    return this.interpretar(analisis?.resultadoOriginal);
  }

  private interpretar(json: string | null | undefined): ResultadoDelAnalisis | null {
    if (!json) {
      return null;
    }
    try {
      return JSON.parse(json) as ResultadoDelAnalisis;
    } catch {
      return null;
    }
  }
}
