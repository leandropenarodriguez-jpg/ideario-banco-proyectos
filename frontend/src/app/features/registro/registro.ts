import { DOCUMENT } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { mensajeDeError } from '../../core/data/api';
import { RegistroService } from '../../core/data/registro.service';
import { TaxonomiaService } from '../../core/data/taxonomia.service';
import { TutoresService } from '../../core/data/tutores.service';
import { MunicipioCatalogo, TipoAutor, TutorDisponible } from '../../core/models/modelos';
import { Icono } from '../../shared/ui/icono/icono';
import { Marca } from '../../shared/ui/marca/marca';
import { buscarMunicipios } from './busqueda-municipios';
import { evaluarContrasena } from './fuerza-contrasena';

const INSTITUCION_UNIMAGDALENA = 'Universidad del Magdalena';

/**
 * Alta pública de autores (UC-01).
 *
 * <p>Hermana de la pantalla de acceso: misma tarjeta, misma marca, misma
 * jerarquía. El rol administrador no aparece de ninguna forma —tampoco oculto—
 * porque el backend lo rechaza (RN-002) y ofrecerlo insinuaría que existe.
 */
@Component({
  selector: 'app-registro',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, RouterLink, Icono, Marca],
  templateUrl: './registro.html',
  styleUrl: './registro.scss',
})
export class Registro {
  private readonly registroService = inject(RegistroService);
  private readonly taxonomia = inject(TaxonomiaService);
  private readonly tutoresService = inject(TutoresService, { optional: true });
  private readonly router = inject(Router);
  private readonly documento = inject(DOCUMENT);

  protected nombre = '';
  protected correo = '';
  protected institucion = INSTITUCION_UNIMAGDALENA;
  protected programa = '';
  protected municipioId = '';
  protected readonly tutorId = signal('');

  protected readonly rol = signal<TipoAutor>('estudiante');
  protected readonly contrasena = signal('');
  protected readonly confirmacion = signal('');
  protected readonly contrasenaVisible = signal(false);
  protected readonly confirmacionVisible = signal(false);
  /**
   * El navegador deshabilita «Copiar» en los campos `type="password"` y la
   * página no puede cambiarlo. Sin este botón, la única forma de llevarse la
   * contraseña es revelarla en pantalla, que es justo lo que no conviene si
   * hay alguien al lado.
   */
  protected readonly contrasenaCopiada = signal(false);
  protected readonly aceptaTerminos = signal(false);
  protected readonly autorizaTratamiento = signal(false);

  protected readonly municipios = signal<MunicipioCatalogo[]>([]);
  protected readonly tutores = signal<TutorDisponible[]>([]);
  protected readonly cargandoTutores = signal(true);
  protected readonly errorTutores = signal(false);
  protected readonly consultaMunicipio = signal('');
  protected readonly listaMunicipiosAbierta = signal(false);
  protected readonly indiceMunicipioActivo = signal(-1);
  protected readonly cargandoMunicipios = signal(true);
  protected readonly errorMunicipios = signal(false);
  protected readonly enviando = signal(false);
  protected readonly error = signal('');
  /** Se distingue del error genérico para poder ofrecer ir a iniciar sesión. */
  protected readonly correoDuplicado = signal(false);
  protected readonly registrado = signal(false);

  protected readonly fuerza = computed(() => evaluarContrasena(this.contrasena()));

  protected readonly coincideConfirmacion = computed(
    () => this.confirmacion().length === 0 || this.confirmacion() === this.contrasena(),
  );

  protected readonly municipiosFiltrados = computed(() =>
    buscarMunicipios(this.municipios(), this.consultaMunicipio()),
  );

  protected readonly requiereDocente = computed(
    () => this.rol() === 'estudiante' && this.tutores().length > 0,
  );

  protected readonly puedeEnviar = computed(
    () =>
      this.fuerza().nivel === 'fuerte' &&
      this.contrasena() === this.confirmacion() &&
      this.aceptaTerminos() &&
      this.autorizaTratamiento() &&
      (!this.requiereDocente() || this.tutorId().trim().length > 0) &&
      !this.enviando(),
  );

