import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { toSignal } from '@angular/core/rxjs-interop';
import {
  ActivatedRouteSnapshot,
  NavigationEnd,
  Router,
  RouterLink,
  RouterLinkActive,
  RouterOutlet,
} from '@angular/router';
import { filter, map } from 'rxjs';

import { AutenticacionService } from '../../core/auth/autenticacion.service';
import { SesionService } from '../../core/auth/sesion.service';
import { usarEscalaCompacta } from '../escala-compacta';
import { ETIQUETA_ROL } from '../../core/models/modelos';
import { Avatar } from '../../shared/ui/avatar/avatar';
import { Campana } from '../campana/campana';
import { Icono, NombreIcono } from '../../shared/ui/icono/icono';
import { Marca } from '../../shared/ui/marca/marca';

interface ItemNav {
  etiqueta: string;
  ruta: string;
  icono: NombreIcono;
}

interface GrupoNav {
  titulo: string;
  items: ItemNav[];
}

interface DatosRuta {
  kicker: string;
  titulo: string;
}

/**
 * Layout reutilizable del área autenticada: sidebar blanco con identidad y
 * navegación por rol, cabecera con título de ruta, buscador global y usuario,
 * y pie institucional. Las pantallas solo aportan su contenido.
 */
@Component({
  selector: 'app-shell',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    ReactiveFormsModule,
    Icono,
    Avatar,
    Campana,
    Marca,
  ],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
})
export class Shell {
  private readonly router = inject(Router);
  private readonly sesion = inject(SesionService);
  private readonly autenticacion = inject(AutenticacionService);

  private static readonly CLAVE_SIDEBAR_COMPACTA = 'ideario.sidebar.compacta';

  constructor() {
    usarEscalaCompacta();
  }

  protected readonly sidebarCompacta = signal(this.leerSidebarCompacta());
  protected readonly busqueda = new FormControl('', { nonNullable: true });

  protected readonly usuario = this.sesion.usuario;
  protected readonly etiquetaRol = computed(() => {
    const rol = this.sesion.usuario()?.rol;
    return rol ? ETIQUETA_ROL[rol] : '';
  });

  private static readonly NAV_ADMINISTRADOR: GrupoNav[] = [
    {
      titulo: 'Gestión',
      items: [
        { etiqueta: 'Panel de control', ruta: '/admin/panel', icono: 'panel' },
        { etiqueta: 'Validación', ruta: '/admin/validacion', icono: 'validacion' },
        { etiqueta: 'Proyectos', ruta: '/admin/proyectos', icono: 'proyectos' },
        { etiqueta: 'Categorías', ruta: '/admin/categorias', icono: 'categorias' },
      ],
    },
    // El repositorio público ya no es un elemento propio del administrador. Era
    // la única entrada del panel que **salía del panel**: llevaba a la web
    // pública, con su banner y sin la barra lateral, y volver exigía retroceder.
    // Ahora es una de las dos vistas de Proyectos —privada y pública— y se
    // alcanza con un interruptor, sin abandonar la sección.
    {
      titulo: 'Difusión',
      items: [{ etiqueta: 'Mapa territorial', ruta: '/admin/mapa', icono: 'mapa' }],
    },
    {
      titulo: 'Administración',
      items: [{ etiqueta: 'Taxonomía', ruta: '/admin/taxonomia', icono: 'taxonomia' }],
    },
  ];

  /** «Cuentas» solo aparece con la marca; el backend lo exige igualmente. */
  private static readonly ITEM_CUENTAS: ItemNav = {
    etiqueta: 'Cuentas',
    ruta: '/admin/cuentas',
    icono: 'usuarios',
  };

  private static readonly NAV_ESTUDIANTE: GrupoNav[] = [
    {
      titulo: 'Mi trabajo',
      items: [
        { etiqueta: 'Mis proyectos', ruta: '/autor/panel', icono: 'proyectos' },
        { etiqueta: 'Nuevo proyecto', ruta: '/autor/proyectos/nuevo', icono: 'mas' },
      ],
    },
    // Dentro del panel, no fuera: apuntaba a la web pública y sacaba de la
    // plataforma con su banner, como si no hubiera sesión. Se consulta igual que
    // «Mis proyectos», sin abandonar el sitio ni tener que retroceder.
    {
      titulo: 'Difusión',
      items: [
        { etiqueta: 'Repositorio público', ruta: '/autor/repositorio', icono: 'repositorio' },
        { etiqueta: 'Mapa territorial', ruta: '/autor/mapa', icono: 'mapa' },
      ],
    },
  ];

