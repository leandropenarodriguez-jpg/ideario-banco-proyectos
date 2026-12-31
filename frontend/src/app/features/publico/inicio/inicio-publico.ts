import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { RepositorioPublicoService } from '../../../core/data/repositorio-publico.service';
import { ProyectoPublico } from '../../../core/models/modelos';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { Icono } from '../../../shared/ui/icono/icono';
import { Marca } from '../../../shared/ui/marca/marca';
import { ProyectoAutoria } from '../../../shared/ui/proyecto-autoria/proyecto-autoria';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';
import { CabeceraPublica } from '../cabecera/cabecera-publica';
import { MapaPortada } from './mapa-portada';

type EstadoInicio = 'cargando' | 'datos' | 'error';

/** Portada pública: puerta editorial al banco y mapa territorial del Caribe. */
@Component({
  selector: 'app-inicio-publico',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    FormsModule,
    RouterLink,
    Icono,
    Marca,
    CabeceraPublica,
    MapaPortada,
    ProyectoAutoria,
    Skeleton,
    EstadoError,
  ],
  templateUrl: './inicio-publico.html',
  styleUrl: './inicio-publico.scss',
})
export class InicioPublico {
  private readonly repositorio = inject(RepositorioPublicoService);
  private readonly router = inject(Router);

  protected texto = '';
  protected readonly estado = signal<EstadoInicio>('cargando');
  protected readonly proyectos = signal<ProyectoPublico[]>([]);
  protected readonly totalPublicados = signal<number | null>(null);

  /** Accesos directos a búsquedas frecuentes del Caribe para evitar páginas en blanco. */
  protected readonly sugerencias = [
    'Agua',
    'Energía',
    'Educación',
    'Magdalena',
    'Santa Marta',
    'Ciénaga',
  ] as const;

  protected readonly departamentosCaribe = [
    'Atlántico',
    'Bolívar',
    'Cesar',
    'Córdoba',
    'La Guajira',
    'Magdalena',
    'San Andrés y Providencia',
    'Sucre',
  ] as const;

  constructor() {
    void this.cargarDestacados();
  }

  protected async cargarDestacados(): Promise<void> {
    this.estado.set('cargando');
    try {
      const resultado = await this.repositorio.listar({ orden: 'recientes' }, 0, 3);
      this.proyectos.set(resultado.proyectos);
      this.totalPublicados.set(resultado.total);
      this.estado.set('datos');
    } catch {
      this.estado.set('error');
    }
  }

  protected buscar(): void {
    const texto = this.texto.trim();
    void this.router.navigate(['/repositorio'], {
      queryParams: texto ? { texto } : {},
    });
  }

  protected buscarTema(termino: string): void {
    void this.router.navigate(['/repositorio'], {
      queryParams: { texto: termino },
    });
  }

  protected territorio(proyecto: ProyectoPublico): string {
    return [proyecto.municipio, proyecto.departamento].filter(Boolean).join(', ');
  }
}