  protected faltantesRegistro(): string[] {
    const faltan: string[] = [];
    if (!this.nombre.trim()) {
      faltan.push('nombre completo');
    }
    if (!this.correo.trim()) {
      faltan.push('correo institucional');
    }
    if (this.fuerza().nivel !== 'fuerte') {
      faltan.push('contraseña con los 4 requisitos');
    } else if (this.contrasena() !== this.confirmacion()) {
      faltan.push('confirmar la misma contraseña');
    }
    if (!this.programa.trim()) {
      faltan.push('programa académico');
    }
    if (this.requiereDocente() && !this.tutorId().trim()) {
      faltan.push('docente a cargo');
    }
    if (!this.municipioId) {
      faltan.push('municipio (selecciónalo de la lista)');
    }
    if (!this.aceptaTerminos() || !this.autorizaTratamiento()) {
      faltan.push('aceptar términos y autorización de datos');
    }
    return faltan;
  }

  constructor() {
    void this.cargarMunicipios();
    void this.cargarTutores();
  }

  protected elegirRol(nuevo: TipoAutor): void {
    this.rol.set(nuevo);
    if (nuevo !== 'estudiante') {
      this.tutorId.set('');
    }
  }

  private async cargarTutores(): Promise<void> {
    if (!this.tutoresService) {
      this.tutores.set([]);
      this.cargandoTutores.set(false);
      return;
    }
    try {
      const lista = await this.tutoresService.listar();
      this.tutores.set(
        lista.map((tutor) => ({
          ...tutor,
          id: String(tutor.id),
        })),
      );
      this.errorTutores.set(false);
    } catch {
      this.tutores.set([]);
      this.errorTutores.set(true);
    } finally {
      this.cargandoTutores.set(false);
    }
  }

  private async cargarMunicipios(): Promise<void> {
    try {
      this.municipios.set(await this.taxonomia.obtenerMunicipios());
    } catch {
      // El municipio no bloquea el alta: se deja el desplegable vacío y el
      // resto del formulario sigue siendo usable.
      this.municipios.set([]);
      this.errorMunicipios.set(true);
    } finally {
      this.cargandoMunicipios.set(false);
    }
  }

  protected actualizarConsultaMunicipio(consulta: string): void {
    this.consultaMunicipio.set(consulta);
    const limpio = consulta.trim().toLocaleLowerCase('es-CO');
    const exacto = limpio
      ? this.municipios().find((m) => m.nombre.trim().toLocaleLowerCase('es-CO') === limpio)
      : undefined;
    if (exacto) {
      this.municipioId = exacto.id;
    } else {
      const seleccionado = this.municipios().find((municipio) => municipio.id === this.municipioId);
      if (seleccionado?.nombre !== consulta) {
        this.municipioId = '';
      }
    }
    this.listaMunicipiosAbierta.set(true);
    this.indiceMunicipioActivo.set(this.municipiosFiltrados().length > 0 ? 0 : -1);
    queueMicrotask(() => this.reiniciarDesplazamientoMunicipios());
  }

  protected abrirListaMunicipios(): void {
    this.listaMunicipiosAbierta.set(true);
    const opciones = this.municipiosFiltrados();
    const indiceSeleccionado = opciones.findIndex((municipio) => municipio.id === this.municipioId);
    this.indiceMunicipioActivo.set(
      indiceSeleccionado >= 0 ? indiceSeleccionado : opciones.length ? 0 : -1,
    );
  }

