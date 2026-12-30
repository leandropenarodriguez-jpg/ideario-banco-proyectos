import { Routes } from '@angular/router';

import { nivelSuperiorGuard } from './core/auth/nivel-superior.guard';
import { administradorGuard } from './core/auth/administrador.guard';
import { profesorGuard } from './core/auth/profesor.guard';
import { sesionGuard } from './core/auth/sesion.guard';

/**
 * Fase 1 · Etapa A: área del administrador bajo el layout reutilizable.
 * Las secciones marcadas como pendientes se completan en la Etapa B
 * (registro, validación, revisión, detalle, formulario y panel de autor).
 */
export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'inicio' },
  {
    path: 'inicio',
    title: 'Ideario · Banco de proyectos',
    loadComponent: () =>
      import('./features/publico/inicio/inicio-publico').then((m) => m.InicioPublico),
  },
  {
    path: 'acceso',
    title: 'Iniciar sesión · Ideario',
    loadComponent: () => import('./features/acceso/acceso').then((m) => m.Acceso),
  },
  {
    // Fuera del shell y sin guarda: es la cara pública y se ve sin sesión.
    path: 'repositorio',
    title: 'Repositorio público · Ideario',
    data: { rutaMapa: '/mapa' },
    loadComponent: () =>
      import('./features/publico/repositorio/repositorio').then((m) => m.RepositorioPublico),
  },
  {
    path: 'repositorio/:codigo',
    title: 'Proyecto publicado · Ideario',
    data: { rutaMapa: '/mapa' },
    loadComponent: () =>
      import('./features/publico/proyecto/proyecto-publico').then((m) => m.ProyectoPublico),
  },
  {
    path: 'mapa',
    title: 'Mapa territorial · Ideario',
    data: { publico: true, basePublica: '/repositorio', rutaRepositorio: '/repositorio' },
    loadComponent: () => import('./features/mapa/mapa-territorial').then((m) => m.MapaTerritorial),
  },
  {
    // El apartado de análisis vive fuera del shell: tiene navegación propia, con
    // su barra lateral y su salida de vuelta. Qué página y qué recorte se está
    // viendo van en la URL, que es lo que permite compartir un análisis.
    path: 'analisis',
    // Todo endpoint de analisis exige ADMINISTRADOR en el backend, asi que con
    // solo `sesionGuard` un autor cargaba el armazon entero para que cada
    // peticion de dentro le respondiera 403.
    canMatch: [administradorGuard],
    title: 'Análisis estadístico · Ideario',
    loadComponent: () =>
      import('./features/analisis/armazon-analisis').then((m) => m.ArmazonAnalisis),
  },
  {
    // La guía de los ODS es material educativo: no lleva sesión, no llama a
    // ningún modelo y el objetivo que se está leyendo viaja en `?ods=` para
    // poder compartir el enlace de uno concreto.
    path: 'ods',
    title: 'Guía de los ODS · Ideario',
    data: { publico: true },
    loadComponent: () => import('./features/ods/guia-de-ods').then((m) => m.GuiaDeOds),
  },
  {
    path: 'registro',
    title: 'Crear cuenta · Ideario',
    loadComponent: () => import('./features/registro/registro').then((m) => m.Registro),
  },
  {
    path: 'autor',
    canMatch: [sesionGuard],
    loadComponent: () => import('./layout/shell/shell').then((m) => m.Shell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'panel' },
      {
        path: 'panel',
        title: 'Mis proyectos · Ideario',
        data: { kicker: 'Autor', titulo: 'Mis proyectos' },
        loadComponent: () => import('./features/autor/panel/panel-autor').then((m) => m.PanelAutor),
      },
      {
        path: 'estudiantes',
        canMatch: [profesorGuard],
        title: 'Proyectos de estudiantes · Ideario',
        data: { kicker: 'Revisión docente', titulo: 'Proyectos de estudiantes' },
        loadComponent: () =>
          import('./features/autor/estudiantes/estudiantes-profesor').then(
            (m) => m.EstudiantesProfesor,
          ),
      },
      {
        path: 'validacion',
        canMatch: [profesorGuard],
        title: 'Cola de revisión docente · Ideario',
        data: { kicker: 'Revisión docente', titulo: 'Cola de revisión' },
        loadComponent: () =>
          import('./features/admin/validacion/validacion').then((m) => m.Validacion),
      },
      {
        path: 'validacion/:id',
        canMatch: [profesorGuard],
        title: 'Revisión docente · Ideario',
        data: { kicker: 'Revisión docente', titulo: 'Revisión del proyecto' },
        loadComponent: () =>
          import('./features/admin/validacion/revision/revision').then((m) => m.Revision),
      },
      {
        path: 'perfil',
        title: 'Mi perfil · Ideario',
        data: { kicker: 'Cuenta', titulo: 'Mi perfil' },
        loadComponent: () => import('./features/perfil/perfil').then((m) => m.Perfil),
      },
      {
        // El repositorio abierto, dentro del panel del autor. Antes el menú
        // apuntaba a la web pública y sacaba de la plataforma con su banner,
        // como si no hubiera sesión: consultarlo es parte de estar dentro.
        path: 'repositorio',
        title: 'Repositorio público · Ideario',
        data: {
          kicker: 'Difusión',
          titulo: 'Repositorio público',
          incrustado: true,
          baseFicha: '/autor/repositorio',
          rutaMapa: '/autor/mapa',
        },
        loadComponent: () =>
          import('./features/publico/repositorio/repositorio').then((m) => m.RepositorioPublico),
      },
      {
        // El mapa también para estudiantes y profesores, y dentro del panel.
        // Es de consulta: el mapa no tiene hoy ninguna acción que modifique
        // nada, así que no hay nada que retirarles. Cuando el administrador
        // tenga cambios sobre él —todavía sin decidir cuáles— habrá que decidir
        // también qué se le ofrece a cada rol, y eso se hará entonces.
        path: 'mapa',
        title: 'Mapa territorial · Ideario',
        data: {
          kicker: 'Repositorio territorial',
          titulo: 'Proyectos en el Caribe colombiano',
          // A donde lleva un proyecto propio sin publicar. Sin esto el mapa
          // enviaba al autor a la ficha administrativa, que el backend le niega.
          fichaPrivada: 'autor',
          basePublica: '/autor/repositorio',
          rutaRepositorio: '/autor/repositorio',
        },
        loadComponent: () =>
          import('./features/mapa/mapa-territorial').then((m) => m.MapaTerritorial),
      },
      {
        // La ficha del repositorio, también dentro del panel. Abrirla llevaba a
        // la web pública y echaba fuera al autor a mitad de camino.
        path: 'repositorio/:codigo',
        title: 'Proyecto publicado · Ideario',
        data: {
          kicker: 'Difusión',
          titulo: 'Proyecto publicado',
          dentroDeProyectos: true,
          volverA: '/autor/repositorio',
          etiquetaVolver: 'Volver al repositorio',
          rutaMapa: '/autor/mapa',
        },
        loadComponent: () =>
          import('./features/publico/proyecto/proyecto-publico').then((m) => m.ProyectoPublico),
      },
      {
        path: 'proyectos/nuevo',
        title: 'Nuevo proyecto · Ideario',
        data: { kicker: 'Autor', titulo: 'Nuevo proyecto' },
        loadComponent: () =>
          import('./features/autor/formulario/formulario-proyecto').then(
            (m) => m.FormularioProyecto,
          ),
      },
      {
        path: 'proyectos/:id/editar',
        title: 'Editar proyecto · Ideario',
        data: { kicker: 'Autor', titulo: 'Editar proyecto' },
        loadComponent: () =>
          import('./features/autor/formulario/formulario-proyecto').then(
            (m) => m.FormularioProyecto,
          ),
      },
    ],
  },
  {
    path: 'admin',
    canMatch: [administradorGuard],
    loadComponent: () => import('./layout/shell/shell').then((m) => m.Shell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'panel' },
      {
        path: 'panel',
        title: 'Panel de control · Ideario',
        data: { kicker: 'Panel de administración', titulo: 'Panel de control' },
        loadComponent: () => import('./features/admin/panel/panel-admin').then((m) => m.PanelAdmin),
      },
      {
        path: 'perfil',
        title: 'Mi perfil · Ideario',
        data: { kicker: 'Cuenta', titulo: 'Mi perfil' },
        loadComponent: () => import('./features/perfil/perfil').then((m) => m.Perfil),
      },
      {
        path: 'validacion',
        title: 'Validación de proyectos · Ideario',
        data: { kicker: 'Gestión', titulo: 'Validación de proyectos' },
        loadComponent: () =>
          import('./features/admin/validacion/validacion').then((m) => m.Validacion),
      },
      {
        path: 'validacion/:id',
        title: 'Validación del proyecto · Ideario',
        data: { kicker: 'Validación', titulo: 'Validación del proyecto' },
        loadComponent: () =>
          import('./features/admin/validacion/revision/revision').then((m) => m.Revision),
      },
      {
        path: 'proyectos/publico/:codigo',
        title: 'Proyecto publicado · Ideario',
        data: {
          kicker: 'Gestión',
          titulo: 'Proyecto publicado',
          dentroDeProyectos: true,
          rutaMapa: '/admin/mapa',
        },
        loadComponent: () =>
          import('./features/publico/proyecto/proyecto-publico').then((m) => m.ProyectoPublico),
      },
      {
        path: 'proyectos/:id',
        title: 'Detalle del proyecto · Ideario',
        data: { kicker: 'Gestión', titulo: 'Detalle del proyecto' },
        loadComponent: () =>
          import('./features/admin/proyecto-detalle/proyecto-detalle').then(
            (m) => m.ProyectoDetalle,
          ),
      },
      {
        path: 'proyectos',
        title: 'Proyectos · Ideario',
        data: { kicker: 'Gestión', titulo: 'Proyectos' },
        loadComponent: () =>
          import('./features/admin/proyectos/proyectos-admin').then((m) => m.ProyectosAdmin),
      },
      {
        path: 'categorias',
        title: 'Categorías · Ideario',
        data: { kicker: 'Gestión', titulo: 'Categorías' },
        loadComponent: () =>
          import('./features/admin/categorias/categorias').then((m) => m.Categorias),
      },
      {
        // La entrada administrativa abre la cara pública; no duplica la pantalla.
        path: 'repositorio',
        redirectTo: '/repositorio',
      },
      {
        path: 'mapa',
        title: 'Mapa territorial · Ideario',
        data: {
          kicker: 'Repositorio territorial',
          titulo: 'Proyectos en el Caribe colombiano',
          fichaPrivada: 'admin',
          basePublica: '/admin/proyectos/publico',
          rutaRepositorio: '/admin/proyectos',
        },
        loadComponent: () =>
          import('./features/mapa/mapa-territorial').then((m) => m.MapaTerritorial),
      },
      {
        path: 'cuentas',
        // El guard es comodidad de navegación; el backend responde 403 igual.
        canMatch: [nivelSuperiorGuard],
        title: 'Cuentas · Ideario',
        data: { kicker: 'Administración', titulo: 'Cuentas' },
        loadComponent: () => import('./features/admin/cuentas/cuentas').then((m) => m.Cuentas),
      },
      {
        path: 'auditoria/autorrevisiones',
        canMatch: [nivelSuperiorGuard],
        title: 'Autorrevisiones · Ideario',
        data: { kicker: 'Administración', titulo: 'Auditoría de autorrevisiones' },
        loadComponent: () =>
          import('./features/admin/auditoria/autorrevisiones').then((m) => m.Autorrevisiones),
      },
      {
        path: 'taxonomia',
        title: 'Taxonomía académica · Ideario',
        data: { kicker: 'Administración', titulo: 'Taxonomía académica' },
        loadComponent: () =>
          import('./features/admin/taxonomia/taxonomia').then((m) => m.Taxonomia),
      },
    ],
  },
  { path: '**', redirectTo: 'inicio' },
];
