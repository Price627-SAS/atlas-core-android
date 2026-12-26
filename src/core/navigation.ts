import { AtlasRoute, HerramientasCategory, LimpiarSubTab, NavSection } from '../types/atlas';

export interface NavHistoryState {
  entries: AtlasRoute[];
  index: number;
}

export function normalizeRoute(input: NavSection | AtlasRoute): AtlasRoute {
  const raw: AtlasRoute = typeof input === 'string' ? { section: input } : { ...input };
  if (raw.section === 'modulos' || raw.section === 'desarrollador' || raw.section === 'sistema' || raw.section === 'diario' || raw.section === 'auditoria') {
    return { section: raw.section };
  }
  if (raw.section === 'herramientas') {
    return {
      section: 'herramientas',
      category: raw.category ?? 'pantalla',
    };
  }
  if (raw.section === 'limpiar') {
    return {
      section: 'limpiar',
      limpiarTab: raw.limpiarTab ?? 'memoria',
    };
  }
  return { section: raw.section };
}

export function routesEqual(a: AtlasRoute, b: AtlasRoute): boolean {
  return (
    a.section === b.section &&
    (a.category ?? undefined) === (b.category ?? undefined) &&
    (a.limpiarTab ?? undefined) === (b.limpiarTab ?? undefined)
  );
}

export function createInitialNavHistory(): NavHistoryState {
  return {
    entries: [{ section: 'inicio' }],
    index: 0,
  };
}

export function pushRouteHistory(history: NavHistoryState, target: NavSection | AtlasRoute): NavHistoryState {
  const normalized = normalizeRoute(target);
  const current = history.entries[history.index];
  if (current && routesEqual(current, normalized)) {
    return history;
  }
  const truncated = history.entries.slice(0, history.index + 1);
  return {
    entries: [...truncated, normalized],
    index: truncated.length,
  };
}

export function goBackHistory(history: NavHistoryState): NavHistoryState {
  if (history.index <= 0) return history;
  return { ...history, index: history.index - 1 };
}

export function goForwardHistory(history: NavHistoryState): NavHistoryState {
  if (history.index >= history.entries.length - 1) return history;
  return { ...history, index: history.index + 1 };
}

export function canGoBack(history: NavHistoryState): boolean {
  return history.index > 0;
}

export function canGoForward(history: NavHistoryState): boolean {
  return history.index < history.entries.length - 1;
}

const CATEGORY_LABELS: Record<HerramientasCategory, string> = {
  pantalla: 'Pantalla',
  rendimiento: 'Rendimiento',
  apps: 'Apps y permisos',
  avanzado: 'Avanzado',
};

const LIMPIAR_SUB_LABELS: Record<LimpiarSubTab, string> = {
  memoria: 'Memoria RAM',
  archivos: 'Archivos y cachés',
  restos: 'Restos de apps',
};

export function getRouteBreadcrumbs(route: AtlasRoute): string[] {
  switch (route.section) {
    case 'inicio':
      return ['Panel'];
    case 'juegos':
      return ['Juegos'];
    case 'limpiar':
      return ['Limpiar', LIMPIAR_SUB_LABELS[route.limpiarTab ?? 'memoria']];
    case 'herramientas':
      return ['Panel', CATEGORY_LABELS[route.category ?? 'pantalla']];
    case 'modulos':
      return ['Catálogo'];
    case 'desarrollador':
      return ['Opciones de desarrollador'];
    case 'sistema':
      return ['Ajustes'];
    case 'diario':
      return ['Diario'];
    case 'auditoria':
      return ['Permisos'];
    default:
      return ['Panel'];
  }
}

export function isSecondaryRoute(route: AtlasRoute): boolean {
  if (route.section === 'herramientas') return true;
  if (route.section === 'modulos' || route.section === 'desarrollador' || route.section === 'sistema' || route.section === 'diario' || route.section === 'auditoria') return true;
  if (route.section === 'limpiar' && route.limpiarTab && route.limpiarTab !== 'memoria') return true;
  return false;
}
