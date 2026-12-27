import { AtlasRoute } from '../types/atlas';

export interface FunctionDirectoryCategory {
  id: string;
  title: string;
  subtitle: string;
  route: AtlasRoute;
}

/**
 * 1:1 parity with Android FUNCTION_DIRECTORY_CATEGORIES in AtlasCoreScaffold.kt.
 * Provides one clear, ordered 8-category map so users never get lost.
 */
export const FUNCTION_DIRECTORY_CATEGORIES: FunctionDirectoryCategory[] = [
  {
    id: 'rendimiento',
    title: 'Rendimiento y fluidez',
    subtitle: 'Perfiles, animaciones, frecuencia Hz y guardas térmicas',
    route: { section: 'herramientas', category: 'rendimiento' },
  },
  {
    id: 'juegos',
    title: 'Juegos',
    subtitle: 'Modo partida, overlay, resolución y perfiles por juego',
    route: { section: 'juegos' },
  },
  {
    id: 'limpieza',
    title: 'Limpiar y memoria',
    subtitle: 'RAM, archivos reales, cachés y restos de apps',
    route: { section: 'limpiar', limpiarTab: 'archivos' },
  },
  {
    id: 'pantalla',
    title: 'Pantalla y gráficos',
    subtitle: 'Ancho mínimo (sw dp), DPI, brillo y renderizado GPU',
    route: { section: 'herramientas', category: 'pantalla' },
  },
  {
    id: 'catalogo',
    title: 'Catálogo único',
    subtitle: 'Todos los módulos integrados por categoría y riesgo',
    route: { section: 'modulos' },
  },
  {
    id: 'desarrollador',
    title: 'Opciones de desarrollador',
    subtitle: '9 áreas reales con estado honesto y reversión',
    route: { section: 'desarrollador' },
  },
  {
    id: 'privacidad',
    title: 'Permisos y diario',
    subtitle: 'Audita apps, permisos reales y deshaz cualquier cambio',
    route: { section: 'auditoria' },
  },
  {
    id: 'apariencia',
    title: 'Apariencia y ajustes',
    subtitle: 'Temas unificados, icono, escala, respaldo y permisos',
    route: { section: 'sistema', sistemaTab: 'temas' },
  },
];
