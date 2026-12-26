import React, { useState } from 'react';
import {
  AlertTriangle,
  ChevronDown,
  ChevronUp,
  Copy,
  Download,
  ExternalLink,
  Languages,
  QrCode,
  RefreshCw,
  RotateCcw,
  Save,
  ShieldCheck,
  Trash2,
  Upload,
} from 'lucide-react';
import { useAtlas, resolveUseDark } from '../core/AtlasContext';
import { OEM_COMPAT_MATRIX, OSS_SBOM, THEME_PRESETS, UPDATE_CHANGELOG, V4_PALETTES } from '../core/defaults';
import { decryptBackupBundle, encryptBackupBundle } from '../core/crypto';
import { LOCAL_GLOSSARY } from '../core/i18n';
import { APP_VERSION, checkLatestGitHubRelease, WebUpdateCheckResult } from '../core/updateChecker';
import { CustomTheme, DarkModePreference, RadiusPreset, ThemeConfig, UiDensity, UpdateChannel, UxMode } from '../types/atlas';
import { ConfirmModal } from './ConfirmModal';
import { OemAndDhizukuPanel } from './OemAndDhizukuPanel';
import { AUDITED_ANDROID_PERMISSIONS } from '../core/developerOptions';
import { humanizeForBeginners } from '../core/antiJargon';