  private static readonly NAV_PROFESOR: GrupoNav[] = [
    {
      titulo: 'Revisión docente',
      items: [
        { etiqueta: 'Proyectos de estudiantes', ruta: '/autor/estudiantes', icono: 'usuarios' },
        { etiqueta: 'Cola de revisión', ruta: '/autor/validacion', icono: 'validacion' },
      ],
    },
    {
      titulo: 'Mi trabajo',
      items: [
        { etiqueta: 'Mis proyectos', ruta: '/autor/panel', icono: 'proyectos' },
        { etiqueta: 'Nuevo proyecto', ruta: '/autor/proyectos/nuevo', icono: 'mas' },
      ],
    },
    {
      titulo: 'Difusión',
      items: [
        { etiqueta: 'Repositorio público', ruta: '/autor/repositorio', icono: 'repositorio' },
        { etiqueta: 'Mapa territorial', ruta: '/autor/mapa', icono: 'mapa' },
      ],
    },
  ];

  /**
   * La navegación se elige por rol. Esto decide qué se <em>dibuja</em>, nunca
   * qué se permite: quien autoriza cada petición es el backend.
   */
  protected readonly grupos = computed<GrupoNav[]>(() => {
    if (this.esAdministrador()) {
      if (!this.sesion.esNivelSuperior()) {
        return Shell.NAV_ADMINISTRADOR;
      }
      // El nivel superior suma «Cuentas» y nada más: no crea proyectos, así que
      // no se le dibuja esa opción (el backend se lo impide a propósito).
      return Shell.NAV_ADMINISTRADOR.map((grupo) =>
        grupo.titulo === 'Administración'
          ? { ...grupo, items: [Shell.ITEM_CUENTAS, ...grupo.items] }
          : grupo,
      );
    }
    if (this.esProfesor()) {
      return Shell.NAV_PROFESOR;
    }
    return Shell.NAV_ESTUDIANTE;
  });

  protected readonly esNivelSuperior = this.sesion.esNivelSuperior;

  /** El logotipo lleva a cada rol a su propia casa, no siempre a la del administrador. */
  protected readonly inicioDelRol = computed(() =>
    this.esAdministrador() ? '/admin/panel' : '/autor/panel',
  );

  protected readonly rutaPerfil = computed(() =>
    this.esAdministrador() ? '/admin/perfil' : '/autor/perfil',
  );

  private readonly esAdministrador = computed(() => this.usuario()?.rol === 'administrador');
  private readonly esProfesor = computed(() => this.usuario()?.rol === 'profesor');

  /** Kicker y título de la cabecera, declarados en el `data` de cada ruta. */
  protected readonly datosRuta = toSignal(
    this.router.events.pipe(
      filter((e) => e instanceof NavigationEnd),
      map(() => this.leerDatosRuta()),
    ),
    { initialValue: this.leerDatosRuta() },
  );

  private leerDatosRuta(): DatosRuta {
    let ruta: ActivatedRouteSnapshot = this.router.routerState.snapshot.root;
    while (ruta.firstChild) {
      ruta = ruta.firstChild;
    }
    return {
      kicker: (ruta.data['kicker'] as string) ?? 'Panel de administración',
      titulo: (ruta.data['titulo'] as string) ?? 'Ideario',
    };
  }
  protected alternarSidebar(): void {
    const compacta = !this.sidebarCompacta();
    this.sidebarCompacta.set(compacta);

    try {
      localStorage.setItem(Shell.CLAVE_SIDEBAR_COMPACTA, String(compacta));
    } catch {
      // La preferencia es opcional; la vista ya cambió aunque el navegador no permita guardarla.
    }
  }

  private leerSidebarCompacta(): boolean {
    try {
      return localStorage.getItem(Shell.CLAVE_SIDEBAR_COMPACTA) === 'true';
    } catch {
      return false;
    }
  }

  protected abrirPerfil(): void {
    const base = this.esAdministrador() ? '/admin' : '/autor';
    void this.router.navigate([base, 'perfil']);
  }

  protected buscar(): void {
    const texto = this.busqueda.value.trim();
    const ruta = this.esAdministrador() ? '/admin/proyectos' : '/autor/repositorio';
    void this.router.navigate([ruta], { queryParams: texto ? { texto } : {} });
  }

  protected async cerrarSesion(): Promise<void> {
    await this.autenticacion.cerrarSesion();
    void this.router.navigate(['/']);
  }
}
