import { ChangeDetectionStrategy, Component, inject } from '@angular/core';

import { SesionService } from '../../core/auth/sesion.service';
import { ETIQUETA_ROL } from '../../core/models/modelos';
import { Avatar } from '../../shared/ui/avatar/avatar';

/** Vista de la identidad autenticada; no expone datos de otras cuentas. */
@Component({
  selector: 'app-perfil',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Avatar],
  templateUrl: './perfil.html',
  styleUrl: './perfil.scss',
})
export class Perfil {
  private readonly sesion = inject(SesionService);

  protected readonly usuario = this.sesion.usuario;
  protected readonly etiquetaRol = ETIQUETA_ROL;
}