export function SistemaView() {
  const { state, setState, resetState, executePsevj, pushToast } = useAtlas();
  const [tab, setTab] = useState<'temas' | 'permisos' | 'idioma' | 'respaldo' | 'creditos'>('temas');
  const [updateState, setUpdateState] = useState<WebUpdateCheckResult | { status: 'idle' } | { status: 'checking' }>({ status: 'idle' });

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

  const applyThemePreset = (t: ThemeConfig) => {
    setState((prev) => ({
      ...prev,
      useV4ExpressiveTheme: false,
      activeCustomThemeId: null,
      darkModePreference: t.id === 'material-you' ? prev.darkModePreference : t.isDark ? 'dark' : 'light',
      theme: { ...t, blurPx: prev.theme.blurPx, radius: prev.theme.radius, fontScale: prev.theme.fontScale },
    }));
  };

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
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight">Sistema</h1>
          <p className="text-sm text-[var(--ac-ink-muted)] mt-1">
            {state.uxMode === 'principiante'
              ? 'Personaliza el estilo visual, gestiona respaldos seguros y consulta los créditos oficiales de Atlas Core.'
              : '4 paletas Apex Singularity (v4.0), negro puro OLED, 9 presets clásicos, QR, permisos y respaldos.'}
          </p>
        </div>

        <div className="flex flex-wrap gap-1 p-1 ac-surface-muted w-fit">
          {([
            { id: 'temas', label: state.uxMode === 'principiante' ? 'Temas y colores' : 'Temas y QR' },
            { id: 'permisos', label: state.uxMode === 'principiante' ? 'Permisos del sistema' : 'Permisos y Compat' },
            { id: 'idioma', label: 'Idiomas' },
            { id: 'respaldo', label: 'Respaldo' },
            { id: 'creditos', label: 'Créditos' },
          ] as const).map((t) => (
            <button
              key={t.id}
              type="button"
              onClick={() => setTab(t.id)}
              className={`px-3 py-2 text-xs font-medium rounded-[calc(var(--ac-radius-sm)-2px)] min-h-[38px] whitespace-nowrap ac-focus ${
                tab === t.id ? 'bg-[var(--ac-surface)] shadow-sm' : 'text-[var(--ac-ink-muted)]'
              }`}
            >
              {t.label}
            </button>
          ))}
        </div>
      </div>

      {tab === 'temas' && (
        <div className="space-y-6">
          <div className="ac-surface p-5 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h2 className="font-display text-base font-semibold">
                  {state.uxMode === 'principiante' ? 'Colores y estilo visual' : 'Motor de temas Expressive (v4.0)'}
                </h2>
                <p className="text-xs text-[var(--ac-ink-muted)]">
                  {state.uxMode === 'principiante'
                    ? 'Elige una de las 4 paletas principales o selecciona tonos claros u oscuros.'
                    : 'Paletas exclusivas con soporte para negro puro OLED (#000000) y acento adaptativo.'}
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
                      }),
                    });
                  }}
                  className="ac-btn-secondary px-3 py-1.5 text-xs font-medium min-h-[34px] inline-flex items-center gap-1.5 ac-focus"
                >
                  <RotateCcw className="w-3.5 h-3.5" />
                  Restaurar tema de fábrica
                </button>
                <span className="text-[11px] font-mono-tabular text-[var(--ac-accent)]">v{APP_VERSION}</span>
              </div>
            </div>
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
              {V4_PALETTES.map((p) => {
                const isV4Active = (state.useV4ExpressiveTheme !== false) && !state.activeCustomThemeId;
                const active = isV4Active && ((state.v4Palette ?? 'apex_cyber') === p.id);
                const isDark = resolveUseDark(state.darkModePreference);
                const currentSubtitle = (isDark ? p.subtitleDark : p.subtitleLight) || p.subtitle;
                return (
                  <button
                    key={p.id}
                    type="button"
                    onClick={() => {
                      setState((prev) => ({
                        ...prev,
                        useV4ExpressiveTheme: true,
                        activeCustomThemeId: null,
                        v4Palette: p.id,
                      }));
                      pushToast(`Paleta aplicada: ${p.name}`, 'ok');
                    }}
                    className={`p-3.5 rounded-[var(--ac-radius-sm)] border text-left transition-all ac-focus ${
                      active
                        ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] ring-1 ring-[var(--ac-accent)]'
                        : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)] hover:border-[var(--ac-border-strong)]'
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2 mb-1.5">
                      <div className="flex items-center gap-2 min-w-0">
                        <span className="w-3.5 h-3.5 rounded-full shrink-0" style={{ background: p.primary }} />
                        <span className="w-2.5 h-2.5 rounded-full shrink-0" style={{ background: p.secondary }} />
                        <span className="text-xs font-semibold truncate">{p.name}</span>
                      </div>
                      {active && (
                        <span className="text-[10px] font-semibold px-2 py-0.5 rounded-full bg-[var(--ac-accent)] text-[var(--ac-accent-ink)] shrink-0">
                          Activo
                        </span>
                      )}
                    </div>
                    <p className="text-[11px] text-[var(--ac-ink-muted)] leading-snug">{currentSubtitle}</p>
                  </button>
                );
              })}
            </div>
            <div className="flex flex-wrap items-center justify-between gap-4 pt-2 border-t border-[var(--ac-border)]">
              <div className="flex flex-wrap gap-5">
                <label className="inline-flex items-center gap-2.5 text-xs cursor-pointer">
                  <input
                    type="checkbox"
                    checked={Boolean(state.oledBlackEnabled)}
                    onChange={(e) => setState((prev) => ({ ...prev, oledBlackEnabled: e.target.checked, darkModePreference: e.target.checked ? 'dark' : prev.darkModePreference }))}
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                  {state.uxMode === 'principiante' ? 'Negro profundo para ahorrar energía' : 'Negro puro OLED (#000000)'}
                </label>
                <label className="inline-flex items-center gap-2.5 text-xs cursor-pointer">
                  <input
                    type="checkbox"
                    checked={Boolean(state.adaptiveAccentEnabled ?? true)}
                    onChange={(e) => setState((prev) => ({ ...prev, adaptiveAccentEnabled: e.target.checked }))}
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                  Acento adaptativo por estado
                </label>
                <label className="inline-flex items-center gap-2.5 text-xs cursor-pointer">
                  <input
                    type="checkbox"
                    checked={Boolean(state.highContrastEnabled)}
                    onChange={(e) => setState((prev) => ({ ...prev, highContrastEnabled: e.target.checked }))}
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                  Alto Contraste (WCAG AAA)
                </label>
              </div>

              <div className="flex items-center gap-2">
                <span className="text-xs text-[var(--ac-ink-muted)]">Densidad visual:</span>
                <div className="flex gap-1 p-1 ac-surface-muted">
                  {([
                    { id: 'compact', label: 'Compacta' },
                    { id: 'comfortable', label: 'Normal' },
                    { id: 'spacious', label: 'Amplia' },
                  ] as { id: UiDensity; label: string }[]).map((d) => (
                    <button
                      key={d.id}
                      type="button"
                      onClick={() => setState((prev) => ({ ...prev, uiDensity: d.id }))}
                      className={`px-2.5 py-1 text-xs font-medium rounded-[calc(var(--ac-radius-sm)-2px)] min-h-[32px] ac-focus ${
                        (state.uiDensity ?? 'comfortable') === d.id ? 'bg-[var(--ac-surface)] shadow-sm' : 'text-[var(--ac-ink-muted)]'
                      }`}
                    >
                      {d.label}
                    </button>
                  ))}
                </div>
              </div>
            </div>
          </div>

          {/* Auto/Día/Noche + Principiante/Avanzado */}
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
            <div className="ac-surface p-5 flex flex-wrap items-center justify-between gap-3">
              <div>
                <h2 className="font-display text-base font-semibold">Auto tema (Día / Noche)</h2>
                <p className="text-xs text-[var(--ac-ink-muted)]">
                  Auto sigue el sistema o cambia a oscuro entre 19:00 y 06:59.
                </p>
              </div>
              <div className="flex gap-1 p-1 ac-surface-muted">
                {([
                  { id: 'auto', label: 'Auto' },
                  { id: 'light', label: 'Día' },
                  { id: 'dark', label: 'Noche' },
                ] as { id: DarkModePreference; label: string }[]).map((m) => (
                  <button
                    key={m.id}
                    type="button"
                    onClick={() => setState((prev) => ({ ...prev, darkModePreference: m.id }))}
                    className={`px-3 py-1.5 text-xs font-medium rounded-[calc(var(--ac-radius-sm)-2px)] min-h-[36px] ac-focus ${
                      state.darkModePreference === m.id ? 'bg-[var(--ac-surface)] shadow-sm' : 'text-[var(--ac-ink-muted)]'
                    }`}
                  >
                    {m.label}
                  </button>
                ))}
              </div>
            </div>

            <div className="ac-surface p-5 flex flex-wrap items-center justify-between gap-3">
              <div>
                <h2 className="font-display text-base font-semibold">Modo de interfaz</h2>
                <p className="text-xs text-[var(--ac-ink-muted)]">
                  Principiante prioriza seguridad guiada; Avanzado expone detalle técnico.
                </p>
              </div>
              <div className="flex gap-1 p-1 ac-surface-muted">
                {([
                  { id: 'principiante', label: 'Principiante' },
                  { id: 'avanzado', label: 'Avanzado' },
                ] as { id: UxMode; label: string }[]).map((ux) => (
                  <button
                    key={ux.id}
                    type="button"
                    onClick={() => setState((prev) => ({ ...prev, uxMode: ux.id }))}
                    className={`px-3 py-1.5 text-xs font-medium rounded-[calc(var(--ac-radius-sm)-2px)] min-h-[36px] ac-focus ${
                      state.uxMode === ux.id ? 'bg-[var(--ac-surface)] shadow-sm' : 'text-[var(--ac-ink-muted)]'
                    }`}
                  >
                    {ux.label}
                  </button>
                ))}
              </div>
            </div>
          </div>

          {/* 9 Theme Presets (4 dark + 4 light + Material You) */}
          <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-3">
            {THEME_PRESETS.map((preset) => {
              const isPresetActive = (state.useV4ExpressiveTheme === false) && !state.activeCustomThemeId;
              const active = isPresetActive && (state.theme.id === preset.id);
              return (
                <button
                  key={preset.id}
                  type="button"
                  onClick={() => applyThemePreset(preset)}
                  className={`ac-surface p-3 text-left transition-colors ac-focus ${
                    active ? 'border-[var(--ac-accent)] ring-1 ring-[var(--ac-accent)]' : ''
                  }`}
                >
                  <div
                    className="h-10 rounded-lg border border-black/10 flex items-end justify-between p-1.5"
                    style={{ backgroundColor: preset.isDark ? '#0E1113' : '#F4F7F6' }}
                  >
                    <span className="h-3 w-8 rounded-full" style={{ backgroundColor: preset.seedColor }} />
                    <span className={`text-[10px] font-mono-tabular font-medium ${active ? 'text-[var(--ac-accent)] font-semibold' : ''}`} style={{ color: active ? undefined : preset.isDark ? '#9BA6AE' : '#52625D' }}>
                      {active ? 'Activo' : preset.isDark ? 'Oscuro' : 'Claro'}
                    </span>
                  </div>
                  <p className="text-xs font-medium mt-2 leading-tight truncate">{preset.name}</p>
                </button>
              );
            })}
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
            <div className="lg:col-span-7 ac-surface p-6 space-y-5">
              <h2 className="font-display text-lg font-semibold">Ajuste fino en vivo y QR</h2>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs text-[var(--ac-ink-muted)] mb-1.5">Color semilla Material You</label>
                  <div className="flex items-center gap-2">
                    <input
                      type="color"
                      value={state.theme.seedColor}
                      onChange={(e) =>
                        setState((prev) => ({
                          ...prev,
                          theme: { ...prev.theme, id: 'material-you', seedColor: e.target.value },
                        }))
                      }
                      className="h-10 w-14 rounded border border-[var(--ac-border)] bg-transparent cursor-pointer"
                    />
                    <span className="font-mono-tabular text-xs">{state.theme.seedColor}</span>
                  </div>
                </div>

                <div>
                  <label className="block text-xs text-[var(--ac-ink-muted)] mb-1.5">Radio de esquinas</label>
                  <div className="flex gap-1.5">
                    {([
                      { id: 'compact', label: 'Compacto' },
                      { id: 'medium', label: 'Medio' },
                      { id: 'expressive', label: 'Expresivo' },
                    ] as { id: RadiusPreset; label: string }[]).map((r) => (
                      <button
                        key={r.id}
                        type="button"
                        onClick={() =>
                          setState((prev) => ({ ...prev, theme: { ...prev.theme, radius: r.id } }))
                        }
                        className={`flex-1 py-2 text-xs rounded-[var(--ac-radius-sm)] border min-h-[38px] ac-focus ${
                          state.theme.radius === r.id
                            ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                            : 'border-[var(--ac-border)]'
                        }`}
                      >
                        {r.label}
                      </button>
                    ))}
                  </div>
                </div>

                <div>
                  <div className="flex justify-between text-xs mb-1.5">
                    <span className="text-[var(--ac-ink-muted)]">
                      {state.uxMode === 'principiante' ? 'Suavidad de fondo' : 'Desenfoque (blur)'}
                    </span>
                    <span className="font-mono-tabular">{state.theme.blurPx}px</span>
                  </div>
                  <input
                    type="range"
                    min={0}
                    max={24}
                    value={state.theme.blurPx}
                    onChange={(e) =>
                      setState((prev) => ({
                        ...prev,
                        theme: { ...prev.theme, blurPx: Number(e.target.value) },
                      }))
                    }
                    className="w-full accent-[var(--ac-accent)]"
                  />
                </div>

                <div>
                  <div className="flex justify-between text-xs mb-1.5">
                    <span className="text-[var(--ac-ink-muted)]">Escala tipográfica (0.85x–1.30x)</span>
                    <span className="font-mono-tabular">{state.theme.fontScale.toFixed(2)}x</span>
                  </div>
                  <input
                    type="range"
                    min={0.85}
                    max={1.30}
                    step={0.05}
                    value={state.theme.fontScale}
                    onChange={(e) =>
                      setState((prev) => ({
                        ...prev,
                        theme: { ...prev.theme, fontScale: Number(e.target.value) },
                      }))
                    }
                    className="w-full accent-[var(--ac-accent)]"
                  />
                </div>
              </div>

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
                    <li><strong>VPN Firewall local (10.0.0.2/32):</strong> sumidero offline en el propio equipo; no envía tráfico a servidores externos.</li>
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
