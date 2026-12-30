/** Configuración de desarrollo: el backend corre en el 8080 del Compose local. */
export const environment = {
  production: false,
  apiUrl: 'http://localhost:8080/api/v1',
} as const;
