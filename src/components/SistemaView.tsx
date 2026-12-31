import React, { useEffect, useState } from 'react';
import {
  AlertTriangle,
  BatteryCharging,
  ChevronDown,
  ChevronRight,
  ChevronUp,
  Code2,
  Copy,
  Download,
  ExternalLink,
  Gauge,
  Languages,
  Monitor,
  Palette,
  QrCode,
  RefreshCw,
  RotateCcw,
  Save,
  ShieldCheck,
  Trash2,
  Upload,
  Wifi,
} from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { OEM_COMPAT_MATRIX, OSS_SBOM, THEME_PRESETS, UPDATE_CHANGELOG } from '../core/defaults';
import { decryptBackupBundle, encryptBackupBundle } from '../core/crypto';
import { LOCAL_GLOSSARY } from '../core/i18n';
import { DEFAULT_LAUNCHER_ICON_ID, LAUNCHER_ICON_VARIANTS, resolveLauncherIcon } from '../core/launcherIcons';
import {
  filterUnifiedThemes,
  isUnifiedThemeActive,
  THEME_CATEGORIES,
  ThemeCategoryId,
  UnifiedThemeEntry,
} from '../core/unifiedThemes';
import { APP_VERSION, checkLatestGitHubRelease, WebUpdateCheckResult } from '../core/updateChecker';
import {
  CustomTheme,
  DarkModePreference,
  RadiusPreset,
  SistemaSubTab,
  ThemeConfig,
  UiDensity,
  UpdateChannel,
  UxMode,
} from '../types/atlas';
import { AtlasSwitch } from './AtlasSwitch';
import { ConfirmModal } from './ConfirmModal';
import { OemAndDhizukuPanel } from './OemAndDhizukuPanel';
import { AUDITED_ANDROID_PERMISSIONS } from '../core/developerOptions';
import { humanizeForBeginners } from '../core/antiJargon';
import {
  AtlasBatteryIcon,
  AtlasDisplayIcon,
  AtlasMark,
  AtlasNetworkIcon,
  AtlasPulseCheckIcon,
  AtlasRamIcon,
  AtlasShieldIcon,
  AtlasSystemIcon,
} from './AtlasIcons';

import { AtlasRoute, NavSection } from '../types/atlas';

interface SistemaViewProps {
  initialTab?: SistemaSubTab;
  onTabChange?: (tab: SistemaSubTab) => void;
  onNavigate?: (target: NavSection | AtlasRoute) => void;
}

