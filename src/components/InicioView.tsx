import React, { useMemo, useState } from 'react';
import { RefreshCw, RotateCcw } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { pickDailyPhrase, pickNextRandomPhrase } from '../core/dailyPhrases';
import {
  getCheckStatusMeta,
  runRealSystemChecks,
  summarizePanelChecks,
  SystemCheckItem,
} from '../core/diagnosticsAndBench';
import {
  deriveBatteryTruth,
  deriveThermalTruth,
  getGreetingByHour,
  resolveEffectiveThermalPause,
  TRAFFIC_LIGHT_META,
  TrafficLightStatus,
} from '../core/truthEngine';
import { humanizeForBeginners, humanizeProfile } from '../core/antiJargon';
import { AtlasRoute, NavSection } from '../types/atlas';
import { ConfirmModal } from './ConfirmModal';
import {
  AtlasBatteryIcon,
  AtlasCatalogIcon,
  AtlasCleanIcon,
  AtlasDisplayIcon,
  AtlasGamesIcon,
  AtlasIconProps,
  AtlasJournalIcon,
  AtlasNetworkIcon,
  AtlasPulseCheckIcon,
  AtlasRamIcon,
  AtlasThermalIcon,
} from './AtlasIcons';
import { AtlasSkeleton } from './AtlasSkeleton';

interface InicioViewProps {
  onNavigate: (target: NavSection | AtlasRoute) => void;
}

function OrbitalStatusGauge({
  percent,
  label,
  sublabel,
  trafficLight,
}: {
  percent: number | null;
  label: string;
  sublabel: string;
  trafficLight: TrafficLightStatus;
}) {
  const radius = 52;
  const circumference = 2 * Math.PI * radius;
  const clamped = percent === null ? 0 : Math.max(0, Math.min(100, percent));
  const offset = circumference - (clamped / 100) * circumference;
  const meta = TRAFFIC_LIGHT_META[trafficLight];

  return (
    <div className="relative w-44 h-44 sm:w-48 sm:h-48 shrink-0 flex items-center justify-center">
      {/* Subtle rotating outer orbital track with satellite node */}
      <svg
        className="ac-orbital-spin absolute inset-0 w-full h-full pointer-events-none"
        viewBox="0 0 160 160"
        aria-hidden="true"
      >
        <circle
          cx="80"
          cy="80"
          r="72"
          stroke="var(--ac-border-strong)"
          strokeWidth="1.25"
          strokeDasharray="5 9"
          fill="none"
        />
        <circle cx="80" cy="8" r="3.6" fill="var(--ac-accent)" />
        <circle cx="80" cy="8" r="1.4" fill="var(--ac-surface)" />
      </svg>

      {/* Primary sweep ring */}
      <svg className="w-36 h-36 sm:w-40 sm:h-40 -rotate-90" viewBox="0 0 128 128" aria-hidden="true">
        <circle
          cx="64"
          cy="64"
          r={radius}
          stroke="var(--ac-surface-2)"
          strokeWidth="10"
          fill="none"
        />
        <circle
          cx="64"
          cy="64"
          r={radius}
          stroke={percent === null ? 'var(--ac-border-strong)' : meta.colorVar}
          strokeWidth="10"
          strokeLinecap="round"
          strokeDasharray={circumference}
          strokeDashoffset={percent === null ? circumference * 0.72 : offset}
          fill="none"
          className="transition-all duration-500"
        />
      </svg>

      <div className="absolute inset-0 flex flex-col items-center justify-center text-center px-5">
        <span className="font-display text-3xl sm:text-[2.1rem] font-extrabold tracking-tight tabular-nums leading-none text-[var(--ac-ink)]">
          {label}
        </span>
        <span className="text-[11px] font-semibold text-[var(--ac-ink-muted)] mt-1.5 leading-tight">
          {sublabel}
        </span>
      </div>
    </div>
  );
}

