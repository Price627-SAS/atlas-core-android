import React, { useEffect, useMemo, useState } from 'react';
import {
  Activity,
  AlertTriangle,
  Cpu,
  ExternalLink,
  RotateCcw,
  Search,
  ShieldCheck,
  Sliders,
} from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import {
  DEV_OPTION_CATEGORIES,
  DEVELOPER_OPTIONS_REGISTRY,
  DevOptionCategory,
  DeveloperOptionSpec,
} from '../core/developerOptions';
import { AtlasRoute, NavSection } from '../types/atlas';
import { ConfirmModal } from './ConfirmModal';

interface DesarrolladorViewProps {
  onNavigate?: (target: NavSection | AtlasRoute) => void;
  initialCategory?: string;
  initialQuery?: string;
}

const PREVIEW_ONLY_OPTION_IDS = new Set([
  'dev.adb_state',
  'dev.stay_on_plugged',
  'dev.pointer_location',
  'dev.audio_effects',
  'dev.force_rtl',
  'dev.running_services',
]);

function apiToAndroidLabel(minApi: number): string {
  switch (minApi) {
    case 29:
      return 'Android 10+';
    case 30:
      return 'Android 11+';
    case 31:
      return 'Android 12+';
    case 34:
      return 'Android 14+';
    default:
      return `API ${minApi}+`;
  }
}