export function SistemaView({ initialTab, onTabChange, onNavigate }: SistemaViewProps = {}) {
  const { state, setState, resetState, executePsevj, pushToast } = useAtlas();
  const [tab, setTab] = useState<SistemaSubTab>(initialTab ?? 'indice');
  const [themeCategory, setThemeCategory] = useState<ThemeCategoryId>('all');
  const [updateState, setUpdateState] = useState<WebUpdateCheckResult | { status: 'idle' } | { status: 'checking' }>({ status: 'idle' });

  useEffect(() => {
    if (initialTab) {
      setTab(initialTab);
    }
  }, [initialTab]);

  const handleTabSelect = (next: SistemaSubTab) => {
    setTab(next);
    onTabChange?.(next);
  };

  const handleCheckUpdates = async () => {
    setUpdateState({ status: 'checking' });
    const res = await checkLatestGitHubRelease(APP_VERSION);
    setUpdateState(res);
    if (res.status === 'update_available') {
      pushToast(`Nueva versión disponible: v${res.latestVersion} (no se descarga automáticamente).`, 'info');
    } else if (res.status === 'up_to_date') {
      pushToast(`Ya estás en la última versión publicada (v${APP_VERSION}).`, 'ok');
    } else if (res.status === 'no_releases') {
      pushToast('Aún no hay GitHub Releases publicadas en el repositorio.', 'info');
    } else if (res.status === 'error') {
      pushToast(res.message, 'warn');
    }
  };

  // Custom theme draft & QR payload
  const [customThemeName, setCustomThemeName] = useState('Mi tema Atlas');
  const [qrPayload, setQrPayload] = useState('');

  // Translator
  const [srcText, setSrcText] = useState('Todo listo: reversión automática y DNS privado protegido.');
  const [targetLang, setTargetLang] = useState<'en' | 'es' | 'pt' | 'fr'>('en');
  const [translated, setTranslated] = useState('');
  const [confirmOnlineTranslate, setConfirmOnlineTranslate] = useState(false);

  // Backup
  const [backupPass, setBackupPass] = useState('');
  const [restorePreview, setRestorePreview] = useState<{ rawBundle: unknown; parsedPreview: string; integrityOk: boolean } | null>(null);
  const [restoreCandidate, setRestoreCandidate] = useState<Record<string, unknown> | null>(null);
  const [confirmFullReset, setConfirmFullReset] = useState(false);

  const adbWssCommand = 'adb shell pm grant com.atlascore.android android.permission.WRITE_SECURE_SETTINGS';

  const handleSelectUnifiedTheme = (entry: UnifiedThemeEntry) => {
    if (entry.v4Palette) {
      setState((prev) => ({
        ...prev,
        useV4ExpressiveTheme: true,
        activeCustomThemeId: null,
        v4Palette: entry.v4Palette,
      }));
      pushToast(`Tema aplicado: ${entry.name}`, 'ok');
      return;
    }
    const matched = THEME_PRESETS.find((p) => p.id === entry.classicPreset) ?? THEME_PRESETS[0];
    setState((prev) => ({
      ...prev,
      useV4ExpressiveTheme: false,
      activeCustomThemeId: null,
      darkModePreference: matched.id === 'material-you' ? prev.darkModePreference : matched.isDark ? 'dark' : 'light',
      theme: {
        ...matched,
        blurPx: entry.isFlatClassic ? 0 : prev.theme.blurPx,
        radius: prev.theme.radius,
        fontScale: prev.uiScale ?? prev.theme.fontScale,
      },
    }));
    pushToast(`Tema aplicado: ${entry.name}`, 'ok');
  };

  const activeUiScale = state.uiScale ?? state.theme.fontScale ?? 1;
  const activeIcon = resolveLauncherIcon(state.launcherIconId ?? DEFAULT_LAUNCHER_ICON_ID);
  const filteredUnifiedThemes = filterUnifiedThemes(themeCategory);

  const handleSaveCustomTheme = () => {
    const name = customThemeName.trim() || `Tema ${state.customThemes.length + 1}`;
    const saved: CustomTheme = {
      ...state.theme,
      id: 'custom',
      customId: `ct_${Date.now()}`,
      name,
      createdAt: new Date().toISOString(),
    };
    setState((prev) => ({ ...prev, customThemes: [saved, ...prev.customThemes] }));
    pushToast(`Tema «${name}» guardado con miniatura.`, 'ok');
  };

  const handleGenerateQrPayload = () => {
    const t = state.theme;
    const mode = state.darkModePreference;
    const payload = `atlascore-theme://v1/${t.id}|${t.seedColor}|${mode}|${t.fontScale.toFixed(2)}|${t.radius}`;
    setQrPayload(payload);
    pushToast('Payload QR generado (compatible 1:1 con el APK).', 'ok');
  };

  const handleImportQrPayload = () => {
    const raw = qrPayload.trim();
    if (!raw.startsWith('atlascore-theme://v1/')) {
      pushToast('Formato inválido: debe iniciar con atlascore-theme://v1/', 'warn');
      return;
    }
    const parts = raw.replace('atlascore-theme://v1/', '').split('|');
    if (parts.length < 4) {
      pushToast('Payload QR incompleto.', 'warn');
      return;
    }
    const [presetId, seedHex, modeRaw, fontRaw, radiusRaw] = parts;
    const matched = THEME_PRESETS.find((p) => p.id === presetId) ?? THEME_PRESETS[0];
    const nextPref: DarkModePreference =
      modeRaw === 'light' || modeRaw === 'dark' || modeRaw === 'auto' ? modeRaw : 'dark';
    const nextFont = Math.max(0.85, Math.min(1.3, Number(fontRaw) || 1));
    const nextRadius: RadiusPreset =
      radiusRaw === 'compact' || radiusRaw === 'medium' || radiusRaw === 'expressive'
        ? radiusRaw
        : matched.radius;
    setState((prev) => ({
      ...prev,
      darkModePreference: nextPref,
      theme: {
        ...matched,
        seedColor: /^#[0-9A-Fa-f]{6}$/.test(seedHex) ? seedHex : matched.seedColor,
        fontScale: nextFont,
        radius: nextRadius,
      },
    }));
    pushToast(`Tema QR importado: ${matched.name} (${nextPref}).`, 'ok');
  };

  const handleExportTheme = () => {
    const blob = new Blob([JSON.stringify(state.theme, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `atlas-theme-${state.theme.name.toLowerCase().replace(/\s+/g, '-')}.json`;
    a.click();
    URL.revokeObjectURL(url);
    pushToast('Tema exportado en JSON.', 'ok');
  };

  const handleLocalTranslate = () => {
    let out = srcText;
    const dict = LOCAL_GLOSSARY[targetLang] ?? {};
    Object.entries(dict).forEach(([k, v]) => {
      out = out.replace(new RegExp(k, 'gi'), v);
    });
    setTranslated(out === srcText ? `[Glosario local ${targetLang.toUpperCase()}] ${srcText}` : out);
  };

  const handleOnlineTranslate = async () => {
    try {
      const resp = await fetch('/api/translate', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ text: srcText, targetLang }),
      });
      const data = await resp.json();
      if (!resp.ok) throw new Error(data.error || 'Error en traducción en línea.');
      setTranslated(data.translated);
      pushToast('Texto traducido con confirmación.', 'ok');
    } catch (err: unknown) {
      pushToast(err instanceof Error ? err.message : 'Error al traducir.', 'danger');
    }
  };

  const handleCreateBackup = async () => {
    try {
      const snapshot = {
        version: APP_VERSION,
        locale: state.locale,
        uxMode: state.uxMode,
        darkModePreference: state.darkModePreference,
        theme: state.theme,
        customThemes: state.customThemes,
        profiles: state.profiles,
        settings: state.settings,
        allowlist: state.allowlist,
        blacklist: state.blacklist,
        games: state.games,
        triggers: state.triggers,
        journalCount: state.journal.length,
      };
      const bundle = await encryptBackupBundle(snapshot, backupPass);
      const blob = new Blob([JSON.stringify(bundle, null, 2)], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `atlas-core-backup-${Date.now()}.atlasbak.json`;
      a.click();
      URL.revokeObjectURL(url);
      setState((prev) => ({ ...prev, lastBackupAt: new Date().toISOString() }));
      pushToast(
        state.uxMode === 'principiante'
          ? 'Copia de seguridad protegida creada correctamente.'
          : 'Respaldo cifrado AES-256-GCM creado con SHA-256.',
        'ok',
      );
    } catch {
      pushToast('Error al cifrar el respaldo.', 'danger');
    }
  };

  const handleImportBackupFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      const text = await file.text();
      const parsed = JSON.parse(text);
      if (parsed.format === 'atlas-core-backup' && parsed.encrypted) {
        const res = await decryptBackupBundle(parsed, backupPass);
        const obj = res.data as Record<string, unknown>;
        setRestoreCandidate(obj);
        setRestorePreview({
          rawBundle: parsed,
          parsedPreview:
            state.uxMode === 'principiante'
              ? `Comprobación de la copia: ${res.integrityOk ? 'Correcta' : 'Con diferencias'} · Secciones: ${Object.keys(obj).join(', ')}`
              : `Integridad SHA-256: ${res.integrityOk ? 'VÁLIDA' : 'DISCREPANCIA'} · Claves detectadas: ${Object.keys(obj).join(', ')}`,
          integrityOk: res.integrityOk,
        });
      } else {
        setRestoreCandidate(parsed);
        setRestorePreview({
          rawBundle: parsed,
          parsedPreview: `Respaldo previo detectado (migración asistida) · Claves: ${Object.keys(parsed).join(', ')}`,
          integrityOk: true,
        });
      }
    } catch {
      pushToast('No se pudo abrir o descifrar el respaldo. Verifica la contraseña.', 'danger');
    }
    e.target.value = '';
  };

  const activeChangelog = UPDATE_CHANGELOG.filter(
    (c) => state.updateChannel === 'Canary' || c.channel === state.updateChannel || c.channel === 'Estable',
  );

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight">
            {tab === 'indice'
              ? 'Sistema'
              : tab === 'temas'
                ? 'Apariencia y temas'
                : tab === 'permisos'
                  ? 'Permisos y puentes'
                  : tab === 'idioma'
                    ? 'Idiomas'
                    : tab === 'respaldo'
                      ? 'Respaldo'
                      : 'Créditos'}
          </h1>
          <p className="text-sm text-[var(--ac-ink-muted)] mt-1">
            {tab === 'indice'
              ? 'Explora ajustes por categoría. En la vista previa web solo cambian preferencias visuales locales; los ajustes del teléfono requieren la app Android.'
              : state.uxMode === 'principiante'
                ? 'Configura esta categoría en lenguaje claro. Todo cambio local es reversible.'
                : 'Configuración detallada de esta categoría con lectura honesta de estado.'}
          </p>
        </div>

        <div className="flex flex-wrap gap-1 p-1 ac-surface-muted w-fit">
          {([
            { id: 'indice', label: 'Categorías' },
            { id: 'temas', label: 'Apariencia' },
            { id: 'permisos', label: state.uxMode === 'principiante' ? 'Permisos' : 'Permisos y puentes' },
            { id: 'idioma', label: 'Idiomas' },
            { id: 'respaldo', label: 'Respaldo' },
            { id: 'creditos', label: 'Créditos' },
          ] as const).map((t) => (
            <button
              key={t.id}
              type="button"
              onClick={() => handleTabSelect(t.id)}
              className={`px-3 py-2 text-xs font-medium rounded-full min-h-[44px] whitespace-nowrap ac-focus ${
                tab === t.id ? 'bg-[var(--ac-surface)] text-[var(--ac-ink)] font-semibold shadow-sm' : 'text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
              }`}
            >
              {t.label}
            </button>
          ))}
        </div>
      </div>

      {tab === 'indice' && (
        <div className="space-y-4">
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {/* Apariencia (real en web con persistencia local) */}
            <div className="ac-bento-sculpted p-5 space-y-3">
              <div className="flex items-start justify-between gap-3">
                <div className="flex items-center gap-3 min-w-0">
                  <div className="w-11 h-11 rounded-[14px_7px_14px_7px] bg-[var(--ac-accent-soft)] flex items-center justify-center shrink-0">
                    <AtlasMark variantId={state.launcherIconId} size={30} />
                  </div>
                  <div className="min-w-0">
                    <h2 className="font-display text-base font-bold text-[var(--ac-ink)]">Apariencia y temas</h2>
                    <p className="text-xs text-[var(--ac-ink-muted)]">Temas claro/oscuro, escala, alto contraste e icono alternativo.</p>
                  </div>
                </div>
                <span className="text-xs font-semibold px-2.5 py-1 rounded-[10px_5px_10px_5px] bg-[var(--ac-ok-soft)] text-[var(--ac-ok)] whitespace-nowrap shrink-0">
                  Local web
                </span>
              </div>
              <p className="text-xs text-[var(--ac-ink-muted)]">
                Actual: <strong className="text-[var(--ac-ink)]">{state.darkModePreference === 'dark' ? 'Oscuro' : state.darkModePreference === 'light' ? 'Claro' : 'Automático'}</strong> · Normal: Automático · Óptimo: Alto contraste si lees al sol.
              </p>
              <AtlasSwitch
                id="idx-sw-contrast"
                checked={Boolean(state.highContrastEnabled)}
                onChange={(checked) => setState((prev) => ({ ...prev, highContrastEnabled: checked }))}
                label="Alto contraste"
                description="Refuerza bordes y lectura en pantallas claras y oscuras."
              />
              <button
                type="button"
                onClick={() => handleTabSelect('temas')}
                className="ac-btn-secondary w-full mt-1 px-4 py-2.5 text-xs font-semibold inline-flex items-center justify-between min-h-[48px] ac-focus"
              >
                <span>Abrir temas, icono y escala</span>
                <ChevronRight className="w-4 h-4" />
              </button>
            </div>

            {/* Privacidad y experiencia (real en web con persistencia local) */}
            <div className="ac-bento-sculpted p-5 space-y-3">
              <div className="flex items-start justify-between gap-3">
                <div className="flex items-center gap-3 min-w-0">
                  <div className="w-11 h-11 rounded-[14px_7px_14px_7px] bg-[var(--ac-area-journal-soft)] text-[var(--ac-area-journal)] flex items-center justify-center shrink-0">
                    <AtlasShieldIcon className="w-5 h-5" />
                  </div>
                  <div className="min-w-0">
                    <h2 className="font-display text-base font-bold text-[var(--ac-ink)]">Privacidad y claridad</h2>
                    <p className="text-xs text-[var(--ac-ink-muted)]">Sin rastreo, sin cuentas y lenguaje simple por defecto.</p>
                  </div>
                </div>
                <span className="text-xs font-semibold px-2.5 py-1 rounded-[10px_5px_10px_5px] bg-[var(--ac-ok-soft)] text-[var(--ac-ok)] whitespace-nowrap shrink-0">
                  Local web
                </span>
              </div>
              <p className="text-xs text-[var(--ac-ink-muted)]">
                Actual: <strong className="text-[var(--ac-ink)]">{state.uxMode === 'principiante' ? 'Principiante' : 'Avanzado'}</strong> · Normal: Principiante · Óptimo: Frases activas o según gusto.
              </p>
              <AtlasSwitch
                id="idx-sw-phrases"
                checked={state.dailyPhrasesEnabled ?? true}
                onChange={(checked) => setState((prev) => ({ ...prev, dailyPhrasesEnabled: checked }))}
                label="Frases diarias en Inicio"
                description="Mensajes locales cortos sin usar internet."
              />
              <button
                type="button"
                onClick={() => setState((prev) => ({ ...prev, uxMode: prev.uxMode === 'principiante' ? 'avanzado' : 'principiante' }))}
                className="ac-btn-secondary w-full mt-1 px-4 py-2.5 text-xs font-semibold inline-flex items-center justify-between min-h-[48px] ac-focus"
              >
                <span>Cambiar a modo {state.uxMode === 'principiante' ? 'Avanzado' : 'Principiante'}</span>
                <ChevronRight className="w-4 h-4" />
              </button>
            </div>

            {/* Rendimiento (solo en la app) */}
            <div className="ac-bento-sculpted p-5 space-y-3">
              <div className="flex items-start justify-between gap-3">
                <div className="flex items-center gap-3 min-w-0">
                  <div className="w-11 h-11 rounded-[14px_7px_14px_7px] bg-[var(--ac-area-ram-soft)] text-[var(--ac-area-ram)] flex items-center justify-center shrink-0">
                    <AtlasRamIcon className="w-5 h-5" />
                  </div>
                  <div className="min-w-0">
                    <h2 className="font-display text-base font-bold text-[var(--ac-ink)]">Rendimiento</h2>
                    <p className="text-xs text-[var(--ac-ink-muted)]">Protección térmica y cierre manual de apps de fondo con confirmación.</p>
                  </div>
                </div>
                <span className="text-xs font-semibold px-2.5 py-1 rounded-[10px_5px_10px_5px] bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)] whitespace-nowrap shrink-0">
                  Solo en la app
                </span>
              </div>
              <p className="text-xs text-[var(--ac-ink-muted)]">
                Actual: Sin comprobar en web · Normal: Equilibrado · Óptimo: Revisar solo si el equipo se siente lento.
              </p>
              <AtlasSwitch
                id="idx-sw-perf"
                checked={false}
                disabled
                onChange={() => {}}
                label="Modo de alto rendimiento fijo"
                description="No disponible en web; disponible en la app Android."
              />
            </div>

            {/* Pantalla (solo en la app) */}
            <div className="ac-bento-sculpted p-5 space-y-3">
              <div className="flex items-start justify-between gap-3">
                <div className="flex items-center gap-3 min-w-0">
                  <div className="w-11 h-11 rounded-[14px_7px_14px_7px] bg-[var(--ac-area-display-soft)] text-[var(--ac-area-display)] flex items-center justify-center shrink-0">
                    <AtlasDisplayIcon className="w-5 h-5" />
                  </div>
                  <div className="min-w-0">
                    <h2 className="font-display text-base font-bold text-[var(--ac-ink)]">Pantalla</h2>
                    <p className="text-xs text-[var(--ac-ink-muted)]">Velocidad de animaciones, fluidez y tamaño de elementos del teléfono.</p>
                  </div>
                </div>
                <span className="text-xs font-semibold px-2.5 py-1 rounded-[10px_5px_10px_5px] bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)] whitespace-nowrap shrink-0">
                  Solo en la app
                </span>
              </div>
              <p className="text-xs text-[var(--ac-ink-muted)]">
                Actual: Sin comprobar en web · Normal: Automático · Óptimo: Ajustar con reversión rápida.
              </p>
              <AtlasSwitch
                id="idx-sw-display"
                checked={false}
                disabled
                onChange={() => {}}
                label="Ajustar fluidez del sistema"
                description="No disponible en web; disponible en la app Android."
              />
              {onNavigate && (
                <button
                  type="button"
                  onClick={() => onNavigate({ section: 'herramientas', category: 'pantalla' })}
                  className="ac-btn-secondary w-full mt-1 px-4 py-2.5 text-xs font-semibold inline-flex items-center justify-between min-h-[48px] ac-focus"
                >
                  <span>Explorar opciones de pantalla</span>
                  <ChevronRight className="w-4 h-4" />
                </button>
              )}
            </div>

            {/* Red (solo en la app) */}
            <div className="ac-bento-sculpted p-5 space-y-3">
              <div className="flex items-start justify-between gap-3">
                <div className="flex items-center gap-3 min-w-0">
                  <div className="w-11 h-11 rounded-[14px_7px_14px_7px] bg-[var(--ac-area-net-soft)] text-[var(--ac-area-net)] flex items-center justify-center shrink-0">
                    <AtlasNetworkIcon className="w-5 h-5" />
                  </div>
                  <div className="min-w-0">
                    <h2 className="font-display text-base font-bold text-[var(--ac-ink)]">Red y filtro local</h2>
                    <p className="text-xs text-[var(--ac-ink-muted)]">Bloqueo local de apps secundarias y configuración segura de conexión.</p>
                  </div>
                </div>
                <span className="text-xs font-semibold px-2.5 py-1 rounded-[10px_5px_10px_5px] bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)] whitespace-nowrap shrink-0">
                  Solo en la app
                </span>
              </div>
              <p className="text-xs text-[var(--ac-ink-muted)]">
                Actual: Sin configurar · Normal: Red estándar · Óptimo: Filtro activo solo si lo necesitas.
              </p>
              <AtlasSwitch
                id="idx-sw-net"
                checked={false}
                disabled
                onChange={() => {}}
                label="Filtro de red en segundo plano"
                description="No disponible en web; disponible en la app Android."
              />
            </div>

            {/* Batería (solo en la app) */}
            <div className="ac-bento-sculpted p-5 space-y-3">
              <div className="flex items-start justify-between gap-3">
                <div className="flex items-center gap-3 min-w-0">
                  <div className="w-11 h-11 rounded-[14px_7px_14px_7px] bg-[var(--ac-ok-soft)] text-[var(--ac-ok)] flex items-center justify-center shrink-0">
                    <AtlasBatteryIcon className="w-5 h-5" />
                  </div>
                  <div className="min-w-0">
                    <h2 className="font-display text-base font-bold text-[var(--ac-ink)]">Batería</h2>
                    <p className="text-xs text-[var(--ac-ink-muted)]">Ahorro de energía y permiso para que Android no cierre tus perfiles.</p>
                  </div>
                </div>
                <span className="text-xs font-semibold px-2.5 py-1 rounded-[10px_5px_10px_5px] bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)] whitespace-nowrap shrink-0">
                  Solo en la app
                </span>
              </div>
              <p className="text-xs text-[var(--ac-ink-muted)]">
                Actual: Sin comprobar en web · Normal: Adaptativo · Óptimo: Sin restricciones para Atlas Core.
              </p>
              <AtlasSwitch
                id="idx-sw-battery"
                checked={false}
                disabled
                onChange={() => {}}
                label="Ahorro de batería del sistema"
                description="No disponible en web; disponible en la app Android."
              />
            </div>

            {/* Desarrollador */}
            <div className="ac-bento-sculpted p-5 space-y-3">
              <div className="flex items-start justify-between gap-3">
                <div className="flex items-center gap-3 min-w-0">
                  <div className="w-11 h-11 rounded-[14px_7px_14px_7px] bg-[var(--ac-surface-2)] text-[var(--ac-ink)] flex items-center justify-center shrink-0">
                    <AtlasSystemIcon className="w-5 h-5" />
                  </div>
                  <div className="min-w-0">
                    <h2 className="font-display text-base font-bold text-[var(--ac-ink)]">Opciones avanzadas</h2>
                    <p className="text-xs text-[var(--ac-ink-muted)]">Controles por áreas para usuarios con experiencia y lectura previa.</p>
                  </div>
                </div>
                <span className="text-xs font-semibold px-2.5 py-1 rounded-[10px_5px_10px_5px] bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)] whitespace-nowrap shrink-0">
                  Solo en la app
                </span>
              </div>
              <p className="text-xs text-[var(--ac-ink-muted)]">
                Actual: Protegido · Normal: Valores de fábrica · Óptimo: Cambiar solo con confirmación.
              </p>
              {onNavigate && (
                <button
                  type="button"
                  onClick={() => onNavigate({ section: 'desarrollador' })}
                  className="ac-btn-secondary w-full mt-1 px-4 py-2.5 text-xs font-semibold inline-flex items-center justify-between min-h-[48px] ac-focus"
                >
                  <span>Abrir opciones avanzadas</span>
                  <ChevronRight className="w-4 h-4" />
                </button>
              )}
            </div>

            {/* Permisos y puentes */}
            <div className="ac-bento-sculpted p-5 space-y-3">
              <div className="flex items-start justify-between gap-3">
                <div className="flex items-center gap-3 min-w-0">
                  <div className="w-11 h-11 rounded-[14px_7px_14px_7px] bg-[var(--ac-warn-soft)] text-[var(--ac-warn)] flex items-center justify-center shrink-0">
                    <AtlasShieldIcon className="w-5 h-5" />
                  </div>
                  <div className="min-w-0">
                    <h2 className="font-display text-base font-bold text-[var(--ac-ink)]">Permisos y puentes</h2>
                    <p className="text-xs text-[var(--ac-ink-muted)]">Guía de autorización sin root, respaldos cifrados y actualizaciones.</p>
                  </div>
                </div>
                <span className="text-xs font-semibold px-2.5 py-1 rounded-[10px_5px_10px_5px] bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)] whitespace-nowrap shrink-0">
                  Guía
                </span>
              </div>
              <p className="text-xs text-[var(--ac-ink-muted)]">
                Actual: Sin conexión al teléfono en web · Normal: Solo lectura · Óptimo: Autorizar en la app Android.
              </p>
              <button
                type="button"
                onClick={() => handleTabSelect('permisos')}
                className="ac-btn-secondary w-full mt-1 px-4 py-2.5 text-xs font-semibold inline-flex items-center justify-between min-h-[48px] ac-focus"
              >
                <span>Ver permisos, respaldo y créditos</span>
                <ChevronRight className="w-4 h-4" />
              </button>
            </div>
          </div>
        </div>
      )}

      {tab === 'temas' && (
        <div className="space-y-6">
          {/* Live Interactive Appearance Preview Stage */}
          <div
            data-testid="theme-live-stage"
            className="ac-hero-orbital p-5 sm:p-6 space-y-4"
          >
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2.5">
                <AtlasMark variantId={activeIcon.id} size={36} />
                <div>
                  <p className="ac-eyebrow text-[var(--ac-accent)]">Escenario en vivo</p>
                  <p className="font-display text-base sm:text-lg font-extrabold text-[var(--ac-ink)]">
                    Así responde tu interfaz ahora mismo
                  </p>
                </div>
              </div>
              <span className="font-mono-tabular text-xs font-semibold px-3 py-1 rounded-[10px_5px_10px_5px] bg-[var(--ac-surface-2)] border border-[var(--ac-border-strong)] text-[var(--ac-ink)]">
                Escala {(activeUiScale * 16).toFixed(0)}px ({activeUiScale.toFixed(2)}x) · {activeIcon.label}
              </span>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-12 gap-3 items-stretch">
              <div className="md:col-span-7 ac-bento-sculpted p-4 flex flex-col justify-between gap-3">
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2.5">
                    <div className="w-9 h-9 rounded-[12px_6px_12px_6px] bg-[var(--ac-accent-soft)] text-[var(--ac-accent)] flex items-center justify-center">
                      <AtlasPulseCheckIcon className="w-5 h-5" />
                    </div>
                    <div>
                      <p className="font-display text-sm font-bold text-[var(--ac-ink)]">Tarjeta esculpida de muestra</p>
                      <p className="font-editorial text-xs text-[var(--ac-ink-muted)]">
                        “Tipografía, contraste y bordes sincronizados.”
                      </p>
                    </div>
                  </div>
                  <span className="text-[11px] font-semibold px-2.5 py-0.5 rounded-[10px_5px_10px_5px] bg-[var(--ac-ok-soft)] text-[var(--ac-ok)]">
                    Legible AA
                  </span>
                </div>
                <div className="flex flex-wrap items-center gap-2">
                  <span className="ac-btn-sculpted px-4 py-2 text-xs font-bold inline-flex items-center gap-1.5">
                    Botón principal
                  </span>
                  <span className="ac-btn-secondary px-3.5 py-2 text-xs font-semibold inline-flex items-center">
                    Secundario
                  </span>
                </div>
              </div>

              <div className="md:col-span-5 ac-bento-sculpted p-4 flex flex-col justify-between gap-2">
                <p className="ac-eyebrow text-[var(--ac-ink-muted)]">Estado actual</p>
                <p className="text-xs text-[var(--ac-ink)] leading-snug">
                  Modo: <strong>{state.darkModePreference === 'dark' ? 'Noche' : state.darkModePreference === 'light' ? 'Día' : 'Auto'}</strong>
                  {state.oledBlackEnabled ? ' · Negro puro OLED' : ''}
                  {state.highContrastEnabled ? ' · Alto contraste' : ''}
                </p>
                <AtlasSwitch
                  id="stage-live-hc"
                  checked={Boolean(state.highContrastEnabled)}
                  onChange={(checked) => setState((prev) => ({ ...prev, highContrastEnabled: checked }))}
                  label="Alto contraste rápido"
                />
              </div>
            </div>
          </div>

          {/* Hub único de Apariencia y temas */}
          <div className="ac-surface p-5 sm:p-6 space-y-5">
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div>
                <h2 className="font-display text-lg font-bold">Apariencia y temas</h2>
                <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5 max-w-2xl">
                  Todos los temas reunidos en una sola categoría: Material You dinámico, Material Clásico plano, Monocromáticos, Adaptativos y AMOLED. Solo un tema permanece Activo.
                </p>
              </div>
              <div className="flex flex-wrap items-center gap-2">
                <button
                  type="button"
                  onClick={() => {
                    const prevSnap = {
                      v4Palette: state.v4Palette,
                      darkModePreference: state.darkModePreference,
                      oledBlackEnabled: state.oledBlackEnabled,
                      highContrastEnabled: state.highContrastEnabled,
                      uiDensity: state.uiDensity,
                      uiScale: activeUiScale,
                      useV4ExpressiveTheme: state.useV4ExpressiveTheme,
                      activeCustomThemeId: state.activeCustomThemeId,
                      theme: state.theme,
                    };
                    executePsevj({
                      action: 'Restaurar tema de fábrica',
                      moduleId: 'atlas.theme',
                      command: 'atlas theme factory',
                      risk: 'Seguro',
                      keyPath: 'theme.snapshot',
                      beforeValue: prevSnap,
                      afterValue: { v4Palette: 'apex_cyber', darkModePreference: 'dark' },
                      apply: (s) => ({
                        ...s,
                        useV4ExpressiveTheme: true,
                        activeCustomThemeId: null,
                        v4Palette: 'apex_cyber',
                        darkModePreference: 'dark',
                        oledBlackEnabled: false,
                        highContrastEnabled: false,
                        uiDensity: 'comfortable',
                        uiScale: 1,
                        theme: { ...s.theme, fontScale: 1, radius: 'expressive' },
                      }),
                    });
                  }}
                  className="ac-btn-secondary px-3 py-1.5 text-xs font-medium min-h-[34px] inline-flex items-center gap-1.5 ac-focus"
                >
                  <RotateCcw className="w-3.5 h-3.5" />
                  Tema de fábrica
                </button>
                <span className="text-[11px] font-mono-tabular text-[var(--ac-accent)]">v{APP_VERSION}</span>
              </div>
            </div>

            {/* Día / Noche / Auto + Modo de interfaz */}
            <div className="grid grid-cols-1 md:grid-cols-2 gap-3 pt-1">
              <div className="ac-surface-muted p-3 flex flex-wrap items-center justify-between gap-2">
                <span className="text-xs font-medium text-[var(--ac-ink)]">Modo Día / Noche</span>
                <div className="flex gap-1">
                  {([
                    { id: 'auto', label: 'Auto' },
                    { id: 'light', label: 'Día' },
                    { id: 'dark', label: 'Noche' },
                  ] as { id: DarkModePreference; label: string }[]).map((m) => (
                    <button
                      key={m.id}
                      type="button"
                      onClick={() => setState((prev) => ({ ...prev, darkModePreference: m.id }))}
                      className={`px-3 py-1.5 text-xs font-semibold rounded-[calc(var(--ac-radius-sm)-2px)] min-h-[32px] ac-focus ${
                        state.darkModePreference === m.id
                          ? 'bg-[var(--ac-accent)] text-[var(--ac-accent-ink)]'
                          : 'text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
                      }`}
                    >
                      {m.label}
                    </button>
                  ))}
                </div>
              </div>

              <div className="ac-surface-muted p-3 flex flex-wrap items-center justify-between gap-2">
                <span className="text-xs font-medium text-[var(--ac-ink)]">Modo de interfaz</span>
                <div className="flex gap-1">
                  {([
                    { id: 'principiante', label: 'Principiante' },
                    { id: 'avanzado', label: 'Avanzado' },
                  ] as { id: UxMode; label: string }[]).map((ux) => (
                    <button
                      key={ux.id}
                      type="button"
                      onClick={() => setState((prev) => ({ ...prev, uxMode: ux.id }))}
                      className={`px-3 py-1.5 text-xs font-semibold rounded-[calc(var(--ac-radius-sm)-2px)] min-h-[32px] ac-focus ${
                        state.uxMode === ux.id
                          ? 'bg-[var(--ac-accent)] text-[var(--ac-accent-ink)]'
                          : 'text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
                      }`}
                    >
                      {ux.label}
                    </button>
                  ))}
                </div>
              </div>
            </div>

            {/* Category filter chips */}
            <div className="flex flex-wrap gap-1.5">
              {THEME_CATEGORIES.map((cat) => {
                const active = themeCategory === cat.id;
                return (
                  <button
                    key={cat.id}
                    type="button"
                    onClick={() => setThemeCategory(cat.id)}
                    className={`px-3 py-1.5 text-xs font-medium rounded-full border transition-all ac-focus ${
                      active
                        ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] text-[var(--ac-accent)] font-semibold'
                        : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
                    }`}
                  >
                    {cat.label}
                  </button>
                );
              })}
            </div>

            {/* Single unified grid of all 13 themes — strictly ONE Active badge */}
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
              {filteredUnifiedThemes.map((entry) => {
                const active = isUnifiedThemeActive(entry, state);
                const swatch = entry.classicPreset === 'material-you' ? state.theme.seedColor : entry.primaryHex;
                return (
                  <button
                    key={entry.id}
                    type="button"
                    onClick={() => handleSelectUnifiedTheme(entry)}
                    className={`p-3.5 rounded-[var(--ac-radius)] border text-left transition-all ac-focus ${
                      active
                        ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] ring-1 ring-[var(--ac-accent)]'
                        : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)] hover:border-[var(--ac-border-strong)]'
                    }`}
                  >
                    <div className="flex items-start justify-between gap-2.5">
                      <div className="flex items-center gap-2.5 min-w-0">
                        <span
                          className="w-9 h-9 rounded-[10px] border border-black/15 shrink-0 flex items-center justify-center"
                          style={{ backgroundColor: entry.previewBgHex }}
                          aria-hidden="true"
                        >
                          <span className="w-4 h-4 rounded-full" style={{ backgroundColor: swatch }} />
                        </span>
                        <div className="min-w-0">
                          <p className="text-xs font-semibold truncate text-[var(--ac-ink)]">{entry.name}</p>
                          <p className="text-[11px] text-[var(--ac-ink-muted)] leading-snug mt-0.5 line-clamp-2">
                            {entry.subtitle}
                          </p>
                        </div>
                      </div>
                      {active ? (
                        <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-[var(--ac-accent)] text-[var(--ac-accent-ink)] shrink-0">
                          Activo
                        </span>
                      ) : (
                        <span className="text-[10px] font-medium px-2 py-0.5 rounded-full bg-[var(--ac-surface)] text-[var(--ac-ink-muted)] border border-[var(--ac-border)] shrink-0">
                          {entry.categoryLabel}
                        </span>
                      )}
                    </div>
                  </button>
                );
              })}
            </div>

            {/* Material You seed color */}
            <div className="pt-4 border-t border-[var(--ac-border)] flex flex-wrap items-center justify-between gap-3">
              <div>
                <p className="text-xs font-semibold text-[var(--ac-ink)]">Color semilla Material You</p>
                <p className="text-[11px] text-[var(--ac-ink-muted)]">
                  En Android 12+ toma los colores de tu fondo de pantalla automáticamente; en la vista previa web puedes elegir el color semilla en vivo.
                </p>
              </div>
              <div className="flex items-center gap-2">
                <input
                  type="color"
                  aria-label="Color semilla Material You"
                  value={state.theme.seedColor}
                  onChange={(e) =>
                    setState((prev) => ({
                      ...prev,
                      useV4ExpressiveTheme: false,
                      activeCustomThemeId: null,
                      theme: { ...prev.theme, id: 'material-you', seedColor: e.target.value },
                    }))
                  }
                  className="h-9 w-14 rounded-lg border border-[var(--ac-border)] bg-transparent cursor-pointer"
                />
                <span className="font-mono-tabular text-xs text-[var(--ac-ink)]">{state.theme.seedColor}</span>
              </div>
            </div>

            {/* Material You Switches */}
            <div className="pt-4 border-t border-[var(--ac-border)] grid grid-cols-1 md:grid-cols-3 gap-x-6 gap-y-2">
              <AtlasSwitch
                id="sw-oled"
                checked={Boolean(state.oledBlackEnabled)}
                onChange={(checked) =>
                  setState((prev) => ({
                    ...prev,
                    oledBlackEnabled: checked,
                    darkModePreference: checked ? 'dark' : prev.darkModePreference,
                  }))
                }
                label={state.uxMode === 'principiante' ? 'Negro profundo' : 'Negro puro OLED'}
                description="Negro puro para ahorrar energía en pantallas compatibles."
              />
              <AtlasSwitch
                id="sw-adaptive"
                checked={Boolean(state.adaptiveAccentEnabled ?? true)}
                onChange={(checked) => setState((prev) => ({ ...prev, adaptiveAccentEnabled: checked }))}
                label="Acento adaptativo"
                description="Ajusta énfasis según estado y alertas."
              />
              <AtlasSwitch
                id="sw-contrast"
                checked={Boolean(state.highContrastEnabled)}
                onChange={(checked) => setState((prev) => ({ ...prev, highContrastEnabled: checked }))}
                label="Alto contraste"
                description="Lectura WCAG AAA y bordes reforzados."
              />
            </div>

            <div className="pt-3 border-t border-[var(--ac-border)] flex items-center justify-between gap-3">
              <div>
                <p className="text-xs font-semibold text-[var(--ac-ink)]">Frases diarias, consejos y datos curiosos</p>
                <p className="text-[11px] text-[var(--ac-ink-muted)]">
                  Muestra una frase corta local al abrir la app o cambiar de pestaña.
                </p>
              </div>
              <AtlasSwitch
                checked={state.dailyPhrasesEnabled ?? true}
                onChange={(checked) => setState((prev) => ({ ...prev, dailyPhrasesEnabled: checked }))}
                label="Frases diarias"
              />
            </div>

            {/* Unified Escala de interfaz (replaces separate corner radius & font scale sliders) */}
            <div className="pt-4 border-t border-[var(--ac-border)] space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <p className="text-xs font-semibold text-[var(--ac-ink)]">Escala de interfaz</p>
                  <p className="text-[11px] text-[var(--ac-ink-muted)]">
                    Un único control coherente que ajusta tipografía y radios de esquina en toda la app.
                  </p>
                </div>
                <span className="font-mono-tabular text-xs font-semibold text-[var(--ac-accent)]">
                  {activeUiScale.toFixed(2)}x
                </span>
              </div>
              <input
                type="range"
                aria-label="Escala de interfaz"
                min={0.85}
                max={1.25}
                step={0.05}
                value={activeUiScale}
                onChange={(e) => {
                  const val = Number(e.target.value);
                  setState((prev) => ({
                    ...prev,
                    uiScale: val,
                    theme: { ...prev.theme, fontScale: val },
                  }));
                }}
                className="w-full accent-[var(--ac-accent)]"
              />
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="flex gap-1.5">
                  {[0.85, 1.0, 1.15, 1.25].map((preset) => (
                    <button
                      key={preset}
                      type="button"
                      onClick={() =>
                        setState((prev) => ({
                          ...prev,
                          uiScale: preset,
                          theme: { ...prev.theme, fontScale: preset },
                        }))
                      }
                      className={`px-2.5 py-1 text-xs font-mono-tabular rounded-lg border ac-focus ${
                        Math.abs(activeUiScale - preset) < 0.01
                          ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] text-[var(--ac-accent)] font-semibold'
                          : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)]'
                      }`}
                    >
                      {preset.toFixed(2)}x
                    </button>
                  ))}
                </div>

                <div className="flex items-center gap-2">
                  <span className="text-[11px] text-[var(--ac-ink-muted)]">Densidad:</span>
                  <div className="flex gap-1 p-0.5 ac-surface-muted">
                    {([
                      { id: 'compact', label: 'Compacta' },
                      { id: 'comfortable', label: 'Normal' },
                      { id: 'spacious', label: 'Amplia' },
                    ] as { id: UiDensity; label: string }[]).map((d) => (
                      <button
                        key={d.id}
                        type="button"
                        onClick={() => setState((prev) => ({ ...prev, uiDensity: d.id }))}
                        className={`px-2 py-1 text-[11px] font-medium rounded-md ac-focus ${
                          (state.uiDensity ?? 'comfortable') === d.id
                            ? 'bg-[var(--ac-surface)] shadow-sm text-[var(--ac-ink)]'
                            : 'text-[var(--ac-ink-muted)]'
                        }`}
                      >
                        {d.label}
                      </button>
                    ))}
                  </div>
                </div>
              </div>
            </div>

            {/* Redesigned Orbital Core Logo & 6 Launcher Icon Variants (zero truncation gallery) */}
            <div className="pt-4 border-t border-[var(--ac-border)] space-y-3">
              <div className="flex flex-wrap items-start justify-between gap-2">
                <div>
                  <p className="text-xs font-bold text-[var(--ac-ink)]">Icono de Atlas Core</p>
                  <p className="text-[11px] text-[var(--ac-ink-muted)]">
                    En la app Android cambia el icono en tu pantalla de inicio. En la vista previa web actualiza el emblema del encabezado y la pestaña.
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => {
                    setState((prev) => ({ ...prev, launcherIconId: DEFAULT_LAUNCHER_ICON_ID }));
                    pushToast('Icono restaurado al original «Esmeralda Atlas».', 'ok');
                  }}
                  className="ac-btn-secondary px-3 py-1.5 text-xs font-medium inline-flex items-center gap-1.5 ac-focus"
                >
                  <RotateCcw className="w-3.5 h-3.5" />
                  Original
                </button>
              </div>
              <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
                {LAUNCHER_ICON_VARIANTS.map((variant) => {
                  const selected = activeIcon.id === variant.id;
                  return (
                    <button
                      key={variant.id}
                      type="button"
                      onClick={() => {
                        setState((prev) => ({ ...prev, launcherIconId: variant.id }));
                        pushToast(`Icono «${variant.label}» seleccionado.`, 'ok');
                      }}
                      className={`ac-bento-sculpted p-3.5 text-left flex items-start gap-3.5 ac-focus ${
                        selected
                          ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] ring-1 ring-[var(--ac-accent)]'
                          : 'bg-[var(--ac-surface-2)]'
                      }`}
                    >
                      <AtlasMark variantId={variant.id} size={48} className="mt-0.5" />
                      <div className="min-w-0 flex-1 space-y-1">
                        <div className="flex flex-wrap items-center justify-between gap-1.5">
                          <p className="font-display text-xs font-bold leading-snug text-[var(--ac-ink)]">
                            {variant.label}
                          </p>
                          {selected && (
                            <span className="text-[10px] font-bold px-2 py-0.5 rounded-[10px_5px_10px_5px] bg-[var(--ac-accent)] text-[var(--ac-accent-ink)] shrink-0">
                              Activo
                            </span>
                          )}
                        </div>
                        <p className="text-[11px] text-[var(--ac-ink-muted)] leading-snug">
                          {variant.subtitle}
                        </p>
                      </div>
                    </button>
                  );
                })}
              </div>
            </div>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
            <div className="lg:col-span-7 ac-surface p-6 space-y-5">
              <h2 className="font-display text-lg font-semibold">Guardar y compartir tema</h2>

              <div className="pt-4 border-t border-[var(--ac-border)] flex flex-col sm:flex-row gap-2">
                <input
                  type="text"
                  value={customThemeName}
                  onChange={(e) => setCustomThemeName(e.target.value)}
                  placeholder="Nombre de tu tema"
                  className="flex-1 px-3 py-2 text-sm rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
                />
                <button
                  type="button"
                  onClick={handleSaveCustomTheme}
                  className="ac-btn-primary px-4 py-2 text-xs font-medium min-h-[40px] inline-flex items-center justify-center gap-1.5 ac-focus"
                >
                  <Save className="w-3.5 h-3.5" />
                  Guardar tema
                </button>
                <button
                  type="button"
                  onClick={handleExportTheme}
                  className="ac-btn-secondary px-4 py-2 text-xs font-medium min-h-[40px] inline-flex items-center justify-center gap-1.5 ac-focus"
                >
                  <Download className="w-3.5 h-3.5" />
                  {state.uxMode === 'principiante' ? 'Exportar' : 'JSON'}
                </button>
              </div>

              <div className="pt-4 border-t border-[var(--ac-border)] space-y-2.5">
                <div className="flex items-center gap-2">
                  <QrCode className="w-4 h-4 text-[var(--ac-accent)]" />
                  <p className="text-xs font-semibold">
                    {state.uxMode === 'principiante' ? 'Compartir tema con código' : 'Compartir tema vía QR (`atlascore-theme://v1/`)'}
                  </p>
                </div>
                <div className="flex flex-col sm:flex-row gap-2">
                  <input
                    type="text"
                    value={qrPayload}
                    onChange={(e) => setQrPayload(e.target.value)}
                    placeholder={state.uxMode === 'principiante' ? 'Pega aquí el código del tema' : 'atlascore-theme://v1/carbon|#34BFA4|dark|1.00|expressive'}
                    className="flex-1 px-3 py-2 text-xs font-mono-tabular rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
                  />
                  <button
                    type="button"
                    onClick={handleGenerateQrPayload}
                    className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[38px] whitespace-nowrap ac-focus"
                  >
                    {state.uxMode === 'principiante' ? 'Crear código' : 'Generar QR'}
                  </button>
                  <button
                    type="button"
                    onClick={handleImportQrPayload}
                    className="ac-btn-primary px-3 py-2 text-xs font-medium min-h-[38px] whitespace-nowrap ac-focus"
                  >
                    {state.uxMode === 'principiante' ? 'Usar código' : 'Importar QR'}
                  </button>
                </div>
              </div>
            </div>

            <div className="lg:col-span-5 ac-surface p-6 space-y-3">
              <h2 className="font-display text-lg font-semibold">Mis temas guardados ({state.customThemes.length})</h2>
              {state.customThemes.length === 0 ? (
                <p className="text-xs text-[var(--ac-ink-muted)] py-4">
                  {state.uxMode === 'principiante'
                    ? 'Guarda tu combinación de colores favorita en un toque o pega un código compartido.'
                    : 'Guarda tu combinación de acento, blur y radio en un toque o impórtala por QR desde el APK.'}
                </p>
              ) : (
                <ul className="divide-y divide-[var(--ac-border)]">
                  {state.customThemes.map((ct) => {
                    const isCustomActive = (state.useV4ExpressiveTheme === false) && state.activeCustomThemeId === ct.customId;
                    return (
                      <li key={ct.customId} className="py-3 flex items-center justify-between gap-2">
                        <button
                          type="button"
                          onClick={() =>
                            setState((prev) => ({
                              ...prev,
                              useV4ExpressiveTheme: false,
                              activeCustomThemeId: ct.customId,
                              darkModePreference: ct.isDark ? 'dark' : 'light',
                              theme: { ...ct },
                            }))
                          }
                          className="flex items-center gap-3 min-w-0 text-left"
                        >
                          <span
                            className="w-8 h-8 rounded-lg border border-black/10 shrink-0"
                            style={{ backgroundColor: ct.seedColor }}
                          />
                          <div className="min-w-0">
                            <div className="flex items-center gap-2">
                              <p className="text-sm font-medium truncate">{ct.name}</p>
                              {isCustomActive && (
                                <span className="text-[10px] font-semibold px-2 py-0.5 rounded-full bg-[var(--ac-accent)] text-[var(--ac-accent-ink)] shrink-0">
                                  Activo
                                </span>
                              )}
                            </div>
                            <p className="text-[11px] font-mono-tabular text-[var(--ac-ink-muted)]">{ct.seedColor}</p>
                          </div>
                        </button>
                      <div className="flex items-center gap-1">
                        <button
                          type="button"
                          onClick={() => {
                            const dup: CustomTheme = {
                              ...ct,
                              customId: `ct_${Date.now()}`,
                              name: `${ct.name} (copia)`,
                              createdAt: new Date().toISOString(),
                            };
                            setState((prev) => ({ ...prev, customThemes: [dup, ...prev.customThemes] }));
                          }}
                          className="p-2 hover:bg-[var(--ac-surface-2)] rounded"
                          aria-label="Duplicar tema"
                        >
                          <Copy className="w-3.5 h-3.5" />
                        </button>
                        <button
                          type="button"
                          onClick={() =>
                            setState((prev) => ({
                              ...prev,
                              customThemes: prev.customThemes.filter((x) => x.customId !== ct.customId),
                            }))
                          }
                          className="p-2 text-[var(--ac-danger)] hover:bg-[var(--ac-danger-soft)] rounded"
                          aria-label="Eliminar tema"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    </li>
                  );
                })}
              </ul>
              )}
            </div>
          </div>
        </div>
      )}

      {tab === 'permisos' && (
        <div className="space-y-6">
          <OemAndDhizukuPanel />
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <div className="ac-surface p-6 space-y-4">
              <div className="flex items-center gap-2">
                <ShieldCheck className="w-4 h-4 text-[var(--ac-accent)]" />
                <h2 className="font-display text-lg font-semibold">
                  {state.uxMode === 'principiante' ? 'Permiso permanente tras reiniciar' : 'WRITE_SECURE_SETTINGS (permanente)'}
                </h2>
              </div>
              <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
                {state.uxMode === 'principiante'
                  ? 'Permite que tus ajustes seguros sigan funcionando incluso después de reiniciar el teléfono, sin tener que repetir el permiso cada vez.'
                  : 'Conceder `WRITE_SECURE_SETTINGS` permite que `Settings.Global` y `Settings.Secure` funcionen incluso si reinicias el teléfono y Shizuku aún no se ha reactivado.'}
              </p>
              <div className="ac-surface-muted p-3.5 space-y-1 text-xs">
                <p>
                  {state.uxMode === 'principiante' ? 'Permiso permanente:' : 'Estado WRITE_SECURE_SETTINGS:'}{' '}
                  <strong className={state.hasWriteSecureSettings ? 'text-[var(--ac-ok)]' : 'text-[var(--ac-warn)]'}>
                    {state.hasWriteSecureSettings ? 'Concedido' : 'Pendiente'}
                  </strong>
                </p>
              </div>
              <div className="flex flex-wrap gap-2">
                <button
                  type="button"
                  onClick={() =>
                    executePsevj({
                      action: 'Conceder WRITE_SECURE_SETTINGS vía Shizuku',
                      moduleId: 'atlas.privileges',
                      command: 'pm grant com.atlascore.android android.permission.WRITE_SECURE_SETTINGS',
                      risk: 'Normal',
                      requiresUid2000: true,
                      reversible: false,
                      beforeValue: state.hasWriteSecureSettings,
                      afterValue: true,
                      apply: (s) => ({ ...s, hasWriteSecureSettings: true }),
                    })
                  }
                  className="ac-btn-primary px-4 py-2 text-xs font-medium min-h-[40px] ac-focus"
                >
                  Conceder con Shizuku (1 toque)
                </button>
                <button
                  type="button"
                  onClick={() => {
                    navigator.clipboard?.writeText(adbWssCommand);
                    pushToast('Comando ADB copiado al portapapeles.', 'ok');
                  }}
                  className="ac-btn-secondary px-4 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 ac-focus"
                >
                  <Copy className="w-3.5 h-3.5" />
                  Copiar ADB
                </button>
              </div>
              <pre className="p-3 ac-surface-muted font-mono-tabular text-[11px] overflow-x-auto">{adbWssCommand}</pre>
            </div>

            <div className="ac-surface p-6 space-y-4">
              <h2 className="font-display text-lg font-semibold">Compatibilidad universal (API 29–36 / OEM)</h2>
              <p className="text-xs text-[var(--ac-ink-muted)]">
                APK compatible con arm64-v8a / armeabi-v7a / x86_64 y Android 10–16. Lectura honesta por fabricante:
              </p>
              <ul className="divide-y divide-[var(--ac-border)] text-xs">
                {OEM_COMPAT_MATRIX.map((row) => (
                  <li key={row.oem} className="py-2.5 space-y-0.5">
                    <p className="font-semibold">{row.oem}</p>
                    <p className="text-[var(--ac-ink-muted)] leading-snug">{row.note}</p>
                  </li>
                ))}
              </ul>
            </div>
          </div>

          {/* Batería Sin restricciones + Auditoría de 6 permisos reales */}
          <div className="ac-surface p-6 space-y-4">
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div className="space-y-1">
                <h2 className="font-display text-lg font-semibold">Permisos declarados (solo necesarios) y Batería</h2>
                <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
                  Atlas Core elimina micrófono, Bluetooth cercano, ubicación, cámara, contactos y SMS porque no los necesita. El botón de batería abre exactamente{' '}
                  <span className="font-mono-tabular">ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS</span> para esta app (con respaldo al panel general) y comprueba el estado real al volver.
                </p>
              </div>
              <button
                type="button"
                onClick={() =>
                  pushToast(
                    'En Android abre ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS (package:com.atlascore.android) y reevalúa el estado antes/después al volver.',
                    'info',
                  )
                }
                className="ac-btn-primary px-4 py-2 text-xs font-semibold min-h-[38px] shrink-0 ac-focus"
              >
                Batería «Sin restricciones»
              </button>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
              {AUDITED_ANDROID_PERMISSIONS.map((perm) => (
                <div
                  key={perm.id}
                  className="p-4 rounded-[14px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] flex flex-col justify-between gap-2.5"
                >
                  <div className="space-y-1">
                    <div className="flex items-start justify-between gap-2">
                      <h3 className="text-xs font-semibold text-[var(--ac-ink)]">{perm.title}</h3>
                      <span className="text-[10px] font-mono-tabular px-2 py-0.5 rounded-full border border-[var(--ac-border)] text-[var(--ac-ink-muted)] shrink-0">
                        Solo en Android
                      </span>
                    </div>
                    <p className="text-[11px] text-[var(--ac-ink-muted)] leading-snug">{perm.reason}</p>
                    <p className="text-[11px] text-[var(--ac-ink)]">
                      Cuándo se pide: <span className="text-[var(--ac-ink-muted)]">{perm.whenRequested}</span>
                    </p>
                    {state.uxMode !== 'principiante' && (
                      <p className="text-[10px] font-mono-tabular text-[var(--ac-accent)] break-all">
                        {perm.permissionName} · {perm.settingsRoute}
                      </p>
                    )}
                  </div>
                  <button
                    type="button"
                    onClick={() => pushToast(`Ruta Android (${perm.title}): ${perm.settingsRoute}.`, 'info')}
                    className="ac-btn-secondary px-3 py-1.5 text-[11px] font-semibold w-fit ac-focus"
                  >
                    Abrir ajuste correcto (Android)
                  </button>
                </div>
              ))}
            </div>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <div className="ac-surface p-6 space-y-3">
              <div className="flex items-center gap-2">
                <ShieldCheck className="w-4 h-4 text-[var(--ac-accent)]" />
                <h2 className="font-display text-lg font-semibold">Política de Privacidad (PRIVACY.md)</h2>
              </div>
              <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
                {state.uxMode === 'principiante'
                  ? 'Atlas Core funciona sin cuentas obligatorias, sin anuncios y sin enviarte publicidad. Todo se guarda protegido dentro de tu teléfono.'
                  : 'Atlas Core funciona sin cuentas obligatorias, sin telemetría, sin analítica ni publicidad. Todo el estado se guarda localmente en tu dispositivo (AES-256-GCM en el diario y respaldos).'}
              </p>
              <ul className="space-y-1.5 text-xs text-[var(--ac-ink)] list-disc list-inside leading-relaxed">
                {state.uxMode === 'principiante' ? (
                  <>
                    <li><strong>Detección automática de juegos:</strong> solo mira qué aplicación abres, nunca lee tus mensajes ni contenido.</li>
                    <li><strong>Bloqueador de red local:</strong> trabaja dentro de tu teléfono sin mandar tus datos a servidores externos.</li>
                    <li><strong>Permisos protegidos:</strong> solo realiza acciones seguras aprobadas con copia previa.</li>
                    <li><strong>Privacidad en informes:</strong> oculta automáticamente tu dirección de filtro y claves si exportas un diagnóstico.</li>
                  </>
                ) : (
                  <>
                    <li><strong>Accesibilidad Zero-Touch:</strong> `canRetrieveWindowContent="false"`; solo lee el nombre del paquete al abrir/cerrar apps.</li>
                    <li><strong>VPN Firewall local dual-stack (10.0.0.2/32 + fd00:4154::2/128, rutas 0.0.0.0/0 y ::/0):</strong> sumidero offline en el propio equipo; no envía tráfico a servidores externos.</li>
                    <li><strong>Shizuku / UID 2000:</strong> únicamente ejecuta comandos validados en la Allowlist con snapshot previo y rollback.</li>
                    <li><strong>DNS e informes:</strong> tu hostname DNS y posibles claves se enmascaran y redactan en exportaciones de diagnóstico.</li>
                  </>
                )}
              </ul>
            </div>

            <div className="ac-surface p-6 space-y-3 border border-[var(--ac-warn)]/40">
              <div className="flex items-center gap-2">
                <AlertTriangle className="w-4 h-4 text-[var(--ac-warn)]" />
                <h2 className="font-display text-lg font-semibold">
                  {state.uxMode === 'principiante' ? 'Cuidados y responsabilidades' : 'Riesgos, UID 2000 y Descargo'}
                </h2>
              </div>
              <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
                {state.uxMode === 'principiante'
                  ? 'Algunos ajustes modifican opciones reales de Android. Atlas Core revisa la temperatura y guarda una copia antes de cambiar algo, pero cada marca de teléfono responde distinto.'
                  : 'Shizuku / ADB (UID 2000) modifica ajustes reales del sistema Android. Aunque Atlas Core aplica P-S-E-V-J (Pre-check, Snapshot, Execute, Verify, Journal), guardas térmicas y rollback automático, cada OEM (Honor, HyperOS, One UI) responde de forma distinta.'}
              </p>
              <ul className="space-y-1 text-xs text-[var(--ac-ink)] list-disc list-inside">
                {state.uxMode === 'principiante' ? (
                  <>
                    <li><strong>Seguro:</strong> velocidad visual, ahorro de Wi-Fi y revisión (fáciles de deshacer).</li>
                    <li><strong>Normal:</strong> fluidez, filtro de internet y tamaño de pantalla (con copia previa).</li>
                    <li><strong>Avanzado / Experto:</strong> limpieza profunda de almacenamiento y pausa de apps (te pide confirmación).</li>
                  </>
                ) : (
                  <>
                    <li><strong>Seguro:</strong> animaciones, Wi-Fi throttle, lectura y diagnóstico (reversibles).</li>
                    <li><strong>Normal:</strong> Hz, DNS privado, GameManager y wm size/density (snapshot previo).</li>
                    <li><strong>Avanzado / Experto:</strong> `fstrim`, ART `bg-dexopt`, congelación de paquetes o SystemUI (confirmación explícita).</li>
                  </>
                )}
              </ul>
              <p className="text-[11px] text-[var(--ac-ink-muted)] pt-1">
                {state.uxMode === 'principiante'
                  ? 'Si notas algo extraño, usa «Deshacer» en el Diario o activa el Modo Banco.'
                  : 'Software provisto «tal cual» sin garantía implícita. Usa siempre el rollback del Diario o el Modo Banco / Emergencia si notas comportamientos inesperados.'}
              </p>
            </div>
          </div>
        </div>
      )}

      {tab === 'idioma' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <div className="ac-surface p-6 space-y-4">
            <h2 className="font-display text-lg font-semibold">Idioma de la interfaz</h2>
            <div className="flex gap-2">
              {([
                { id: 'es', label: 'Español' },
                { id: 'en', label: 'English' },
              ] as const).map((l) => (
                <button
                  key={l.id}
                  type="button"
                  onClick={() => setState((prev) => ({ ...prev, locale: l.id }))}
                  className={`flex-1 py-3 text-sm font-medium rounded-[var(--ac-radius-sm)] border min-h-[44px] ac-focus ${
                    state.locale === l.id
                      ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                      : 'border-[var(--ac-border)]'
                  }`}
                >
                  {l.label}
                </button>
              ))}
            </div>
            <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
              Soporte preparado para escala de fuente (0.85x–1.30x), TalkBack, navegación RTL y pantallas plegables/tablet.
            </p>
          </div>

          <div className="ac-surface p-6 space-y-3">
            <div className="flex items-center gap-2">
              <Languages className="w-4 h-4 text-[var(--ac-accent)]" />
              <h2 className="font-display text-lg font-semibold">Traductor universal</h2>
            </div>
            <textarea
              rows={2}
              value={srcText}
              onChange={(e) => setSrcText(e.target.value)}
              className="w-full px-3 py-2 text-sm rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
            />
            <div className="flex flex-wrap gap-2 items-center">
              <select
                value={targetLang}
                onChange={(e) => setTargetLang(e.target.value as 'en' | 'es' | 'pt' | 'fr')}
                className="px-3 py-2 text-xs rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] min-h-[38px]"
              >
                <option value="en">Inglés</option>
                <option value="es">Español</option>
                <option value="pt">Portugués</option>
                <option value="fr">Francés</option>
              </select>
              <button
                type="button"
                onClick={handleLocalTranslate}
                className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[38px] ac-focus"
              >
                Glosario local
              </button>
              <button
                type="button"
                onClick={() => setConfirmOnlineTranslate(true)}
                className="ac-btn-primary px-3.5 py-2 text-xs font-medium min-h-[38px] ac-focus"
              >
                Traducir en línea
              </button>
            </div>
            {translated && (
              <div className="p-3 ac-surface-muted text-sm">{translated}</div>
            )}
          </div>
        </div>
      )}

      {tab === 'respaldo' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <div className="ac-surface p-6 space-y-4">
            <h2 className="font-display text-lg font-semibold">
              {state.uxMode === 'principiante' ? 'Copia de seguridad protegida' : 'Respaldo cifrado AES-256-GCM'}
            </h2>
            <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
              {state.uxMode === 'principiante'
                ? 'Tu copia se guarda protegida y verificada para que nadie pueda abrirla sin tu permiso. La contraseña es opcional.'
                : 'PBKDF2 (120 000 iteraciones) + AES-256-GCM + verificación SHA-256. Contraseña opcional.'}
            </p>
            <div>
              <label className="block text-xs text-[var(--ac-ink-muted)] mb-1">Contraseña de cifrado (opcional)</label>
              <input
                type="password"
                value={backupPass}
                onChange={(e) => setBackupPass(e.target.value)}
                placeholder="Dejar vacío usa clave local de vista previa"
                className="w-full px-3 py-2 text-sm rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
              />
            </div>
            <div className="flex flex-wrap gap-3">
              <button
                type="button"
                onClick={handleCreateBackup}
                className="ac-btn-primary px-4 py-2.5 text-sm font-medium min-h-[42px] inline-flex items-center gap-2 ac-focus"
              >
                <Download className="w-4 h-4" />
                Crear respaldo cifrado
              </button>
              <label className="ac-btn-secondary px-4 py-2.5 text-sm font-medium min-h-[42px] inline-flex items-center gap-2 cursor-pointer">
                <Upload className="w-4 h-4" />
                Importar / migrar
                <input type="file" accept=".json" onChange={handleImportBackupFile} className="hidden" />
              </label>
            </div>
            {state.lastBackupAt && (
              <p className="text-xs text-[var(--ac-ink-muted)]">
                Último respaldo: {new Date(state.lastBackupAt).toLocaleString()}
              </p>
            )}
            <label className="flex items-center justify-between pt-2 border-t border-[var(--ac-border)] text-xs cursor-pointer">
              <span>Respaldo automático programado (APK)</span>
              <input
                type="checkbox"
                checked={state.autoBackupEnabled}
                onChange={(e) => setState((prev) => ({ ...prev, autoBackupEnabled: e.target.checked }))}
                className="h-4 w-4 accent-[var(--ac-accent)]"
              />
            </label>
          </div>

          <div className="ac-surface p-6 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="font-display text-lg font-semibold">Actualizaciones y Changelog (v{APP_VERSION})</h2>
              <button
                type="button"
                disabled={updateState.status === 'checking'}
                onClick={handleCheckUpdates}
                className="ac-btn-primary px-3 py-1.5 text-xs font-medium min-h-[36px] inline-flex items-center gap-1.5 disabled:opacity-60 ac-focus"
              >
                <RefreshCw className={`w-3.5 h-3.5 ${updateState.status === 'checking' ? 'animate-spin' : ''}`} />
                {updateState.status === 'checking' ? 'Consultando GitHub…' : 'Comprobar actualizaciones'}
              </button>
            </div>

            {updateState.status === 'up_to_date' && (
              <p className="text-xs p-3 rounded-[var(--ac-radius-sm)] border border-[var(--ac-ok)] bg-[var(--ac-ok-soft)]">
                Al día: estás en v{updateState.currentVersion} (última release publicada: v{updateState.latestVersion}).
              </p>
            )}
            {updateState.status === 'update_available' && (
              <div className="text-xs p-3 rounded-[var(--ac-radius-sm)] border border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] space-y-1.5">
                <p className="font-semibold">
                  Nueva versión disponible: v{updateState.latestVersion} (actual: v{APP_VERSION})
                </p>
                {updateState.notesPreview && (
                  <p className="text-[var(--ac-ink-muted)] line-clamp-3">{updateState.notesPreview}</p>
                )}
                <a
                  href={updateState.releaseUrl}
                  target="_blank"
                  rel="noreferrer"
                  className="inline-flex items-center gap-1 font-medium text-[var(--ac-accent)] hover:underline"
                >
                  Abrir release en GitHub (sin descarga silenciosa)
                  <ExternalLink className="w-3.5 h-3.5" />
                </a>
              </div>
            )}
            {updateState.status === 'no_releases' && (
              <p className="text-xs p-3 rounded-[var(--ac-radius-sm)] ac-surface-muted text-[var(--ac-ink-muted)]">
                No hay releases públicas todavía en Price627-SAS/atlas-core-android. Versión local: v{APP_VERSION}.
              </p>
            )}
            {updateState.status === 'error' && (
              <p className="text-xs p-3 rounded-[var(--ac-radius-sm)] border border-[var(--ac-warn)] bg-[var(--ac-warn-soft)]">
                {updateState.message}
              </p>
            )}

            <div className="flex flex-wrap gap-1.5">
              {(['Canary', 'Alfa', 'Beta', 'Estable'] as UpdateChannel[]).map((ch) => (
                <button
                  key={ch}
                  type="button"
                  onClick={() => setState((prev) => ({ ...prev, updateChannel: ch }))}
                  className={`px-3 py-1.5 text-xs font-medium rounded-[var(--ac-radius-sm)] border min-h-[36px] ac-focus ${
                    state.updateChannel === ch
                      ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                      : 'border-[var(--ac-border)]'
                  }`}
                >
                  {ch}
                </button>
              ))}
            </div>
            <ul className="divide-y divide-[var(--ac-border)] text-xs max-h-80 overflow-y-auto pr-1">
              {activeChangelog.map((c) => (
                <li key={c.code} className="py-2.5 space-y-0.5">
                  <p className="font-mono-tabular font-semibold">
                    {c.channel} · v{c.version} ({c.code}) · {c.date}
                  </p>
                  <p className="text-[var(--ac-ink-muted)]">{humanizeForBeginners(c.notes, state.uxMode === 'principiante')}</p>
                  {state.uxMode !== 'principiante' && (
                    <p className="font-mono-tabular text-[10px] text-[var(--ac-ink-muted)]">SHA-256: {c.sha256}</p>
                  )}
                </li>
              ))}
            </ul>
            <p className="text-[11px] text-[var(--ac-ink-muted)]">
              {state.uxMode === 'principiante'
                ? 'Por seguridad de Android, para volver a una versión anterior debes restaurar tus datos e instalar esa versión firmada. Nunca se descarga nada sin tu permiso.'
                : 'Android impide bajar de versionCode: el rollback de update consiste en restaurar datos e instalar la versión previa firmada. Nunca se descargan APKs en segundo plano.'}
            </p>
          </div>
        </div>
      )}

      {tab === 'creditos' && (
        <div className="space-y-6">
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            {/* John Credit */}
            <div className="ac-surface p-6 space-y-3">
              <div className="flex items-center gap-3">
                <div className="w-10 h-10 rounded-full bg-[var(--ac-accent-soft)] text-[var(--ac-accent)] flex items-center justify-center font-display font-bold text-lg">
                  J
                </div>
                <div>
                  <h2 className="font-display text-lg font-semibold">John</h2>
                  <p className="text-xs text-[var(--ac-ink-muted)]">Creador y Arquitecto Principal de Atlas Core</p>
                </div>
              </div>
              <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
                Diseñador de la arquitectura reactiva PSEVJ, creador del motor de temas Material 3 Expressive,
                de las guardas térmicas preventivas y del sistema de control granular de rendimiento y ahorro.
              </p>
              <div className="pt-2 border-t border-[var(--ac-border)] flex flex-wrap gap-2 text-[11px] font-mono-tabular">
                <span className="px-2 py-0.5 rounded bg-[var(--ac-surface-2)]">Arquitectura PSEVJ</span>
                <span className="px-2 py-0.5 rounded bg-[var(--ac-surface-2)]">Material 3 Expressive</span>
                <span className="px-2 py-0.5 rounded bg-[var(--ac-surface-2)]">Guardas térmicas</span>
              </div>
            </div>

          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <div className="ac-surface p-6 space-y-3">
              <h2 className="font-display text-lg font-semibold">Código abierto y licencias</h2>
              <ul className="divide-y divide-[var(--ac-border)] text-xs">
                {OSS_SBOM.map((item) => (
                  <li key={item.name} className="py-2 flex items-center justify-between gap-2">
                    <span className="font-medium">
                      {item.name} <span className="font-mono-tabular text-[var(--ac-ink-muted)]">{item.version}</span>
                    </span>
                    <span className="text-[var(--ac-ink-muted)] font-mono-tabular">{item.license}</span>
                  </li>
                ))}
              </ul>
            </div>

            <div className="ac-surface p-6 flex flex-col justify-between gap-4">
              <div className="space-y-2">
                <h2 className="font-display text-lg font-semibold">Atlas Core v{APP_VERSION}</h2>
                <p className="text-sm font-medium">Price627-SAS · <span className="font-mono-tabular text-xs">com.atlascore.android</span></p>
                <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
                  «Tu equipo, en su mejor punto.» Desarrollado y mantenido por John para Price627-SAS.
                  Sin cuentas obligatorias, sin telemetría intrusiva y sin publicidad.
                </p>
                <p className="text-xs font-mono-tabular text-[var(--ac-ink-muted)]">
                  Repo: Price627-SAS/atlas-core-android · docs/ATLAS_CORE_SPEC.md
                </p>
              </div>
              <button
                type="button"
                onClick={() => setConfirmFullReset(true)}
                className="ac-btn-secondary px-4 py-2 text-xs font-medium min-h-[40px] w-fit inline-flex items-center gap-1.5 text-[var(--ac-danger)] ac-focus"
              >
                <RotateCcw className="w-3.5 h-3.5" />
                Restablecer estado local (No se puede deshacer)
              </button>
            </div>
          </div>
        </div>
      )}

      <ConfirmModal
        open={confirmFullReset}
        title="Restablecer todo Atlas Core (No se puede deshacer)"
        description="Se restaurarán temas, perfiles, listas editables, reglas de juegos y ajustes locales a valores de fábrica y se limpiará el estado guardado."
        warning="Esta acción no se puede deshacer. Si quieres conservar tu configuración, crea primero un respaldo en la pestaña Respaldo."
        requireSecondCheck
        secondCheckLabel="Entiendo que esta acción no se puede deshacer y borrará mi configuración local actual."
        confirmLabel="Restablecer de fábrica"
        danger
        onClose={() => setConfirmFullReset(false)}
        onConfirm={() => resetState()}
      />

      <ConfirmModal
        open={confirmOnlineTranslate}
        title="Confirmar traducción en línea"
        description="Se enviará únicamente el texto introducido al endpoint de traducción."
        confirmLabel="Traducir ahora"
        onClose={() => setConfirmOnlineTranslate(false)}
        onConfirm={handleOnlineTranslate}
      />

      <ConfirmModal
        open={Boolean(restorePreview)}
        title="Vista previa de restauración"
        description={restorePreview?.parsedPreview ?? ''}
        warning={restorePreview?.integrityOk ? 'Verificación SHA-256 completada. El estado actual será reemplazado con las claves seleccionadas.' : 'Atención: la firma SHA-256 no coincide.'}
        confirmLabel="Restaurar respaldo"
        danger={!restorePreview?.integrityOk}
        onClose={() => {
          setRestorePreview(null);
          setRestoreCandidate(null);
        }}
        onConfirm={() => {
          if (!restoreCandidate) return;
          setState((prev) => ({
            ...prev,
            ...(restoreCandidate.theme ? { theme: restoreCandidate.theme as ThemeConfig } : {}),
            ...(restoreCandidate.locale ? { locale: restoreCandidate.locale as typeof prev.locale } : {}),
            ...(restoreCandidate.settings ? { settings: { ...prev.settings, ...(restoreCandidate.settings as object) } } : {}),
          }));
          pushToast('Respaldo restaurado y verificado.', 'ok');
        }}
      />
    </div>
  );
}