  protected manejarTecladoMunicipio(evento: KeyboardEvent): void {
    const opciones = this.municipiosFiltrados();
    if (evento.key === 'Escape') {
      this.listaMunicipiosAbierta.set(false);
      this.indiceMunicipioActivo.set(-1);
      return;
    }
    if (evento.key === 'Enter' && this.listaMunicipiosAbierta()) {
      const opcion = opciones[this.indiceMunicipioActivo()];
      if (opcion) {
        evento.preventDefault();
        this.seleccionarMunicipio(opcion);
      }
      return;
    }
    if (evento.key !== 'ArrowDown' && evento.key !== 'ArrowUp') {
      return;
    }

    evento.preventDefault();
    this.listaMunicipiosAbierta.set(true);
    if (!opciones.length) {
      this.indiceMunicipioActivo.set(-1);
      return;
    }
    const desplazamiento = evento.key === 'ArrowDown' ? 1 : -1;
    const siguiente =
      (this.indiceMunicipioActivo() + desplazamiento + opciones.length) % opciones.length;
    this.indiceMunicipioActivo.set(siguiente);
    queueMicrotask(() => this.mostrarMunicipioActivo(opciones[siguiente]));
  }

  protected seleccionarMunicipio(municipio: MunicipioCatalogo): void {
    this.municipioId = municipio.id;
    this.consultaMunicipio.set(municipio.nombre);
    this.listaMunicipiosAbierta.set(false);
    this.indiceMunicipioActivo.set(-1);
  }

  private reiniciarDesplazamientoMunicipios(): void {
    this.documento.getElementById('lista-municipios')?.scrollTo({ top: 0 });
  }

  private mostrarMunicipioActivo(municipio: MunicipioCatalogo): void {
    this.documento
      .getElementById(`municipio-opcion-${municipio.id}`)
      ?.scrollIntoView({ block: 'nearest' });
  }

  protected cerrarListaMunicipios(evento: FocusEvent): void {
    const contenedor = evento.currentTarget as HTMLElement;
    const siguienteFoco = evento.relatedTarget as Node | null;
    if (siguienteFoco && contenedor.contains(siguienteFoco)) {
      return;
    }
    this.listaMunicipiosAbierta.set(false);
    this.indiceMunicipioActivo.set(-1);
  }

  protected async enviar(): Promise<void> {
    if (!this.puedeEnviar()) {
      return;
    }
    this.enviando.set(true);
    this.error.set('');
    this.correoDuplicado.set(false);
    try {
      const tutorElegido = this.rol() === 'estudiante' && this.tutorId().trim()
        ? this.tutorId().trim()
        : undefined;
      await this.registroService.registrar({
        nombre: this.nombre,
        correo: this.correo,
        contrasena: this.contrasena(),
        rol: this.rol(),
        institucion: this.institucion || INSTITUCION_UNIMAGDALENA,
        programa: this.programa,
        municipioId: this.municipioId,
        aceptaTerminos: this.aceptaTerminos(),
        autorizaTratamiento: this.autorizaTratamiento(),
        ...(tutorElegido ? { tutorId: tutorElegido } : {}),
      });
      this.registrado.set(true);
    } catch (error) {
      if (error instanceof HttpErrorResponse && error.status === 409) {
        this.correoDuplicado.set(true);
      } else {
        this.error.set(mensajeDeError(error));
      }
    } finally {
      this.enviando.set(false);
    }
  }

  protected irAAcceso(): void {
    void this.router.navigate(['/acceso']);
  }

  /**
   * La confirmación se apaga sola a los tres segundos. No se usa un aviso
   * persistente porque copiar no cambia nada del formulario: enterarse de que
   * ocurrió es todo lo que hace falta, y un aviso que hay que cerrar a mano
   * estorbaría en mitad del registro.
   */
  protected async copiarContrasena(): Promise<void> {
    const valor = this.contrasena();
    if (!valor) {
      return;
    }
    try {
      await navigator.clipboard.writeText(valor);
      this.contrasenaCopiada.set(true);
      setTimeout(() => this.contrasenaCopiada.set(false), 3000);
    } catch {
      // El portapapeles se deniega si la pestaña no tiene el foco o si el
      // navegador no da permiso. Se revela la contraseña para que al menos
      // pueda copiarse a mano, en vez de dejar un botón que no hace nada.
      this.contrasenaVisible.set(true);
    }
  }
}
