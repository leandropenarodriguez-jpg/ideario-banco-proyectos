import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { mensajeDeError } from '../../../core/data/api';
import { RepositorioPublicoService } from '../../../core/data/repositorio-publico.service';
import { AdjuntoPublico, FichaPublica } from '../../../core/models/modelos';
import { EstadoError } from '../../../shared/ui/estado-error/estado-error';
import { Icono } from '../../../shared/ui/icono/icono';
import { ProyectoAutoria } from '../../../shared/ui/proyecto-autoria/proyecto-autoria';
import { Skeleton } from '../../../shared/ui/skeleton/skeleton';
import { CabeceraPublica } from '../cabecera/cabecera-publica';

type EstadoPantalla = 'cargando' | 'error' | 'datos';

/** Ficha pública de un proyecto, identificada por su código (RF-023). */
@Component({
  selector: 'app-proyecto-publico',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, RouterLink, CabeceraPublica, Icono, Skeleton, EstadoError, ProyectoAutoria],
  templateUrl: './proyecto-publico.html',
  styleUrl: './proyecto-publico.scss',
})
export class ProyectoPublico {
  private readonly servicio = inject(RepositorioPublicoService);
  private readonly ruta = inject(ActivatedRoute);
  private readonly sanitizador = inject(DomSanitizer);
  private readonly destruccion = inject(DestroyRef);

  /** La ficha pública también puede abrirse como parte del catálogo autenticado. */
  protected readonly dentroDeProyectos = this.ruta.snapshot.data['dentroDeProyectos'] === true;
  /**
   * A dónde vuelve. Lo dice la ruta cuando lo sabe, porque cada panel tiene su
   * propia sección: el del autor vuelve a su repositorio y el del administrador
   * al catálogo. Sin ese dato se conserva el destino de siempre.
   */
  protected readonly rutaVolver =
    (this.ruta.snapshot.data['volverA'] as string | undefined) ??
    (this.dentroDeProyectos ? '/admin/proyectos' : '/repositorio');

  protected readonly etiquetaVolver =
    (this.ruta.snapshot.data['etiquetaVolver'] as string | undefined) ??
    (this.dentroDeProyectos ? 'Volver a proyectos' : 'Volver al repositorio');

  protected readonly rutaMapa =
    (this.ruta.snapshot.data['rutaMapa'] as string | undefined) ??
    (this.dentroDeProyectos ? '/admin/mapa' : '/mapa');

  protected readonly estado = signal<EstadoPantalla>('cargando');
  protected readonly mensajeError = signal('');
  protected readonly ficha = signal<FichaPublica | null>(null);
  protected readonly descargando = signal<string | null>(null);
  protected readonly vistaPreviaId = signal<string | null>(null);
  protected readonly vistaPreviaUrl = signal<SafeResourceUrl | null>(null);
  protected readonly cargandoVistaPrevia = signal<string | null>(null);
  protected readonly citaCopiada = signal(false);
  protected readonly mostrarConstancia = signal(false);
  private urlVistaPrevia: string | null = null;

  constructor() {
    this.destruccion.onDestroy(() => this.liberarVistaPrevia());
    void this.cargar();
  }

  protected async cargar(): Promise<void> {
    this.cerrarVistaPrevia();
    this.estado.set('cargando');
    const codigo = this.ruta.snapshot.paramMap.get('codigo');
    if (!codigo) {
      this.mensajeError.set('La dirección no indica ningún proyecto.');
      this.estado.set('error');
      return;
    }
    try {
      this.ficha.set(await this.servicio.porCodigo(codigo));
      this.estado.set('datos');
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.estado.set('error');
    }
  }

  protected async descargar(adjunto: AdjuntoPublico): Promise<void> {
    this.descargando.set(adjunto.id);
    try {
      await this.servicio.descargar(adjunto.id, adjunto.nombre);
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
    } finally {
      this.descargando.set(null);
    }
  }

