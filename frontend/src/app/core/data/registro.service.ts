import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { environment } from '../../../environments/environment';
import { RegistroAutor } from '../models/modelos';

/**
 * Alta pública de autores (UC-01).
 *
 * <p>El endpoint todavía no existe en el backend: el bloque 1.D lo dejó
 * pendiente junto con el sitio donde guardar el consentimiento de tratamiento
 * de datos. La pantalla se construye contra este contrato y muestra el error
 * real que devuelva el servidor; no se simulan respuestas.
 */
@Injectable({ providedIn: 'root' })
export class RegistroService {
  private readonly http = inject(HttpClient);

  registrar(datos: RegistroAutor): Promise<void> {
    const cuerpo: Record<string, unknown> = {
      nombre: datos.nombre.trim(),
      email: datos.correo.trim(),
      password: datos.contrasena,
      rol: datos.rol.toUpperCase(),
      institucion: datos.institucion.trim(),
      programa: datos.programa.trim(),
      municipioId: datos.municipioId,
      aceptaTerminos: datos.aceptaTerminos,
      autorizaTratamiento: datos.autorizaTratamiento,
    };
    if (datos.tutorId) {
      cuerpo['tutorId'] = datos.tutorId;
    }
    return firstValueFrom(this.http.post<void>(`${environment.apiUrl}/auth/registro`, cuerpo));
  }
}
