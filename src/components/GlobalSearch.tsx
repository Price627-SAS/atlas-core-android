import React, { useEffect, useMemo, useState } from 'react';
import { ArrowRight, Search, X } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { NavSection } from '../types/atlas';

interface GlobalSearchProps {
  open: boolean;
  onClose: () => void;
  onNavigate: (section: NavSection) => void;
}

interface SearchHit {
  id: string;
  title: string;
  meta: string;
  section: NavSection;
}

export function GlobalSearch({ open, onClose, onNavigate }: GlobalSearchProps) {
  const { state } = useAtlas();
  const [query, setQuery] = useState('');

  useEffect(() => {
    if (!open) setQuery('');
  }, [open]);

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [open, onClose]);

  const index = useMemo<SearchHit[]>(() => {
    const items: SearchHit[] = [
      { id: 'nav-inicio', title: 'Salud del equipo y Todo listo', meta: 'Inicio', section: 'inicio' },
      { id: 'nav-blur-hz', title: 'EffectVerifier: Blur, Hz y SystemUI', meta: 'Herramientas · Verificado', section: 'herramientas' },
      { id: 'nav-noroots', title: 'Freezer, Rendimiento Fijo, Trim Cachés, bg-dexopt y Modo Banco', meta: 'Herramientas · Sin root', section: 'herramientas' },
      { id: 'nav-game-int', title: 'Game Intervention (FPS/Resolución), gfxinfo Jank y Sesión DND', meta: 'Juegos · Auto-reparación', section: 'juegos' },
      { id: 'nav-statusbar', title: 'Contraer cortina sin root (cmd statusbar)', meta: 'Herramientas', section: 'herramientas' },
      { id: 'nav-dns', title: '10 perfiles DNS sobre TLS + latencia DoT', meta: 'Herramientas · Red', section: 'herramientas' },
      { id: 'nav-fstrim', title: 'Almacenamiento, fstrim y reintento automático', meta: 'Herramientas · Guardas', section: 'herramientas' },
      { id: 'nav-cpu-gpu', title: 'CPU / GPU / zRAM (Requiere root / Solo lectura)', meta: 'Herramientas · Experto', section: 'herramientas' },
      { id: 'nav-wl', title: 'Lista blanca AllowlistExecutor', meta: 'Módulos · Seguridad', section: 'modulos' },
      { id: 'nav-bl', title: 'Lista negra y desbloqueo Riesgo', meta: 'Módulos · Seguridad', section: 'modulos' },
      { id: 'nav-triggers', title: 'Motor de disparadores (histéresis 120 s) y +Doze/-Doze', meta: 'Auditoría', section: 'auditoria' },
      { id: 'nav-journal', title: 'Diario AES-256-GCM, Limpiar diario y Prueba / Diagnóstico', meta: 'Diario', section: 'diario' },
      { id: 'nav-ai', title: 'Atlas Neural Core local y chat persistente', meta: 'IA', section: 'ia' },
      { id: 'nav-themes', title: '9 temas, Auto tema y QR (atlascore-theme://v1/)', meta: 'Sistema', section: 'sistema' },
      { id: 'nav-wss', title: 'Permisos WRITE_SECURE_SETTINGS y AxManager', meta: 'Sistema · Permisos', section: 'sistema' },
      { id: 'nav-backup', title: 'Respaldo cifrado AES-256-GCM y migración', meta: 'Sistema', section: 'sistema' },
      { id: 'nav-zerotouch', title: 'Automatización Zero-Touch, Escala proporcional y ThermalGuard Apex', meta: 'Juegos · Apex Engine v3.0', section: 'juegos' },
      { id: 'nav-overlay-vpn', title: 'HUD Flotante + Mira Táctica + OLED Pixel Shift, Firewall VPN y Wi-Fi Baja Latencia', meta: 'Herramientas · Apex Ultra v3.1', section: 'herramientas' },
      { id: 'nav-apex-ultra', title: 'SurfaceFlinger FPS reales, Game Overlay 3D, AOT (-f), DND nativo y Quick Tiles', meta: 'Juegos · Apex Singularity v4.0.4', section: 'juegos' },
      { id: 'nav-parity', title: 'Matriz de paridad Web/APK (colapsable y exportable) v4.0.4', meta: 'Sistema · Diagnóstico', section: 'sistema' },
      { id: 'nav-privacy-updates', title: 'Política de privacidad, riesgos UID 2000, Changelog y actualizaciones GitHub', meta: 'Sistema · v4.0.4', section: 'sistema' },
    ];
    state.modules.forEach((m) =>
      items.push({ id: `m_${m.id}`, title: m.title, meta: `Módulo · ${m.id}`, section: 'modulos' }),
    );
    state.games.forEach((g) =>
      items.push({ id: `g_${g.id}`, title: g.name, meta: `Juego · ${g.installed ? 'Instalado' : 'No instalado'}`, section: 'juegos' }),
    );
    state.profiles.forEach((p) =>
      items.push({ id: `p_${p.id}`, title: `Perfil ${p.name} (${p.target.animationScale}x)`, meta: 'Inicio · 11 Perfiles', section: 'inicio' }),
    );
    return items;
  }, [state.modules, state.games, state.profiles]);

  const results = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return index.slice(0, 8);
    return index
      .filter((h) => h.title.toLowerCase().includes(q) || h.meta.toLowerCase().includes(q))
      .slice(0, 12);
  }, [index, query]);

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-start justify-center pt-16 sm:pt-24 p-4 bg-black/50 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      aria-label="Buscador global"
      onClick={onClose}
    >
      <div
        className="ac-surface w-full max-w-xl shadow-2xl overflow-hidden"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center gap-3 px-4 py-3.5 border-b border-[var(--ac-border)]">
          <Search className="w-4 h-4 text-[var(--ac-ink-muted)] shrink-0" />
          <input
            autoFocus
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Buscar funciones, módulos, juegos o perfiles…"
            className="flex-1 bg-transparent text-sm outline-none"
          />
          <button
            type="button"
            onClick={onClose}
            aria-label="Cerrar búsqueda"
            className="p-1.5 rounded-md hover:bg-[var(--ac-surface-2)] ac-focus"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <ul className="max-h-80 overflow-y-auto divide-y divide-[var(--ac-border)]">
          {results.length === 0 ? (
            <li className="p-6 text-sm text-center text-[var(--ac-ink-muted)]">
              Sin coincidencias para «{query}».
            </li>
          ) : (
            results.map((hit) => (
              <li key={hit.id}>
                <button
                  type="button"
                  onClick={() => {
                    onNavigate(hit.section);
                    onClose();
                  }}
                  className="w-full px-4 py-3 text-left flex items-center justify-between gap-3 hover:bg-[var(--ac-surface-2)] transition-colors ac-focus"
                >
                  <div className="min-w-0">
                    <p className="text-sm font-medium truncate">{hit.title}</p>
                    <p className="text-xs text-[var(--ac-ink-muted)] truncate">{hit.meta}</p>
                  </div>
                  <ArrowRight className="w-4 h-4 text-[var(--ac-ink-muted)] shrink-0" />
                </button>
              </li>
            ))
          )}
        </ul>
      </div>
    </div>
  );
}