  protected esPrevisualizable(adjunto: AdjuntoPublico): boolean {
    const extension = adjunto.nombre.split('.').pop()?.toLowerCase() ?? '';
    return ['pdf', 'png', 'jpg', 'jpeg', 'webp', 'gif'].includes(extension);
  }

  protected async alternarVistaPrevia(adjunto: AdjuntoPublico): Promise<void> {
    if (this.vistaPreviaId() === adjunto.id) {
      this.cerrarVistaPrevia();
      return;
    }

    this.liberarVistaPrevia();
    this.vistaPreviaId.set(adjunto.id);
    this.cargandoVistaPrevia.set(adjunto.id);
    try {
      const contenido = await this.servicio.contenido(adjunto.id);
      const url = URL.createObjectURL(contenido);
      this.urlVistaPrevia = url;
      this.vistaPreviaUrl.set(this.sanitizador.bypassSecurityTrustResourceUrl(url));
    } catch (error) {
      this.mensajeError.set(mensajeDeError(error));
      this.cerrarVistaPrevia();
    } finally {
      this.cargandoVistaPrevia.set(null);
    }
  }

  protected cerrarVistaPrevia(): void {
    this.liberarVistaPrevia();
    this.cargandoVistaPrevia.set(null);
  }

  private liberarVistaPrevia(): void {
    if (this.urlVistaPrevia) {
      URL.revokeObjectURL(this.urlVistaPrevia);
      this.urlVistaPrevia = null;
    }
    this.vistaPreviaId.set(null);
    this.vistaPreviaUrl.set(null);
  }

  protected territorio(ficha: FichaPublica): string {
    const partes = [ficha.comunidad, ficha.municipio, ficha.departamento].filter(Boolean);
    return partes.length ? partes.join(', ') : 'Sin territorio indicado';
  }

  protected procedencia(ficha: FichaPublica): string {
    const partes = [ficha.facultad, ficha.universidad].filter(Boolean);
    return partes.join(' · ');
  }

  protected equipoCompleto(ficha: FichaPublica): string {
    const vistos = new Set<string>();
    const integrantes: string[] = [];
    const agregar = (valor: string | null | undefined) => {
      if (!valor) {
        return;
      }
      for (const parte of valor.split(/[,;\n]+/)) {
        const limpio = parte.trim();
        if (!limpio) {
          continue;
        }
        const clave = limpio.toLocaleLowerCase('es-CO');
        if (!vistos.has(clave)) {
          vistos.add(clave);
          integrantes.push(limpio);
        }
      }
    };
    agregar(ficha.autor);
    agregar(ficha.coautores);
    return integrantes.length ? integrantes.join(', ') : 'Autor institucional';
  }

  protected citaApa(ficha: FichaPublica): string {
    const autores = this.equipoCompleto(ficha);
    const anio = ficha.ano ?? new Date().getFullYear();
    const institucion = ficha.universidad || 'Universidad del Magdalena';
    return `${autores} (${anio}). ${ficha.titulo} [${ficha.codigo}]. Banco de Proyectos Ideario, ${institucion}.`;
  }

  protected copiarCita(ficha: FichaPublica): void {
    const texto = this.citaApa(ficha);
    if (typeof navigator !== 'undefined' && navigator.clipboard?.writeText) {
      void navigator.clipboard.writeText(texto).catch(() => {});
    }
    this.citaCopiada.set(true);
    setTimeout(() => this.citaCopiada.set(false), 2000);
  }

  protected alternarConstancia(): void {
    this.mostrarConstancia.update((v) => !v);
  }

  protected imprimirConstancia(): void {
    if (typeof window !== 'undefined' && typeof window.print === 'function') {
      window.print();
    }
  }

  protected peso(bytes: number): string {
    return bytes < 1024 * 1024
      ? `${Math.max(1, Math.round(bytes / 1024))} kB`
      : `${(bytes / 1024 / 1024).toFixed(1)} MB`;
  }

  protected plural(cantidad: number, singular: string, plural: string): string {
    return `${cantidad} ${cantidad === 1 ? singular : plural}`;
  }
}
