/**
 * Configuración de producción.
 *
 * Hasta ahora la ruta era relativa (`/api/v1`) porque el despliegue previsto
 * era Nginx sirviendo el frontend y el backend bajo el mismo dominio. Con el
 * frontend en Vercel eso deja de valer: una ruta relativa apuntaría a Vercel,
 * que no tiene backend detrás.
 *
 * Se descartó resolverlo con un `rewrite` de Vercel haciendo de proxy —que
 * habría conservado la ruta relativa y evitado el CORS— porque los adjuntos
 * pesan hasta 20 MB y el proxy impone su propio límite de cuerpo de petición.
 * Habría fallado justo en la subida de documentos, que es una función central.
 *
 * En consecuencia el host del backend viaja en el bundle. No es un secreto
 * —cualquiera puede leerlo en la pestaña de red del navegador— pero sí obliga
 * a dos cosas:
 *
 *   1. Cambiar esta URL al cambiar de proveedor, y volver a desplegar.
 *   2. Mantener `CORS_ALLOWED_ORIGINS` del backend con el dominio de Vercel,
 *      porque ahora las peticiones son de origen cruzado.
 */
export const environment = {
  production: true,
  // Servicio 'banco_proyectos' en Render. El sufijo aleatorio lo pone Render
  // cuando el nombre no es unico; renombrar el servicio genera otro distinto,
  // asi que la URL se fija aqui y no se toca el nombre alla.
  apiUrl: 'https://banco-proyectos-3o5y.onrender.com/api/v1',
} as const;
