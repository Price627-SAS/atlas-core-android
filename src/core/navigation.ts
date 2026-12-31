import { AtlasRoute, HerramientasCategory, LimpiarSubTab, NavSection, SistemaSubTab } from '../types/atlas';

export interface NavHistoryState {
  entries: AtlasRoute[];
  index: number;
}

export interface BreadcrumbItem {
  label: string;
  route: AtlasRoute;
}

export function normalizeRoute(input: NavSection | AtlasRoute): AtlasRoute {
  const raw: AtlasRoute = typeof input === 'string' ? { section: input } : { ...input };
  const query = raw.searchQuery?.trim() || undefined;
  if (raw.section === 'herramientas') {
    return {
      section: 'herramientas',
      category: raw.category ?? 'pantalla',
      ...(query ? { searchQuery: query } : {}),
    };
  }
  if (raw.section === 'limpiar') {
    return {
      section: 'limpiar',
      limpiarTab: raw.limpiarTab ?? 'memoria',
      ...(query ? { searchQuery: query } : {}),
    };
  }
  if (raw.section === 'sistema') {
    return {
      section: 'sistema',
      sistemaTab: raw.sistemaTab ?? 'indice',
    };
  }
  if (raw.section === 'desarrollador') {
    return {
      section: 'desarrollador',
      ...(raw.devCategory ? { devCategory: raw.devCategory } : {}),
      ...(query ? { searchQuery: query } : {}),
    };
  }
  if (raw.section === 'modulos') {
    return {
      section: 'modulos',
      ...(query ? { searchQuery: query } : {}),
    };
  }
  return { section: raw.section };
}

export function routesEqual(a: AtlasRoute, b: AtlasRoute): boolean {
  return (
    a.section === b.section &&
    (a.category ?? undefined) === (b.category ?? undefined) &&
    (a.limpiarTab ?? undefined) === (b.limpiarTab ?? undefined) &&
    (a.sistemaTab ?? undefined) === (b.sistemaTab ?? undefined) &&
    (a.devCategory ?? undefined) === (b.devCategory ?? undefined) &&
    (a.searchQuery ?? undefined) === (b.searchQuery ?? undefined)
  );
}

export function createInitialNavHistory(initialRoute?: AtlasRoute): NavHistoryState {
  return {
    entries: [normalizeRoute(initialRoute ?? { section: 'inicio' })],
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

const SISTEMA_SUB_LABELS: Record<SistemaSubTab, string> = {
  indice: 'Categorías',
  temas: 'Apariencia y temas',
  permisos: 'Permisos y puentes',
  idioma: 'Idiomas',
  respaldo: 'Respaldo',
  creditos: 'Créditos',
};

export function getRouteBreadcrumbItems(route: AtlasRoute): BreadcrumbItem[] {
  const home: BreadcrumbItem = { label: 'Panel', route: { section: 'inicio' } };
  switch (route.section) {
    case 'inicio':
      return [home];
    case 'juegos':
      return [home, { label: 'Juegos', route: { section: 'juegos' } }];
    case 'limpiar':
      return [
        home,
        { label: 'Limpiar', route: { section: 'limpiar', limpiarTab: 'memoria' } },
        { label: LIMPIAR_SUB_LABELS[route.limpiarTab ?? 'memoria'], route },
      ];
    case 'herramientas':
      return [
        home,
        { label: CATEGORY_LABELS[route.category ?? 'pantalla'], route },
      ];
    case 'modulos':
      return [home, { label: 'Catálogo único', route: { section: 'modulos' } }];
    case 'desarrollador': {
      const items: BreadcrumbItem[] = [
        home,
        { label: 'Catálogo', route: { section: 'modulos' } },
        { label: 'Opciones de desarrollador', route: { section: 'desarrollador' } },
      ];
      if (route.devCategory) {
        items.push({ label: route.devCategory, route });
      }
      return items;
    }
    case 'sistema':
      return [
        home,
        { label: 'Sistema', route: { section: 'sistema', sistemaTab: 'indice' } },
        ...(route.sistemaTab && route.sistemaTab !== 'indice'
          ? [{ label: SISTEMA_SUB_LABELS[route.sistemaTab], route }]
          : []),
      ];
    case 'diario':
      return [home, { label: 'Diario', route }];
    case 'auditoria':
      return [home, { label: 'Permisos por app', route }];
    default:
      return [home];
  }
}

export function getRouteBreadcrumbs(route: AtlasRoute): string[] {
  return getRouteBreadcrumbItems(route).map((item) => item.label);
}

export function isSecondaryRoute(route: AtlasRoute): boolean {
  if (route.section === 'herramientas') return true;
  if (
    route.section === 'modulos' ||
    route.section === 'desarrollador' ||
    route.section === 'diario' ||
    route.section === 'auditoria'
  ) {
    return true;
  }
  if (route.section === 'sistema') {
    return Boolean(route.sistemaTab && route.sistemaTab !== 'indice');
  }
  return false;
}

export function serializeRouteToHash(route: AtlasRoute): string {
  const params = new URLSearchParams();
  if (route.category) params.set('cat', route.category);
  if (route.limpiarTab) params.set('tab', route.limpiarTab);
  if (route.sistemaTab) params.set('stab', route.sistemaTab);
  if (route.devCategory) params.set('dcat', route.devCategory);
  if (route.searchQuery) params.set('q', route.searchQuery);
  const qs = params.toString();
  return `#/${route.section}${qs ? `?${qs}` : ''}`;
}