export function DesarrolladorView({
  onNavigate,
  initialCategory,
  initialQuery,
}: DesarrolladorViewProps = {}) {
  const { state, executePsevj, pushToast } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';

  const resolvedInitCat =
    initialCategory && DEV_OPTION_CATEGORIES.includes(initialCategory as DevOptionCategory)
      ? (initialCategory as DevOptionCategory)
      : 'Todas';

  const [selectedCategory, setSelectedCategory] = useState<'Todas' | DevOptionCategory>(resolvedInitCat);
  const [query, setQuery] = useState(initialQuery ?? '');

  useEffect(() => {
    if (initialCategory && DEV_OPTION_CATEGORIES.includes(initialCategory as DevOptionCategory)) {
      setSelectedCategory(initialCategory as DevOptionCategory);
    } else if (initialCategory === '') {
      setSelectedCategory('Todas');
    }
  }, [initialCategory]);

  useEffect(() => {
    if (initialQuery !== undefined) {
      setQuery(initialQuery);
    }
  }, [initialQuery]);
  const [overrides, setOverrides] = useState<Record<string, { value: string; label: string; kind: 'normal' | 'optimal' }>>({});
  const [pendingAction, setPendingAction] = useState<{
    spec: DeveloperOptionSpec;
    targetKind: 'normal' | 'optimal' | 'revert';
  } | null>(null);

  const filteredOptions = useMemo(() => {
    const q = query.trim().toLowerCase();
    return DEVELOPER_OPTIONS_REGISTRY.filter((item) => {
      if (selectedCategory !== 'Todas' && item.category !== selectedCategory) return false;
      if (!q) return true;
      return (
        item.title.toLowerCase().includes(q) ||
        item.plainDescription.toLowerCase().includes(q) ||
        item.category.toLowerCase().includes(q) ||
        (item.readCommand ?? '').toLowerCase().includes(q)
      );
    });
  }, [selectedCategory, query]);

  const executeOptionChange = async (spec: DeveloperOptionSpec, targetKind: 'normal' | 'optimal' | 'revert') => {
    if (spec.requirement === 'Solo Ajustes de Android' || spec.requirement === 'Solo lectura / Ajustes') {
      pushToast(
        `${spec.title}: en el navegador solo es informativo; en Android abre ${spec.optimalLabel} o la ruta del sistema.`,
        'info',
      );
      return;
    }

    const nextValue = targetKind === 'optimal' ? spec.optimalValue : spec.normalValue;
    const nextLabel = targetKind === 'optimal' ? spec.optimalLabel : spec.normalLabel;
    const prevValue = overrides[spec.id]?.value ?? spec.normalValue;
    const cmd = spec.writeCommandPrefix ? `${spec.writeCommandPrefix} ${nextValue}` : `atlas dev ${spec.id} ${nextValue}`;

    const res = await executePsevj({
      action:
        targetKind === 'revert'
          ? `Revertir ${spec.title} a ${nextValue}`
          : `${spec.title} → ${nextLabel}`,
      moduleId: spec.id,
      command: cmd,
      risk: spec.risk,
      requiresUid2000: spec.requirement.includes('UID 2000') || spec.requirement.includes('Shizuku'),
      skipAllowlist: PREVIEW_ONLY_OPTION_IDS.has(spec.id) || !spec.writeCommandPrefix,
      keyPath: `dev.${spec.id}`,
      beforeValue: prevValue,
      afterValue: nextValue,
      probeStatus: 'NOT_APPLICABLE',
      apply: (s) => {
        if (spec.id === 'dev.hwui_renderer') {
          return {
            ...s,
            settings: {
              ...s.settings,
              hwuiRendererOverride: targetKind === 'revert' ? null : (nextValue as 'skiagl' | 'skiavk' | 'angle'),
            },
          };
        }
        return s;
      },
    });

    if (res.ok) {
      setOverrides((prev) => {
        if (targetKind === 'revert') {
          const copy = { ...prev };
          delete copy[spec.id];
          return copy;
        }
        return {
          ...prev,
          [spec.id]: { value: nextValue, label: nextLabel, kind: targetKind },
        };
      });
    }
  };

  const handleRequestAction = (spec: DeveloperOptionSpec, targetKind: 'normal' | 'optimal' | 'revert') => {
    if (spec.requirement === 'Solo Ajustes de Android' || spec.requirement === 'Solo lectura / Ajustes') {
      void executeOptionChange(spec, targetKind);
      return;
    }
    const needsDoubleConfirm =
      targetKind === 'optimal' && (Boolean(spec.doubleConfirmRecommended) || spec.risk !== 'Seguro');
    if (needsDoubleConfirm) {
      setPendingAction({ spec, targetKind });
      return;
    }
    void executeOptionChange(spec, targetKind);
  };

  const riskBadgeClass = (risk: DeveloperOptionSpec['risk']) => {
    if (risk === 'Seguro') return 'bg-[var(--ac-ok-soft)] text-[var(--ac-ok)] border-[var(--ac-ok)]/40';
    if (risk === 'Normal') return 'bg-[var(--ac-accent-soft)] text-[var(--ac-accent)] border-[var(--ac-accent)]/40';
    return 'bg-[var(--ac-warn-soft)] text-[var(--ac-warn)] border-[var(--ac-warn)]/40';
  };

  return (
    <div className="space-y-6">
      <header className="flex flex-wrap items-start justify-between gap-4">
        <div className="space-y-1">
          <h1 className="font-display text-2xl sm:text-3xl font-bold tracking-tight">
            Opciones de desarrollador
          </h1>
          <p className="text-sm text-[var(--ac-ink-muted)] max-w-2xl leading-relaxed">
            {isBeginner
              ? '9 áreas organizadas con valores Normal, Óptimo recomendado y Revertir. Las opciones delicadas piden doble confirmación y nunca marcan OK si Android no las aplica.'
              : 'Registro real en 9 categorías (Animaciones, Depuración, Red, Renderizado, Entrada, Audio, Energía, Pantalla y Diagnóstico) con detección de API, lectura real en APK y estado honesto en navegador.'}
          </p>
        </div>

        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() =>
              pushToast(
                'Ruta Android: Ajustes → Opciones de desarrollador (Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).',
                'info',
              )
            }
            className="ac-btn-secondary px-3.5 py-2 text-xs font-semibold min-h-[38px] inline-flex items-center gap-1.5 ac-focus"
          >
            <ExternalLink className="w-3.5 h-3.5" />
            <span>Opciones de desarrollador (Android)</span>
          </button>
          <button
            type="button"
            onClick={() =>
              pushToast(
                'Ruta Android: Servicios en ejecución (RunningServices) con respaldo automático a Opciones de desarrollador.',
                'info',
              )
            }
            className="ac-btn-secondary px-3.5 py-2 text-xs font-semibold min-h-[38px] inline-flex items-center gap-1.5 ac-focus"
          >
            <Activity className="w-3.5 h-3.5" />
            <span>Servicios en ejecución</span>
          </button>
        </div>
      </header>

      <div className="p-4 rounded-[18px] border border-[var(--ac-border-strong)] bg-[var(--ac-surface-2)] flex flex-wrap items-center justify-between gap-3 text-xs">
        <div className="flex items-start gap-2.5 max-w-3xl">
          <ShieldCheck className="w-4 h-4 text-[var(--ac-accent)] shrink-0 mt-0.5" />
          <p className="text-[var(--ac-ink-muted)] leading-snug">
            <strong className="text-[var(--ac-ink)]">Lectura y verificación honesta:</strong> En esta vista previa web no es posible leer ni escribir <span className="font-mono-tabular">Settings.Global/Secure</span> del teléfono, por lo que cada ajuste registra estado <span className="font-mono-tabular">NOT_APPLICABLE</span> hasta ejecutarse en la app Android vía Shizuku o Ajustes.
          </p>
        </div>
        {onNavigate && (
          <button
            type="button"
            onClick={() => onNavigate({ section: 'herramientas', category: 'pantalla' })}
            className="ac-btn-secondary px-3 py-1.5 text-xs font-medium shrink-0 ac-focus"
          >
            Ir a Pantalla y GPU →
          </button>
        )}
      </div>

      {/* Buscador y filtros por las 9 categorías */}
      <div className="ac-surface p-4 space-y-3">
        <div className="relative">
          <Search className="w-4 h-4 text-[var(--ac-ink-muted)] absolute left-3.5 top-1/2 -translate-y-1/2" />
          <input
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Buscar ajuste de desarrollador (ej. animaciones, Vulkan, freezer, refresco, DNS)…"
            className="w-full pl-10 pr-4 py-2.5 text-sm rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
          />
        </div>

        <div className="flex flex-wrap gap-1.5">
          {(['Todas', ...DEV_OPTION_CATEGORIES] as const).map((cat) => {
            const active = selectedCategory === cat;
            return (
              <button
                key={cat}
                type="button"
                onClick={() => setSelectedCategory(cat)}
                className={`px-3 py-1.5 text-xs font-semibold rounded-[10px] border min-h-[34px] transition-colors ac-focus ${
                  active
                    ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] text-[var(--ac-accent)]'
                    : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
                }`}
              >
                {cat}
              </button>
            );
          })}
        </div>
      </div>

      {/* Lista de opciones */}
      {filteredOptions.length === 0 ? (
        <div className="ac-surface p-8 text-center text-sm text-[var(--ac-ink-muted)]">
          No hay opciones que coincidan con «{query}».
        </div>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          {filteredOptions.map((spec) => {
            const current = overrides[spec.id];
            const isSystemIntent =
              spec.requirement === 'Solo Ajustes de Android' || spec.requirement === 'Solo lectura / Ajustes';

            return (
              <article
                key={spec.id}
                className="ac-card-expressive p-5 flex flex-col justify-between gap-4"
              >
                <div className="space-y-2.5">
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div className="space-y-0.5 min-w-0">
                      <div className="flex items-center gap-2">
                        <Sliders className="w-4 h-4 text-[var(--ac-accent)] shrink-0" />
                        <h2 className="font-display text-base font-semibold text-[var(--ac-ink)] leading-snug">
                          {spec.title}
                        </h2>
                      </div>
                      <p className="text-[11px] text-[var(--ac-ink-muted)]">
                        {spec.category} · {apiToAndroidLabel(spec.minApi)} · {spec.requirement}
                      </p>
                    </div>

                    <span
                      className={`px-2.5 py-0.5 text-[11px] font-semibold rounded-full border shrink-0 ${riskBadgeClass(spec.risk)}`}
                    >
                      {spec.risk}
                    </span>
                  </div>

                  <p className="text-xs text-[var(--ac-ink)] leading-relaxed">{spec.plainDescription}</p>

                  <div className="p-2.5 rounded-[12px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] text-[11px] space-y-1">
                    <p className="text-[var(--ac-ink-muted)]">
                      Estado actual:{' '}
                      <strong className="text-[var(--ac-ink)]">
                        {current
                          ? `Vista previa: ${current.label} (aplicación real solo en Android)`
                          : 'Solo en Android (sin lectura directa en navegador)'}
                      </strong>
                    </p>
                    <p className="text-[var(--ac-ink-muted)] leading-snug">
                      Nota / riesgo: {spec.riskNote}
                    </p>
                    {!isBeginner && spec.readCommand && (
                      <p className="font-mono-tabular text-[10px] text-[var(--ac-accent)] break-all">
                        Lectura real: {spec.readCommand}
                      </p>
                    )}
                  </div>
                </div>

                <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-[var(--ac-border)]">
                  {isSystemIntent ? (
                    <button
                      type="button"
                      onClick={() => handleRequestAction(spec, 'optimal')}
                      className="ac-btn-secondary px-3.5 py-2 text-xs font-semibold min-h-[38px] inline-flex items-center gap-1.5 ac-focus"
                    >
                      <Cpu className="w-3.5 h-3.5" />
                      <span>{spec.optimalLabel}</span>
                    </button>
                  ) : (
                    <>
                      <div className="flex flex-wrap gap-2">
                        <button
                          type="button"
                          onClick={() => handleRequestAction(spec, 'normal')}
                          className={`px-3 py-1.5 text-xs font-semibold rounded-[12px] border min-h-[36px] ac-focus ${
                            current?.kind === 'normal'
                              ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] text-[var(--ac-accent)]'
                              : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)] text-[var(--ac-ink)]'
                          }`}
                        >
                          Normal · {spec.normalLabel}
                        </button>
                        <button
                          type="button"
                          onClick={() => handleRequestAction(spec, 'optimal')}
                          className={`px-3 py-1.5 text-xs font-semibold rounded-[12px] min-h-[36px] ac-focus ${
                            current?.kind === 'optimal'
                              ? 'ac-btn-gradient'
                              : 'ac-btn-primary'
                          }`}
                        >
                          Óptimo · {spec.optimalLabel}
                        </button>
                      </div>

                      {current && (
                        <button
                          type="button"
                          onClick={() => handleRequestAction(spec, 'revert')}
                          className="ac-btn-secondary px-2.5 py-1.5 text-xs font-medium min-h-[36px] inline-flex items-center gap-1 ac-focus"
                        >
                          <RotateCcw className="w-3 h-3" />
                          <span>Revertir</span>
                        </button>
                      )}
                    </>
                  )}
                </div>
              </article>
            );
          })}
        </div>
      )}

      <ConfirmModal
        open={Boolean(pendingAction)}
        title={pendingAction ? `Confirmar cambio: ${pendingAction.spec.title}` : 'Confirmar cambio'}
        description={
          pendingAction
            ? `Se aplicará «${pendingAction.spec.optimalLabel}» (${pendingAction.spec.requirement}).`
            : ''
        }
        warning={
          pendingAction
            ? `${pendingAction.spec.riskNote} Si notas cualquier fallo visual o de red, usa el botón «Revertir».`
            : undefined
        }
        requireSecondCheck
        secondCheckLabel="Entiendo el alcance de este ajuste avanzado y cómo revertirlo."
        confirmLabel="Aplicar ajuste"
        danger={pendingAction?.spec.risk === 'Avanzado' || pendingAction?.spec.risk === 'Experto'}
        onClose={() => setPendingAction(null)}
        onConfirm={() => {
          if (pendingAction) {
            void executeOptionChange(pendingAction.spec, pendingAction.targetKind);
          }
          setPendingAction(null);
        }}
      />

      <div className="p-4 rounded-[16px] border border-[var(--ac-border)] bg-[var(--ac-surface)] flex items-start gap-2.5 text-xs text-[var(--ac-ink-muted)]">
        <AlertTriangle className="w-4 h-4 text-[var(--ac-warn)] shrink-0 mt-0.5" />
        <p className="leading-relaxed">
          Algunas opciones dependen de la versión de Android o de políticas del fabricante (Honor MagicOS, Xiaomi HyperOS, Samsung One UI). Si una clave devuelve permiso denegado o falla la verificación posterior, Atlas Core no marcará la acción como aplicada.
        </p>
      </div>
    </div>
  );
}