export function InicioView({ onNavigate }: InicioViewProps) {
  const { state, applyProfile, lastReversibleAction, rollbackEntry } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';

  const [phraseSeed, setPhraseSeed] = useState<number>(() => {
    const now = new Date();
    return now.getFullYear() * 10000 + (now.getMonth() + 1) * 100 + now.getDate();
  });
  const [phrase, setPhrase] = useState(() => pickDailyPhrase('inicio', phraseSeed));

  const [runningCheck, setRunningCheck] = useState(false);
  const [checkItems, setCheckItems] = useState<SystemCheckItem[]>([]);
  const [checkHeadline, setCheckHeadline] = useState<string | null>(null);
  const [allClearVerified, setAllClearVerified] = useState(false);
  const [pendingProfileId, setPendingProfileId] = useState<string | null>(null);

  const greeting = useMemo(() => getGreetingByHour(new Date().getHours()), []);

  // Single source of truth derivations (zero contradictions!)
  const batteryTruth = deriveBatteryTruth({
    percent: state.telemetry.batteryPct,
    charging: state.telemetry.charging,
  });
  const thermalTruth = deriveThermalTruth(state.telemetry.tempC);
  const effectiveThermalPause = resolveEffectiveThermalPause(
    state.telemetry.tempC,
    Boolean(state.heavyTasksPausedByThermal),
  );

  const ringPercent = batteryTruth.percent;
  const ringLabel = ringPercent !== null ? `${ringPercent}%` : '—';
  const ringSublabel = ringPercent !== null ? batteryTruth.statusLabel : 'Sin lectura';
  const ringLight: TrafficLightStatus =
    batteryTruth.percent === null
      ? 'UNAVAILABLE_GRAY'
      : batteryTruth.percent < 20 && batteryTruth.state === 'DISCHARGING'
        ? 'FAILED_RED'
        : 'VERIFIED_GREEN';

  const handleNextPhrase = () => {
    const nextSeed = phraseSeed + 17;
    setPhraseSeed(nextSeed);
    setPhrase(pickNextRandomPhrase(phrase.id));
  };

  const handleRunDiagnostic = async () => {
    setRunningCheck(true);
    setCheckHeadline(null);
    const items = await runRealSystemChecks(state);
    const summary = summarizePanelChecks(items);
    setCheckItems(items);
    setCheckHeadline(summary.headline);
    setAllClearVerified(summary.allClear);
    setRunningCheck(false);
  };

  // Honest web preview: browser APIs (deviceMemory / storage.estimate) are NOT Android phone RAM/storage.
  // Never display seeded numbers as real phone metrics.
  const ramValue = 'Solo en la app';
  const ramLight: TrafficLightStatus = 'UNAVAILABLE_GRAY';

  const storageValue = 'Escaneo manual';
  const storageLight: TrafficLightStatus = 'UNAVAILABLE_GRAY';

  const installedGamesCount = state.games.filter((g) => g.installed).length;
  const dnsProtected = state.settings.privateDnsProtected && Boolean(state.settings.privateDnsHost.trim());
  const pendingProfile = pendingProfileId ? state.profiles.find((p) => p.id === pendingProfileId) ?? null : null;

  interface BentoCardDef {
    id: string;
    title: string;
    value: string;
    detail: string;
    light: TrafficLightStatus;
    colorVar: string;
    softBgVar: string;
    icon: React.ComponentType<AtlasIconProps>;
    featured?: boolean;
    action: () => void;
  }

  const featuredCards: BentoCardDef[] = [
    {
      id: 'liberar',
      title: 'Liberar',
      value: ramValue,
      detail: 'Cierra apps de fondo en el teléfono con protección por rol y confirmación.',
      light: ramLight,
      colorVar: 'var(--ac-area-ram)',
      softBgVar: 'var(--ac-area-ram-soft)',
      icon: AtlasRamIcon,
      featured: true,
      action: () => onNavigate({ section: 'limpiar', limpiarTab: 'memoria' }),
    },
    {
      id: 'limpiar',
      title: 'Limpiar',
      value: storageValue,
      detail: 'Elige una carpeta y revisa caché, papelera o copias con parada inmediata.',
      light: storageLight,
      colorVar: 'var(--ac-area-clean)',
      softBgVar: 'var(--ac-area-clean-soft)',
      icon: AtlasCleanIcon,
      featured: true,
      action: () => onNavigate({ section: 'limpiar', limpiarTab: 'archivos' }),
    },
  ];

  const compactCards: BentoCardDef[] = [
    {
      id: 'juegos',
      title: 'Juegos',
      value: installedGamesCount > 0 ? `${installedGamesCount} en esta vista` : `Catálogo (${state.games.length})`,
      detail:
        installedGamesCount > 0
          ? 'Añadidos manualmente en esta vista'
          : 'Solo en la app detecta juegos instalados',
      light: installedGamesCount > 0 ? 'UNVERIFIED_YELLOW' : 'UNAVAILABLE_GRAY',
      colorVar: 'var(--ac-area-games)',
      softBgVar: 'var(--ac-area-games-soft)',
      icon: AtlasGamesIcon,
      action: () => onNavigate({ section: 'juegos' }),
    },
    {
      id: 'pantalla',
      title: 'Pantalla',
      value: isBeginner ? 'Solo en la app' : `${state.settings.animationScale}x (vista previa)`,
      detail: 'Brillo, fluidez y tamaño se ajustan en el teléfono',
      light: 'UNAVAILABLE_GRAY',
      colorVar: 'var(--ac-area-display)',
      softBgVar: 'var(--ac-area-display-soft)',
      icon: AtlasDisplayIcon,
      action: () => onNavigate({ section: 'herramientas', category: 'pantalla' }),
    },
    {
      id: 'red',
      title: 'Red',
      value: dnsProtected ? 'Configurado (web)' : 'Solo en la app',
      detail: dnsProtected ? 'Guardado en vista previa, sin filtro real web' : 'Filtro de red local disponible en la app',
      light: dnsProtected ? 'UNVERIFIED_YELLOW' : 'UNAVAILABLE_GRAY',
      colorVar: 'var(--ac-area-net)',
      softBgVar: 'var(--ac-area-net-soft)',
      icon: AtlasNetworkIcon,
      action: () => onNavigate({ section: 'herramientas', category: 'avanzado' }),
    },
    {
      id: 'diario',
      title: 'Diario',
      value: state.journal.length === 0 ? 'Vacío' : `${state.journal.length} registro(s)`,
      detail: state.journal.length === 0 ? 'Aún sin cambios en esta sesión' : 'Registros locales de esta sesión',
      light: state.journal.length > 0 ? 'UNVERIFIED_YELLOW' : 'UNAVAILABLE_GRAY',
      colorVar: 'var(--ac-area-journal)',
      softBgVar: 'var(--ac-area-journal-soft)',
      icon: AtlasJournalIcon,
      action: () => onNavigate({ section: 'diario' }),
    },
  ];

  const thermalBarPct =
    thermalTruth.tempCelsius === null
      ? 0
      : Math.max(8, Math.min(100, Math.round(((thermalTruth.tempCelsius - 20) / 35) * 100)));

  return (
    <div className="space-y-6">
      {/* Protagonist Orbital Hero Stage */}
      <section className="ac-hero-orbital p-5 sm:p-8">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-6">
          <div className="space-y-4 flex-1 min-w-0">
            <div className="inline-flex items-center gap-2 px-3 py-1.5 rounded-[12px_6px_12px_6px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)]">
              <span
                className="w-2 h-2 rounded-full"
                style={{ backgroundColor: TRAFFIC_LIGHT_META[ringLight].colorVar }}
                aria-hidden="true"
              />
              <span className="ac-eyebrow text-[var(--ac-ink-muted)]">
                {allClearVerified ? 'Comprobación completada' : 'Centro Órbita · Vista previa'}
              </span>
            </div>

            <div className="space-y-1.5">
              <h1 className="font-display text-3xl sm:text-5xl font-extrabold tracking-tight leading-[1.04] text-[var(--ac-ink)]">
                {greeting}
              </h1>
              <p className="text-sm text-[var(--ac-ink-muted)] max-w-xl leading-relaxed">
                Control claro, reversible y sin adornos engañosos. Cada lectura muestra si viene del equipo o de esta vista previa.
              </p>
            </div>

            <div className="flex flex-wrap items-center gap-3 pt-1">
              <button
                type="button"
                onClick={handleRunDiagnostic}
                disabled={runningCheck}
                className="ac-btn-sculpted px-6 py-3.5 text-sm font-bold min-h-[50px] inline-flex items-center gap-2.5 ac-focus"
              >
                <AtlasPulseCheckIcon className="w-5 h-5 shrink-0" />
                <span>{runningCheck ? 'Comprobando…' : allClearVerified ? 'Todo listo' : 'Comprobar estado'}</span>
              </button>

              <button
                type="button"
                onClick={() => onNavigate({ section: 'modulos' })}
                className="ac-btn-secondary bg-[var(--ac-surface-2)] text-[var(--ac-ink)] px-5 py-3.5 text-sm font-semibold min-h-[50px] inline-flex items-center gap-2 ac-focus"
              >
                <AtlasCatalogIcon className="w-5 h-5 shrink-0" />
                <span>Catálogo</span>
              </button>
            </div>

            {checkHeadline && (
              <p className="text-xs font-semibold text-[var(--ac-ink)] pt-1" role="status">
                {checkHeadline}
              </p>
            )}
          </div>

          <div className="flex flex-col items-center gap-2.5 self-center md:self-auto">
            <OrbitalStatusGauge
              percent={ringPercent}
              label={ringLabel}
              sublabel={ringSublabel}
              trafficLight={ringLight}
            />
            <div className="inline-flex items-center gap-2 px-3 py-1.5 rounded-[14px_7px_14px_7px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] text-xs text-[var(--ac-ink-muted)]">
              <AtlasThermalIcon className="w-4 h-4 shrink-0 text-[var(--ac-accent)]" />
              <span className="font-mono-tabular">
                {thermalTruth.tempCelsius !== null ? `${thermalTruth.tempCelsius} °C` : 'Temp N/D'} ·{' '}
                {effectiveThermalPause ? 'Pausa térmica' : thermalTruth.label}
              </span>
            </div>
          </div>
        </div>

        {/* Quiet Editorial Daily Phrase Footer (de-cluttered header) */}
        {(state.dailyPhrasesEnabled ?? true) && (
          <div className="mt-6 pt-4 border-t border-[var(--ac-border)] flex flex-wrap items-center justify-between gap-3">
            <p className="font-editorial text-sm sm:text-base text-[var(--ac-ink-muted)] leading-relaxed max-w-2xl">
              “{phrase.text}”
            </p>
            <button
              type="button"
              onClick={handleNextPhrase}
              className="ac-btn-secondary px-3 py-1.5 text-xs font-semibold inline-flex items-center gap-1.5 min-h-[34px] shrink-0 ac-focus"
            >
              <RefreshCw className="w-3.5 h-3.5" />
              <span>Otra</span>
            </button>
          </div>
        )}

        {/* Last reversible change directly on Home */}
        {lastReversibleAction && (
          <div className="mt-4 pt-3 border-t border-[var(--ac-border)] flex flex-wrap items-center justify-between gap-2 text-xs">
            <span className="text-[var(--ac-ink-muted)]">
              Último cambio: <strong className="text-[var(--ac-ink)]">{lastReversibleAction.label}</strong>
            </span>
            <button
              type="button"
              onClick={() => rollbackEntry(lastReversibleAction.entryId)}
              className="px-3.5 py-1.5 rounded-[14px_6px_14px_6px] bg-[var(--ac-accent-soft)] text-[var(--ac-accent)] font-bold inline-flex items-center gap-1.5 min-h-[36px] ac-focus"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              <span>Deshacer</span>
            </button>
          </div>
        )}
      </section>

      {/* Structured loading skeleton while checks run */}
      {runningCheck && <AtlasSkeleton rows={3} />}

      {/* Asymmetrical Sculpted Bento Grid */}
      <section aria-label="Áreas principales" className="grid grid-cols-12 gap-4">
        {featuredCards.map((card) => {
          const Icon = card.icon;
          const lightMeta = TRAFFIC_LIGHT_META[card.light];
          return (
            <button
              key={card.id}
              type="button"
              onClick={card.action}
              className="col-span-12 lg:col-span-6 ac-bento-sculpted bg-[var(--ac-surface)] text-[var(--ac-ink)] relative overflow-hidden text-left p-6 flex flex-col justify-between gap-5 min-h-[172px] ac-focus"
              style={{
                backgroundImage: `radial-gradient(280px circle at 96% 8%, ${card.softBgVar}, transparent 70%)`,
              }}
            >
              <div className="flex items-start justify-between gap-3 w-full">
                <div
                  className="w-12 h-12 rounded-[16px_8px_16px_8px] flex items-center justify-center shrink-0 border border-[var(--ac-border)]"
                  style={{ backgroundColor: card.softBgVar, color: card.colorVar }}
                >
                  <Icon className="w-6 h-6" />
                </div>
                <span
                  className="text-xs font-semibold px-3 py-1 rounded-[12px_6px_12px_6px] whitespace-nowrap border border-[var(--ac-border)]"
                  style={{ backgroundColor: lightMeta.softBgVar, color: lightMeta.colorVar }}
                >
                  {isBeginner ? lightMeta.beginnerLabel : lightMeta.advancedLabel.split(' ')[0]}
                </span>
              </div>

              <div className="space-y-1">
                <div className="flex items-baseline justify-between gap-2 flex-wrap">
                  <h2 className="font-display text-xl font-extrabold tracking-tight text-[var(--ac-ink)]">
                    {card.title}
                  </h2>
                  <p className="font-display text-lg font-bold tabular-nums text-[var(--ac-ink)]">{card.value}</p>
                </div>
                <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">{card.detail}</p>
              </div>
            </button>
          );
        })}

        {compactCards.map((card) => {
          const Icon = card.icon;
          const lightMeta = TRAFFIC_LIGHT_META[card.light];
          return (
            <button
              key={card.id}
              type="button"
              onClick={card.action}
              className="col-span-12 sm:col-span-6 lg:col-span-3 ac-bento-sculpted text-left p-5 flex flex-col justify-between gap-4 min-h-[152px] ac-focus"
            >
              <div className="flex items-start justify-between gap-3 w-full">
                <div
                  className="w-11 h-11 rounded-[14px_7px_14px_7px] flex items-center justify-center shrink-0"
                  style={{ backgroundColor: card.softBgVar, color: card.colorVar }}
                >
                  <Icon className="w-5 h-5" />
                </div>
                <span
                  className="text-[11px] font-semibold px-2.5 py-1 rounded-[10px_5px_10px_5px] whitespace-nowrap"
                  style={{ backgroundColor: lightMeta.softBgVar, color: lightMeta.colorVar }}
                >
                  {isBeginner ? lightMeta.beginnerLabel : lightMeta.advancedLabel.split(' ')[0]}
                </span>
              </div>

              <div>
                <h2 className="font-display text-lg font-bold text-[var(--ac-ink)]">{card.title}</h2>
                <p className="font-display text-base font-bold tabular-nums text-[var(--ac-ink)] mt-0.5">
                  {card.value}
                </p>
                <p className="text-xs text-[var(--ac-ink-muted)] mt-1 leading-snug">{card.detail}</p>
              </div>
            </button>
          );
        })}
      </section>

      {/* Tactile Instrument Gauges: Battery & Thermal */}
      <section className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div className="ac-bento-sculpted p-5 space-y-3">
          <div className="flex items-center justify-between gap-3">
            <div className="flex items-center gap-3 min-w-0">
              <div className="w-10 h-10 rounded-[14px_7px_14px_7px] bg-[var(--ac-ok-soft)] text-[var(--ac-ok)] flex items-center justify-center shrink-0">
                <AtlasBatteryIcon className="w-5 h-5" />
              </div>
              <div className="min-w-0">
                <p className="text-sm font-bold text-[var(--ac-ink)]">Batería</p>
                <p className="text-xs text-[var(--ac-ink-muted)]">{batteryTruth.statusLabel}</p>
              </div>
            </div>
            <span className="font-display text-lg font-extrabold tabular-nums text-[var(--ac-ink)]">
              {batteryTruth.percent !== null ? `${batteryTruth.percent}%` : 'N/D'}
            </span>
          </div>
          <div className="h-2 rounded-full bg-[var(--ac-surface-2)] overflow-hidden">
            <div
              className="h-full rounded-full transition-all duration-500"
              style={{
                width: `${batteryTruth.percent ?? 0}%`,
                backgroundColor: TRAFFIC_LIGHT_META[ringLight].colorVar,
              }}
            />
          </div>
        </div>

        <div className="ac-bento-sculpted p-5 space-y-3">
          <div className="flex items-center justify-between gap-3">
            <div className="flex items-center gap-3 min-w-0">
              <div
                className="w-10 h-10 rounded-[14px_7px_14px_7px] flex items-center justify-center shrink-0"
                style={{
                  backgroundColor: TRAFFIC_LIGHT_META[thermalTruth.trafficLight].softBgVar,
                  color: TRAFFIC_LIGHT_META[thermalTruth.trafficLight].colorVar,
                }}
              >
                <AtlasThermalIcon className="w-5 h-5" />
              </div>
              <div className="min-w-0">
                <p className="text-sm font-bold text-[var(--ac-ink)]">Temperatura</p>
                <p className="text-xs text-[var(--ac-ink-muted)]">{thermalTruth.plainAdvice}</p>
              </div>
            </div>
            <span className="font-display text-lg font-extrabold tabular-nums text-[var(--ac-ink)]">
              {thermalTruth.tempCelsius !== null ? `${thermalTruth.tempCelsius} °C` : 'N/D'}
            </span>
          </div>
          <div className="h-2 rounded-full bg-[var(--ac-surface-2)] overflow-hidden">
            <div
              className="h-full rounded-full transition-all duration-500"
              style={{
                width: `${thermalBarPct}%`,
                backgroundColor: TRAFFIC_LIGHT_META[thermalTruth.trafficLight].colorVar,
              }}
            />
          </div>
        </div>
      </section>

      {/* Real diagnostic result grid (shown only after user taps Comprobar estado) */}
      {!runningCheck && checkItems.length > 0 && (
        <section className="space-y-3">
          <h2 className="font-display text-lg font-bold text-[var(--ac-ink)]">Resultado de la comprobación</h2>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
            {checkItems.map((item) => {
              const meta = getCheckStatusMeta(item.status);
              const badgeColor =
                meta.tone === 'ok'
                  ? 'var(--ac-ok)'
                  : meta.tone === 'warn'
                    ? 'var(--ac-warn)'
                    : meta.tone === 'danger'
                      ? 'var(--ac-danger)'
                      : 'var(--ac-ink-muted)';
              const badgeBg =
                meta.tone === 'ok'
                  ? 'var(--ac-ok-soft)'
                  : meta.tone === 'warn'
                    ? 'var(--ac-warn-soft)'
                    : meta.tone === 'danger'
                      ? 'var(--ac-danger-soft)'
                      : 'var(--ac-surface-2)';
              return (
                <div
                  key={item.id}
                  className="ac-bento-sculpted p-4 space-y-1.5"
                >
                  <div className="flex items-start justify-between gap-2">
                    <span className="text-sm font-semibold text-[var(--ac-ink)]">{item.label}</span>
                    <span
                      className="text-xs font-semibold px-2.5 py-0.5 rounded-[10px_5px_10px_5px] whitespace-nowrap shrink-0"
                      style={{ color: badgeColor, backgroundColor: badgeBg }}
                    >
                      {isBeginner ? meta.labelBeginner : meta.labelAdvanced}
                    </span>
                  </div>
                  <p className="font-display text-base font-bold tabular-nums text-[var(--ac-ink)]">{item.valueText}</p>
                  <p className="text-xs text-[var(--ac-ink-muted)] leading-snug">
                    {isBeginner ? humanizeForBeginners(item.plainSummary, true) : item.plainSummary}
                  </p>
                  {item.fixActionLabel && item.fixRoute && (
                    <button
                      type="button"
                      onClick={() => onNavigate(item.fixRoute!)}
                      className="pt-1 text-xs font-semibold text-[var(--ac-accent)] hover:underline ac-focus"
                    >
                      {item.fixActionLabel} →
                    </button>
                  )}
                </div>
              );
            })}
          </div>
        </section>
      )}

      {/* Sculpted Quick Profiles row (wrapped cleanly, zero truncated names) */}
      <section className="space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2 className="font-display text-lg font-bold text-[var(--ac-ink)]">Perfiles rápidos</h2>
          <button
            type="button"
            onClick={() => onNavigate({ section: 'sistema', sistemaTab: 'temas' })}
            className="text-xs font-semibold text-[var(--ac-accent)] hover:underline ac-focus"
          >
            Apariencia y temas →
          </button>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
          {state.profiles.slice(0, 4).map((p) => {
            const active = state.activeProfileId === p.id;
            const info = humanizeProfile(p, isBeginner);
            return (
              <button
                key={p.id}
                type="button"
                onClick={() => setPendingProfileId(p.id)}
                className={`ac-bento-sculpted p-4 text-left text-[var(--ac-ink)] flex flex-col justify-between min-h-[112px] ac-focus ${
                  active
                    ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] ring-1 ring-[var(--ac-accent)]'
                    : ''
                }`}
              >
                <div className="flex items-start justify-between gap-2">
                  <span className="font-display text-base font-bold text-[var(--ac-ink)]">{p.name}</span>
                  {active && (
                    <span className="px-2.5 py-0.5 text-[11px] font-semibold rounded-[10px_5px_10px_5px] bg-[var(--ac-surface-2)] border border-[var(--ac-border-strong)] text-[var(--ac-ink)] shrink-0">
                      Selección local
                    </span>
                  )}
                </div>
                <p className="text-xs text-[var(--ac-ink-muted)] mt-1.5 leading-snug">{info.description}</p>
              </button>
            );
          })}
        </div>
      </section>

      <ConfirmModal
        open={Boolean(pendingProfile)}
        title={pendingProfile ? `Confirmar perfil «${pendingProfile.name}»` : 'Confirmar perfil'}
        description={
          pendingProfile
            ? `En el teléfono este perfil propone ajustes reversibles (en vista previa web solo guarda tu selección local, sin cambiar tu equipo).`
            : ''
        }
        warning={
          pendingProfile
            ? `Velocidad de animaciones: ${pendingProfile.target.animationScale}x · Luz cálida: ${pendingProfile.target.warmLight ? 'Sí' : 'No'} · Siempre puedes pulsar Deshacer.`
            : undefined
        }
        confirmLabel="Confirmar selección"
        onClose={() => setPendingProfileId(null)}
        onConfirm={() => {
          if (pendingProfile) {
            applyProfile(pendingProfile.id);
          }
          setPendingProfileId(null);
        }}
      />
    </div>
  );
}
