import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { AutenticacionService } from '../../core/auth/autenticacion.service';
import { SesionService } from '../../core/auth/sesion.service';
import { mensajeDeError } from '../../core/data/api';
import { Icono } from '../../shared/ui/icono/icono';
import { Marca } from '../../shared/ui/marca/marca';

@Component({
  selector: 'app-acceso',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, RouterLink, Icono, Marca],
  templateUrl: './acceso.html',
  styleUrl: './acceso.scss',
})
export class Acceso {
  private readonly autenticacion = inject(AutenticacionService);
  private readonly sesion = inject(SesionService);
  private readonly router = inject(Router);

  protected correo = '';
  protected contrasena = '';

  protected readonly contrasenaVisible = signal(false);
  protected readonly ayudaRecuperacion = signal(false);
  protected readonly enviando = signal(false);
  protected readonly error = signal('');

  protected async enviar(): Promise<void> {
    if (this.enviando()) {
      return;
    }
    this.enviando.set(true);
    this.error.set('');
    try {
      await this.autenticacion.acceder(this.correo.trim(), this.contrasena);
      // Cada rol aterriza en su lugar de trabajo. Es una comodidad de
      // navegación: quien autoriza cada petición sigue siendo el backend.
      const rol = this.sesion.usuario()?.rol;
      const destino =
        rol === 'administrador'
          ? '/admin/panel'
          : rol === 'profesor'
            ? '/autor/estudiantes'
            : '/autor/panel';
      await this.router.navigate([destino]);
    } catch (error) {
      this.error.set(mensajeDeError(error));
    } finally {
      this.enviando.set(false);
    }
  }
}
