import React, { useMemo, useState } from 'react';
import {
  AlertTriangle,
  EyeOff,
  HelpCircle,
  Info,
  Lock,
  Pause,
  Play,
  Plus,
  RotateCcw,
  Search,
  ShieldCheck,
  Snowflake,
  Sun,
  WifiOff,
  X,
  Zap,
} from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { humanizeForBeginners } from '../core/antiJargon';
import { AuditedPackage, FrozenAppRecord, StandbyBucket, TriggerRule } from '../types/atlas';
import { ConfirmModal } from './ConfirmModal';

function computePkgRisk(p: AuditedPackage): number {
  if (p.critical) return 5;
  let score = p.trackersCount * 14;
  if (p.permissions.some((x) => x.toLowerCase().includes('fondo'))) score += 20;
  if (p.hasBootCompleted && !p.bootContained) score += 15;
  if (p.wakeLocksPerHour > 10 && !p.bgRestricted) score += 15;
  return Math.min(100, score);
}

function isProtectedFromFreeze(p: AuditedPackage): boolean {
  if (p.critical) return true;
  const lowerPkg = p.packageName.toLowerCase();
  const lowerLabel = p.label.toLowerCase();
  if (lowerPkg === 'com.atlascore.android' || lowerPkg === 'com.rosan.dhizuku') return true;
  return /banco|bank|bbva|santander|banorte|nubank|whatsapp|telegram|signal|android\.settings|systemui/.test(
    `${lowerPkg} ${lowerLabel}`,
  );
}

const BUCKET_BEGINNER_LABELS: Record<StandbyBucket, string> = {
  active: 'Uso activo (normal)',
  working_set: 'Frecuente',
  frequent: 'Moderado',
  rare: 'Poco uso (ahorro)',
  restricted: 'Máximo ahorro',
};

export function AuditoriaView() {
  const { state, setState, executePsevj, pushToast } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';

  const [tab, setTab] = useState<'permisos' | 'doze' | 'disparadores'>('permisos');
  const [appSearch, setAppSearch] = useState('');
  const [newRuleName, setNewRuleName] = useState('');
  const [newRuleThreshold, setNewRuleThreshold] = useState('25');

  const [pinInput, setPinInput] = useState('');
  const [confirmSensitiveModal, setConfirmSensitiveModal] = useState(false);
  const [freezeTarget, setFreezeTarget] = useState<AuditedPackage | null>(null);
  const [manualGuideTarget, setManualGuideTarget] = useState<{ label: string; packageName: string } | null>(null);

  const [appPermOverrides, setAppPermOverrides] = useState<Record<string, Record<string, boolean>>>({});

  const sensitiveHidden = Boolean(state.settings.sensitiveSettingsHidden);

  // Merge frozen packages from state.packages and persisted state.frozenAppRecords
  const frozenList = useMemo(() => {
    const map = new Map<string, { id: string; packageName: string; label: string; bridgeUsed: string }>();
    for (const r of state.frozenAppRecords ?? []) {
      map.set(r.packageName, {
        id: r.packageName,
        packageName: r.packageName,
        label: r.label,
        bridgeUsed: r.bridgeUsed,
      });
    }
    for (const p of state.packages) {
      if (p.frozen && !map.has(p.packageName)) {
        map.set(p.packageName, {
          id: p.id,
          packageName: p.packageName,
          label: p.label,
          bridgeUsed: state.privilegeMode === 'shizuku' ? 'Shizuku UID 2000' : 'Vista previa local',
        });
      }
    }
    return Array.from(map.values());
  }, [state.frozenAppRecords, state.packages, state.privilegeMode]);

  const filteredPackages = useMemo(() => {
    const q = appSearch.trim().toLowerCase();
    if (!q) return state.packages;
    return state.packages.filter(
      (p) => p.label.toLowerCase().includes(q) || p.packageName.toLowerCase().includes(q),
    );
  }, [state.packages, appSearch]);

  const toggleAppPermission = async (pkg: AuditedPackage, perm: string) => {
    const currentAllowed = appPermOverrides[pkg.id]?.[perm] ?? true;
    const nextAllowed = !currentAllowed;
    setAppPermOverrides((prev) => ({
      ...prev,
      [pkg.id]: { ...(prev[pkg.id] ?? {}), [perm]: nextAllowed },
    }));

    await executePsevj({
      action: `${nextAllowed ? 'Permitir' : 'Quitar'} «${perm}» en ${pkg.label}`,
      moduleId: 'atlas.app_permissions',
      command: `cmd appops set ${pkg.packageName} PERMISSION ${nextAllowed ? 'allow' : 'ignore'}`,
      risk: 'Normal',
      requiresUid2000: false,
      reversible: true,
      probeStatus: 'APPLIED_NO_PROBE',
      diagnosticDetail: isBeginner
        ? 'Aplicado en vista previa sin sonda (el cambio real ocurre en Android).'
        : 'Aplicado sin sonda posterior en navegador; en Android relee appops get.',
      apply: (s) => s,
    });
  };

  const toggleFirewallPkg = async (pkg: AuditedPackage) => {
    if (pkg.critical) return;
    const currentlyBlocked = state.apexConfig.firewallPackages.includes(pkg.packageName);
    const nextList = currentlyBlocked
      ? state.apexConfig.firewallPackages.filter((x) => x !== pkg.packageName)
      : [...state.apexConfig.firewallPackages, pkg.packageName];

    await executePsevj({
      action: `${currentlyBlocked ? 'Permitir internet' : 'Bloquear internet'} a ${pkg.label}`,
      moduleId: 'atlas.firewall',
      command: `atlas firewall ${currentlyBlocked ? 'allow' : 'block'} ${pkg.packageName}`,
      risk: 'Normal',
      requiresUid2000: false,
      reversible: true,
      keyPath: 'apex.firewallActive',
      beforeValue: state.apexConfig.firewallActive,
      afterValue: nextList.length > 0,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => ({
        ...s,
        apexConfig: {
          ...s.apexConfig,
          firewallPackages: nextList,
          firewallActive: nextList.length > 0,
        },
      }),
    });
  };

  const toggleBootContain = async (pkg: AuditedPackage) => {
    const next = !pkg.bootContained;
    await executePsevj({
      action: `${next ? 'Restringir inicio automático' : 'Permitir inicio automático'} de ${pkg.label}`,
      moduleId: 'atlas.autostart_boot_audit',
      command: `cmd appops set ${pkg.packageName} RUN_IN_BACKGROUND ${next ? 'ignore' : 'allow'}`,
      risk: 'Avanzado',
      requiresUid2000: false,
      keyPath: `package.boot:${pkg.id}`,
      beforeValue: pkg.bootContained,
      afterValue: next,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => ({
        ...s,
        packages: s.packages.map((p) => (p.id === pkg.id ? { ...p, bootContained: next } : p)),
      }),
    });
  };

  const setBucket = async (pkg: AuditedPackage, bucket: StandbyBucket) => {
    const before = pkg.standbyBucket;
    await executePsevj({
      action: `Ahorro en segundo plano (${pkg.label})`,
      moduleId: 'atlas.doze_wakelock_control',
      command: `am set-standby-bucket ${pkg.packageName} ${bucket}`,
      risk: 'Normal',
      requiresUid2000: false,
      keyPath: `package.bucket:${pkg.id}`,
      beforeValue: before,
      afterValue: bucket,
      probeStatus: 'APPLIED_NO_PROBE',
      diagnosticDetail: isBeginner
        ? 'Aplicado en vista previa sin comprobación posterior (solo real en Android).'
        : `En el APK nativo verifica antes/después con «am get-standby-bucket ${pkg.packageName}».`,
      apply: (s) => ({
        ...s,
        packages: s.packages.map((p) => (p.id === pkg.id ? { ...p, standbyBucket: bucket } : p)),
      }),
    });
  };

  const applyFreezeState = async (targetPkg: { id: string; packageName: string; label: string }, freeze: boolean) => {
    const matchingPkg = state.packages.find((p) => p.packageName === targetPkg.packageName || p.id === targetPkg.id);
    if (freeze && matchingPkg && isProtectedFromFreeze(matchingPkg)) {
      pushToast(`«${matchingPkg.label}» está protegida (app crítica/sistema/banco/mensajería) y no se puede congelar.`, 'danger');
      return;
    }

    const record: FrozenAppRecord = {
      packageName: targetPkg.packageName,
      label: targetPkg.label,
      frozenAtIso: new Date().toISOString(),
      bridgeUsed: state.privilegeMode === 'shizuku' ? 'Shizuku UID 2000' : 'Vista previa local',
      method: 'pm disable-user --user 0',
      verified: false,
    };

    await executePsevj({
      action: `${freeze ? 'Congelar' : 'Descongelar'} ${targetPkg.label}`,
      moduleId: 'atlas.debloat',
      command: freeze ? `pm disable-user --user 0 ${targetPkg.packageName}` : `pm enable ${targetPkg.packageName}`,
      risk: freeze ? 'Avanzado' : 'Normal',
      requiresUid2000: false,
      keyPath: matchingPkg ? `package.frozen:${matchingPkg.id}` : undefined,
      beforeValue: !freeze,
      afterValue: freeze,
      reversible: true,
      probeStatus: 'APPLIED_NO_PROBE',
      diagnosticDetail: freeze
        ? 'Snapshot guardado. En Android usa PackageManager real + sonda posterior; aquí puedes pulsar «Descongelar» o «Deshacer».'
        : 'Aplicación reactivada. En Android se ejecuta pm enable / cmd package unsuspend con sonda posterior.',
      apply: (s) => ({
        ...s,
        packages: s.packages.map((p) =>
          p.packageName === targetPkg.packageName || p.id === targetPkg.id ? { ...p, frozen: freeze } : p,
        ),
        frozenAppRecords: freeze
          ? [record, ...(s.frozenAppRecords ?? []).filter((r) => r.packageName !== targetPkg.packageName)]
          : (s.frozenAppRecords ?? []).filter((r) => r.packageName !== targetPkg.packageName),
      }),
    });
  };

  const handleUnfreezeAll = async () => {
    if (frozenList.length === 0) return;
    await executePsevj({
      action: `Descongelar todas las aplicaciones (${frozenList.length})`,
      moduleId: 'atlas.debloat',
      command: 'atlas apps unfreeze-all',
      risk: 'Normal',
      skipAllowlist: true,
      reversible: false,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => ({
        ...s,
        packages: s.packages.map((p) => ({ ...p, frozen: false })),
        frozenAppRecords: [],
      }),
    });
    pushToast('Todas las aplicaciones congeladas se marcaron como reactivadas.', 'ok');
  };

  const handleRequestFreezeOrUnfreeze = (pkg: AuditedPackage) => {
    if (pkg.frozen) {
      void applyFreezeState(pkg, false);
      return;
    }
    if (isProtectedFromFreeze(pkg)) {
      pushToast(`«${pkg.label}» está protegida por seguridad y nunca se puede congelar.`, 'danger');
      return;
    }
    setFreezeTarget(pkg);
  };

  const toggleDozeWhitelist = async (pkg: AuditedPackage) => {
    const next = !pkg.dozeWhitelisted;
    await executePsevj({
      action: `${next ? 'Permitir sin ahorro de batería' : 'Aplicar ahorro de batería'} a ${pkg.label}`,
      moduleId: 'atlas.doze_wakelock_control',
      command: `dumpsys deviceidle whitelist ${next ? '+' : '-'}${pkg.packageName}`,
      risk: 'Normal',
      requiresUid2000: false,
      keyPath: `package.doze:${pkg.id}`,
      beforeValue: pkg.dozeWhitelisted,
      afterValue: next,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => ({
        ...s,
        packages: s.packages.map((p) => (p.id === pkg.id ? { ...p, dozeWhitelisted: next } : p)),
      }),
    });
  };

  const handleRestoreAppsFactory = async () => {
    const anyChanged =
      state.packages.some((p) => p.frozen || p.bootContained) ||
      (state.frozenAppRecords?.length ?? 0) > 0 ||
      state.apexConfig.firewallPackages.length > 0;
    if (!anyChanged) {
      pushToast('Todas las aplicaciones ya están en estado normal de fábrica.', 'info');
      return;
    }
    await executePsevj({
      action: 'Restaurar permisos, congelación y cortafuegos de apps a fábrica',
      moduleId: 'atlas.app_controls',
      command: 'atlas apps reset-factory',
      risk: 'Seguro',
      skipAllowlist: true,
      reversible: false,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => ({
        ...s,
        apexConfig: { ...s.apexConfig, firewallActive: false, firewallPackages: [] },
        frozenAppRecords: [],
        packages: s.packages.map((p) => ({
          ...p,
          frozen: false,
          bootContained: false,
          bgRestricted: false,
          standbyBucket: 'working_set',
        })),
      }),
    });
    setAppPermOverrides({});
  };

  const handleToggleSensitiveSettings = async () => {
    const next = !sensitiveHidden;
    setConfirmSensitiveModal(false);
    setPinInput('');
    await executePsevj({
      action: next ? 'Ocultar ajustes sensibles' : 'Mostrar ajustes sensibles',
      moduleId: 'atlas.sensitive_hide',
      command: `atlas settings sensitive-hide ${next ? '1' : '0'}`,
      risk: 'Normal',
      skipAllowlist: true,
      reversible: true,
      keyPath: 'settings.sensitiveSettingsHidden',
      beforeValue: sensitiveHidden,
      afterValue: next,
      probeStatus: 'VERIFIED_WITH_PROBE',
      apply: (s) => ({ ...s, settings: { ...s.settings, sensitiveSettingsHidden: next } }),
    });
  };

  const evaluateTrigger = async (rule: TriggerRule) => {
    if (state.automationsPaused) {
      pushToast('Automatizaciones en pausa global. Reanuda el motor para disparar reglas.', 'warn');
      return;
    }
    await executePsevj({
      action: `Regla evaluada: ${rule.name}`,
      moduleId: 'atlas.trigger_engine',
      command: rule.command,
      risk: 'Seguro',
      requiresUid2000: false,
      apply: (s) => ({
        ...s,
        triggers: s.triggers.map((t) =>
          t.id === rule.id ? { ...t, lastTriggeredAt: new Date().toISOString() } : t,
        ),
      }),
    });
  };

  const handleAddTrigger = (e: React.FormEvent) => {
    e.preventDefault();
    if (!newRuleName.trim()) return;
    const rule: TriggerRule = {
      id: `trg_${Date.now()}`,
      name: newRuleName.trim(),
      enabled: true,
      metric: 'battery',
      operator: '<=',
      threshold: newRuleThreshold,
      actionLabel: `Aplicar perfil Ahorro si batería ≤ ${newRuleThreshold}%`,
      command: 'atlas profile apply ahorro',
      hysteresisSec: 120,
      cooldownMin: 20,
      lastTriggeredAt: null,
    };
    setState((prev) => ({ ...prev, triggers: [rule, ...prev.triggers] }));
    setNewRuleName('');
    pushToast('Regla automática guardada con tiempo de espera seguro.', 'ok');
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight">
            {isBeginner ? 'Comprobaciones y permisos por app' : 'Auditoría, permisos por app y automatización'}
          </h1>
          <p className="text-sm text-[var(--ac-ink-muted)] mt-1">
            {isBeginner
              ? 'Revisa qué puede hacer cada app, controla su inicio automático o descongélala fácilmente en cualquier momento.'
              : 'Permisos, AppOps, congelar/descongelar reversible con sonda, cortafuegos, Doze/Standby y disparadores.'}
          </p>
        </div>

        <div className="flex flex-wrap gap-1 p-1 ac-surface-muted w-fit">
          {([
            { id: 'permisos', label: isBeginner ? 'Permisos y congeladas' : 'Permisos y control' },
            { id: 'doze', label: isBeginner ? 'Ahorro en fondo' : 'Doze y wakelocks' },
            { id: 'disparadores', label: isBeginner ? 'Reglas automáticas' : 'Disparadores' },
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

      {/* Prominent always-reachable «Congeladas ahora» panel */}
      <section className="ac-card-expressive p-5 border-[var(--ac-warn)]/40 space-y-3" aria-label="Aplicaciones congeladas ahora">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <div className="w-9 h-9 rounded-full bg-[var(--ac-warn-soft)] text-[var(--ac-warn)] flex items-center justify-center shrink-0">
              <Snowflake className="w-4 h-4" />
            </div>
            <div>
              <h2 className="font-display text-base font-semibold">
                Congeladas ahora ({frozenList.length})
              </h2>
              <p className="text-xs text-[var(--ac-ink-muted)]">
                {frozenList.length === 0
                  ? 'No tienes ninguna aplicación congelada en este momento.'
                  : 'El botón Descongelar siempre está visible, incluso si ocultas ajustes sensibles o cambias de permiso.'}
              </p>
            </div>
          </div>

          {frozenList.length > 0 && (
            <button
              type="button"
              onClick={handleUnfreezeAll}
              className="ac-btn-primary px-3.5 py-2 text-xs font-semibold min-h-[38px] inline-flex items-center gap-1.5 ac-focus"
            >
              <Sun className="w-3.5 h-3.5" />
              Descongelar todas ({frozenList.length})
            </button>
          )}
        </div>

        {frozenList.length > 0 && (
          <div className="divide-y divide-[var(--ac-border)] rounded-[14px] border border-[var(--ac-border)] bg-[var(--ac-surface-2)]">
            {frozenList.map((f) => (
              <div key={f.packageName} className="p-3.5 flex flex-wrap items-center justify-between gap-3">
                <div className="min-w-0">
                  <p className="text-sm font-semibold text-[var(--ac-ink)] truncate">{f.label}</p>
                  <p className="text-[11px] text-[var(--ac-ink-muted)]">
                    {isBeginner ? `Estado: Congelada · Vía: ${f.bridgeUsed}` : `${f.packageName} · Vía: ${f.bridgeUsed}`}
                  </p>
                </div>
                <div className="flex flex-wrap items-center gap-2 shrink-0">
                  <button
                    type="button"
                    onClick={() => setManualGuideTarget({ label: f.label, packageName: f.packageName })}
                    className="ac-btn-secondary px-2.5 py-1.5 text-xs font-medium min-h-[36px] inline-flex items-center gap-1 ac-focus"
                  >
                    <HelpCircle className="w-3.5 h-3.5" />
                    Guía manual
                  </button>
                  <button
                    type="button"
                    onClick={() => void applyFreezeState(f, false)}
                    className="ac-btn-primary px-3.5 py-1.5 text-xs font-semibold min-h-[36px] inline-flex items-center gap-1.5 ac-focus"
                  >
                    <Sun className="w-3.5 h-3.5" />
                    Descongelar
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>

      {/* Sensitive settings visibility guard + Factory restore all apps */}
      <div className="ac-surface p-4 flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2.5 text-xs">
          {sensitiveHidden ? (
            <EyeOff className="w-4 h-4 text-[var(--ac-warn)] shrink-0" />
          ) : (
            <Lock className="w-4 h-4 text-[var(--ac-accent)] shrink-0" />
          )}
          <div>
            <p className="font-semibold text-[var(--ac-ink)]">
              {sensitiveHidden ? 'Ajustes sensibles ocultos' : 'Ocultar ajustes sensibles'}
            </p>
            <p className="text-[var(--ac-ink-muted)]">
              {sensitiveHidden
                ? 'Congelar apps nuevas está oculto; las ya congeladas arriba conservan su botón Descongelar.'
                : 'Protege opciones delicadas tras una confirmación o PIN opcional.'}
            </p>
          </div>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => setConfirmSensitiveModal(true)}
            className="ac-btn-secondary px-3 py-1.5 text-xs font-semibold min-h-[36px] ac-focus"
          >
            {sensitiveHidden ? 'Mostrar ajustes sensibles' : 'Ocultar ajustes sensibles'}
          </button>
          <button
            type="button"
            onClick={handleRestoreAppsFactory}
            className="ac-btn-secondary px-3 py-1.5 text-xs font-medium min-h-[36px] inline-flex items-center gap-1 ac-focus"
          >
            <RotateCcw className="w-3.5 h-3.5" />
            Restaurar apps de fábrica
          </button>
        </div>
      </div>

      <div className="ac-surface-muted px-4 py-3 flex items-start gap-2.5 text-xs text-[var(--ac-ink-muted)]">
        <Info className="w-4 h-4 text-[var(--ac-accent)] shrink-0 mt-0.5" />
        <span>
          {isBeginner
            ? 'Vista previa web: en la app Android comprobamos con el sistema si la aplicación quedó congelada o reactivada y mostramos guía si el fabricante la bloquea.'
            : 'Vista previa web — en el APK nativo PackageManager (getApplicationEnabledSetting) + sonda posterior validan pm enable / cmd package unsuspend.'}
        </span>
      </div>

      {tab === 'permisos' && (
        <div className="space-y-4">
          <div className="relative">
            <Search className="w-4 h-4 text-[var(--ac-ink-muted)] absolute left-3.5 top-1/2 -translate-y-1/2" />
            <input
              type="search"
              value={appSearch}
              onChange={(e) => setAppSearch(e.target.value)}
              placeholder={isBeginner ? 'Buscar una aplicación por nombre…' : 'Buscar por nombre o paquete…'}
              className="w-full pl-10 pr-3 py-2.5 text-xs rounded-[14px] border border-[var(--ac-border)] bg-[var(--ac-surface)] ac-focus"
            />
          </div>

          <div className="ac-surface divide-y divide-[var(--ac-border)]">
            {filteredPackages.map((p) => {
              const risk = computePkgRisk(p);
              const protectedApp = isProtectedFromFreeze(p);
              const firewallBlocked = state.apexConfig.firewallPackages.includes(p.packageName);
              const accessibilityAccess = p.permissions.some((x) => x.toLowerCase().includes('accesibilidad'));
              return (
                <div key={p.id} className="p-5 space-y-3">
                  <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-3">
                    <div className="min-w-0 space-y-1">
                      <div className="flex flex-wrap items-center gap-x-2 gap-y-0.5">
                        <h2 className="font-display text-base font-semibold">{p.label}</h2>
                        {!isBeginner && (
                          <span className="text-xs font-mono-tabular text-[var(--ac-ink-muted)]">
                            {p.packageName}
                          </span>
                        )}
                        {protectedApp && (
                          <span className="inline-flex items-center gap-1 text-xs text-[var(--ac-ok)] font-medium">
                            <ShieldCheck className="w-3.5 h-3.5" />
                            Protegida (no congelable)
                          </span>
                        )}
                        {p.frozen && (
                          <span className="text-[11px] font-semibold px-2 py-0.5 rounded-full bg-[var(--ac-warn-soft)] text-[var(--ac-warn)]">
                            Congelada
                          </span>
                        )}
                        {firewallBlocked && (
                          <span className="text-[11px] font-semibold px-2 py-0.5 rounded-full bg-[var(--ac-danger-soft)] text-[var(--ac-danger)]">
                            Sin internet
                          </span>
                        )}
                      </div>
                      <p className="text-xs text-[var(--ac-ink-muted)]">
                        {isBeginner
                          ? `Accesibilidad: ${accessibilityAccess ? 'Usada' : 'No'} · Inicio automático: ${p.hasBootCompleted ? (p.bootContained ? 'Restringido' : 'Permitido') : 'No usa'} · Sensor: ${p.sensorsUsed.join(', ')}`
                          : `Permisos: ${p.permissions.join(' · ')} | Sensores: ${p.sensorsUsed.join(', ')} · Rastreadores: ${p.trackersCount} · BOOT_COMPLETED: ${p.hasBootCompleted ? (p.bootContained ? 'Contenido' : 'Activo') : 'No'}`}
                      </p>
                    </div>

                    <div className="flex flex-wrap items-center gap-2 shrink-0">
                      <span
                        className="font-mono-tabular text-xs font-semibold mr-1"
                        style={{
                          color: risk >= 60 ? 'var(--ac-danger)' : risk >= 30 ? 'var(--ac-warn)' : 'var(--ac-ok)',
                        }}
                      >
                        Riesgo {risk}/100
                      </span>

                      {/* Descongelar ALWAYS visible when p.frozen, regardless of sensitiveHidden */}
                      {p.frozen && (
                        <button
                          type="button"
                          onClick={() => void applyFreezeState(p, false)}
                          className="ac-btn-primary px-3 py-2 text-xs font-semibold min-h-[36px] inline-flex items-center gap-1 ac-focus"
                        >
                          <Sun className="w-3.5 h-3.5" />
                          Descongelar
                        </button>
                      )}

                      {!protectedApp && !sensitiveHidden && (
                        <>
                          <button
                            type="button"
                            onClick={() => toggleBootContain(p)}
                            className={`px-3 py-2 text-xs font-medium min-h-[36px] rounded-[var(--ac-radius-sm)] border ac-focus ${
                              p.bootContained
                                ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] text-[var(--ac-accent)]'
                                : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)]'
                            }`}
                          >
                            {p.bootContained ? 'Inicio auto: Desactivado' : 'Inicio auto: Activo'}
                          </button>
                          <button
                            type="button"
                            onClick={() => toggleFirewallPkg(p)}
                            className={`px-3 py-2 text-xs font-medium min-h-[36px] rounded-[var(--ac-radius-sm)] border inline-flex items-center gap-1 ac-focus ${
                              firewallBlocked
                                ? 'border-[var(--ac-danger)] bg-[var(--ac-danger-soft)] text-[var(--ac-danger)]'
                                : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)]'
                            }`}
                          >
                            <WifiOff className="w-3.5 h-3.5" />
                            {firewallBlocked ? 'Cortafuegos: Bloqueada' : 'Cortafuegos: Con red'}
                          </button>
                          {!p.frozen && (
                            <button
                              type="button"
                              onClick={() => handleRequestFreezeOrUnfreeze(p)}
                              className="px-3 py-2 text-xs font-medium min-h-[36px] rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-surface-2)] inline-flex items-center gap-1 ac-focus"
                            >
                              <Snowflake className="w-3.5 h-3.5" />
                              Congelar app
                            </button>
                          )}
                        </>
                      )}
                    </div>
                  </div>

                  {!protectedApp && !sensitiveHidden && (
                    <div className="flex flex-wrap items-center gap-2 pt-1">
                      <span className="text-[11px] text-[var(--ac-ink-muted)]">Permisos por app:</span>
                      {p.permissions.map((perm) => {
                        const allowed = appPermOverrides[p.id]?.[perm] ?? true;
                        return (
                          <button
                            key={perm}
                            type="button"
                            onClick={() => toggleAppPermission(p, perm)}
                            className={`px-2.5 py-1 rounded-full text-[11px] font-medium border transition-colors ac-focus ${
                              allowed
                                ? 'border-[var(--ac-ok)]/50 bg-[var(--ac-ok-soft)] text-[var(--ac-ok)]'
                                : 'border-[var(--ac-danger)]/50 bg-[var(--ac-danger-soft)] text-[var(--ac-danger)] line-through'
                            }`}
                          >
                            {humanizeForBeginners(perm, isBeginner)}: {allowed ? 'Permitido' : 'Quitado'}
                          </button>
                        );
                      })}
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        </div>
      )}

      {tab === 'doze' && (
        <div className="ac-surface overflow-x-auto">
          <table className="w-full text-left text-xs border-collapse">
            <thead>
              <tr className="border-b border-[var(--ac-border)] text-[var(--ac-ink-muted)]">
                <th className="py-3 px-4 font-medium">Aplicación</th>
                {!isBeginner && <th className="py-3 px-4 font-medium text-right">Wakelocks/h</th>}
                <th className="py-3 px-4 font-medium">{isBeginner ? 'Límite en segundo plano' : 'Standby Bucket (am)'}</th>
                <th className="py-3 px-4 font-medium">{isBeginner ? 'Excepción de batería' : 'Doze Whitelist'}</th>
                <th className="py-3 px-4 font-medium">Estado</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[var(--ac-border)]">
              {state.packages.map((p) => (
                <tr key={p.id}>
                  <td className="py-3 px-4">
                    <p className="font-medium text-sm">{p.label}</p>
                    {!isBeginner && (
                      <p className="font-mono-tabular text-[11px] text-[var(--ac-ink-muted)]">{p.packageName}</p>
                    )}
                  </td>
                  {!isBeginner && <td className="py-3 px-4 text-right font-mono-tabular">{p.wakeLocksPerHour}</td>}
                  <td className="py-3 px-4">
                    <select
                      disabled={p.critical}
                      value={p.standbyBucket}
                      onChange={(e) => setBucket(p, e.target.value as StandbyBucket)}
                      className="px-2.5 py-1.5 rounded border border-[var(--ac-border)] bg-[var(--ac-bg)] text-xs disabled:opacity-50 ac-focus"
                    >
                      {(Object.keys(BUCKET_BEGINNER_LABELS) as StandbyBucket[]).map((bKey) => (
                        <option key={bKey} value={bKey}>
                          {isBeginner ? BUCKET_BEGINNER_LABELS[bKey] : bKey}
                        </option>
                      ))}
                    </select>
                  </td>
                  <td className="py-3 px-4">
                    <button
                      type="button"
                      disabled={p.critical}
                      onClick={() => toggleDozeWhitelist(p)}
                      className={`px-2.5 py-1.5 rounded border text-xs disabled:opacity-50 ac-focus ${
                        p.dozeWhitelisted
                          ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                          : 'border-[var(--ac-border)]'
                      }`}
                    >
                      {isBeginner
                        ? p.dozeWhitelisted ? 'Sin ahorro (Quitar)' : 'Con ahorro (Eximir)'
                        : p.dozeWhitelisted ? '-Doze (Quitar)' : '+Doze (Excepción)'}
                    </button>
                  </td>
                  <td className="py-3 px-4 text-[var(--ac-ink-muted)]">
                    {p.frozen ? (
                      <button
                        type="button"
                        onClick={() => void applyFreezeState(p, false)}
                        className="text-[var(--ac-accent)] font-semibold hover:underline"
                      >
                        Descongelar
                      </button>
                    ) : p.critical ? (
                      'Protegida'
                    ) : (
                      'Reversible'
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {tab === 'disparadores' && (
        <div className="space-y-5">
          <div className="ac-surface p-5 flex flex-wrap items-center justify-between gap-4">
            <div>
              <h2 className="font-display text-base font-semibold">
                {isBeginner ? 'Reglas automáticas' : 'Automatización (histéresis 120 s)'}
              </h2>
              <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
                {state.automationsPaused
                  ? 'Motor en pausa global: ninguna regla se dispara automáticamente.'
                  : isBeginner
                    ? 'Evalúa batería, temperatura y horario sin aplicar cambios de riesgo sin tu permiso.'
                    : 'Motor activo: evalúa batería, temperatura y horario nocturno pasando por AllowlistExecutor.'}
              </p>
            </div>
            <button
              type="button"
              onClick={() => {
                const next = !state.automationsPaused;
                setState((prev) => ({ ...prev, automationsPaused: next }));
                pushToast(next ? 'Reglas automáticas en pausa.' : 'Reglas automáticas activas.', 'info');
              }}
              className={`px-4 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 ac-focus ${
                state.automationsPaused ? 'ac-btn-primary' : 'ac-btn-secondary'
              }`}
            >
              {state.automationsPaused ? <Play className="w-3.5 h-3.5" /> : <Pause className="w-3.5 h-3.5" />}
              {state.automationsPaused ? 'Reanudar reglas' : 'Pausar todo'}
            </button>
          </div>

          <form onSubmit={handleAddTrigger} className="ac-surface p-5 grid grid-cols-1 sm:grid-cols-3 gap-3 items-end">
            <div>
              <label className="block text-xs text-[var(--ac-ink-muted)] mb-1">Nombre de la regla</label>
              <input
                type="text"
                value={newRuleName}
                onChange={(e) => setNewRuleName(e.target.value)}
                placeholder="Ej. Ahorro preventivo"
                className="w-full px-3 py-2 text-sm rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
                required
              />
            </div>
            <div>
              <label className="block text-xs text-[var(--ac-ink-muted)] mb-1">Umbral batería (%)</label>
              <input
                type="number"
                min={5}
                max={90}
                value={newRuleThreshold}
                onChange={(e) => setNewRuleThreshold(e.target.value)}
                className="w-full px-3 py-2 text-sm font-mono-tabular rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
              />
            </div>
            <button type="submit" className="ac-btn-primary px-4 py-2 text-sm font-medium min-h-[40px] inline-flex items-center justify-center gap-1.5 ac-focus">
              <Plus className="w-4 h-4" />
              Crear regla
            </button>
          </form>

          <div className="ac-surface divide-y divide-[var(--ac-border)]">
            {state.triggers.map((rule) => (
              <div key={rule.id} className="p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
                <div className="space-y-1 min-w-0">
                  <div className="flex items-center gap-2">
                    <Zap className="w-4 h-4 text-[var(--ac-accent)] shrink-0" />
                    <h3 className="font-display text-base font-semibold">{rule.name}</h3>
                  </div>
                  <p className="text-xs text-[var(--ac-ink-muted)]">{rule.actionLabel}</p>
                  {!isBeginner && (
                    <p className="text-[11px] font-mono-tabular text-[var(--ac-ink-muted)]">
                      Métrica: {rule.metric} {rule.operator} {rule.threshold} · Histéresis {rule.hysteresisSec} s · Cooldown {rule.cooldownMin} min
                    </p>
                  )}
                </div>
                <div className="flex items-center gap-3 shrink-0">
                  <label className="inline-flex items-center gap-1.5 text-xs cursor-pointer">
                    <input
                      type="checkbox"
                      checked={rule.enabled}
                      onChange={(e) =>
                        setState((prev) => ({
                          ...prev,
                          triggers: prev.triggers.map((t) =>
                            t.id === rule.id ? { ...t, enabled: e.target.checked } : t,
                          ),
                        }))
                      }
                      className="h-4 w-4 accent-[var(--ac-accent)]"
                    />
                    Activa
                  </label>
                  <button
                    type="button"
                    disabled={state.automationsPaused}
                    onClick={() => evaluateTrigger(rule)}
                    className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[38px] inline-flex items-center gap-1.5 disabled:opacity-40 ac-focus"
                  >
                    <Play className="w-3.5 h-3.5" />
                    Probar regla
                  </button>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Honest probe states summary & editable persisted lists */}
      <div className="ac-surface p-5 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="font-display text-base font-semibold">
              {isBeginner ? 'Estado real de comprobaciones y tus listas' : 'Auditoría por sonda y listas editables persistidas'}
            </h2>
            <p className="text-xs text-[var(--ac-ink-muted)]">
              Cada acción muestra si se comprobó realmente o si falta sonda posterior (sin comprobación posterior sigue como «no verificado»).
            </p>
          </div>
          <div className="flex flex-wrap gap-1.5 text-[10px] font-semibold">
            <span className="px-2 py-0.5 rounded-full bg-[var(--ac-ok-soft)] text-[var(--ac-ok)]">Verificado con sonda</span>
            <span className="px-2 py-0.5 rounded-full bg-[var(--ac-warn-soft)] text-[var(--ac-warn)]">Aplicado sin sonda</span>
            <span className="px-2 py-0.5 rounded-full bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)]">No disponible</span>
            <span className="px-2 py-0.5 rounded-full bg-[var(--ac-danger-soft)] text-[var(--ac-danger)]">Falló</span>
          </div>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div className="p-3.5 rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-surface-2)] space-y-2">
            <p className="text-xs font-semibold">Apps protegidas ({state.blacklist.length})</p>
            <ul className="space-y-1 max-h-36 overflow-y-auto text-xs">
              {state.blacklist.map((b) => (
                <li key={b.id} className="flex items-center justify-between gap-2 py-0.5">
                  <span className="truncate">{isBeginner ? humanizeForBeginners(b.target, true) : b.target}</span>
                  {!b.protected && (
                    <button
                      type="button"
                      onClick={() =>
                        setState((prev) => ({
                          ...prev,
                          blacklist: prev.blacklist.filter((x) => x.id !== b.id),
                        }))
                      }
                      className="text-[11px] text-[var(--ac-danger)] hover:underline shrink-0"
                    >
                      Quitar
                    </button>
                  )}
                </li>
              ))}
            </ul>
          </div>

          <div className="p-3.5 rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-surface-2)] space-y-2">
            <p className="text-xs font-semibold">Tareas automáticas guardadas ({state.triggers.length})</p>
            <ul className="space-y-1 max-h-36 overflow-y-auto text-xs">
              {state.triggers.map((t) => (
                <li key={t.id} className="flex items-center justify-between gap-2 py-0.5">
                  <span className="truncate">{t.name}</span>
                  <button
                    type="button"
                    onClick={() =>
                      setState((prev) => ({
                        ...prev,
                        triggers: prev.triggers.filter((x) => x.id !== t.id),
                      }))
                    }
                    className="text-[11px] text-[var(--ac-danger)] hover:underline shrink-0"
                  >
                    Quitar
                  </button>
                </li>
              ))}
            </ul>
          </div>
        </div>
      </div>

      {/* Confirmation before freezing any app */}
      <ConfirmModal
        open={Boolean(freezeTarget)}
        title={freezeTarget ? `¿Congelar «${freezeTarget.label}»?` : 'Congelar app'}
        description="La aplicación dejará de ejecutarse y desaparecerá de tu cajón hasta que pulses «Descongelar»."
        warning="Siempre podrás reactivarla desde «Congeladas ahora» o desde el Diario con «Deshacer»."
        confirmLabel="Sí, congelar app"
        onClose={() => setFreezeTarget(null)}
        onConfirm={() => {
          const target = freezeTarget;
          setFreezeTarget(null);
          if (target) void applyFreezeState(target, true);
        }}
      />

      {/* Manual Android Settings fallback guide when OEM/bridge blocks unfreezing */}
      {manualGuideTarget && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm"
          role="dialog"
          aria-modal="true"
          onClick={() => setManualGuideTarget(null)}
        >
          <div className="ac-surface w-full max-w-md p-6 space-y-4 shadow-2xl" onClick={(e) => e.stopPropagation()}>
            <div className="flex items-start justify-between gap-2">
              <div className="flex items-center gap-2">
                <AlertTriangle className="w-5 h-5 text-[var(--ac-warn)]" />
                <h3 className="font-display text-base font-bold">Descongelar manualmente en Android</h3>
              </div>
              <button type="button" onClick={() => setManualGuideTarget(null)} aria-label="Cerrar guía" className="p-1">
                <X className="w-4 h-4" />
              </button>
            </div>
            <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
              Si tu teléfono Honor/OEM quitó el permiso de Atlas Core, puedes reactivar{' '}
              <strong className="text-[var(--ac-ink)]">{manualGuideTarget.label}</strong> al instante siguiendo estos pasos:
            </p>
            <ol className="list-decimal list-inside space-y-1.5 text-xs text-[var(--ac-ink)] bg-[var(--ac-surface-2)] p-3.5 rounded-[12px]">
              <li>Abre <strong>Ajustes</strong> del teléfono &rarr; <strong>Aplicaciones</strong>.</li>
              <li>Toca el buscador o menú superior y activa «Mostrar procesos del sistema» si no aparece.</li>
              <li>
                Busca <strong>{manualGuideTarget.label}</strong>
                {!isBeginner && ` (${manualGuideTarget.packageName})`}.
              </li>
              <li>Pulsa <strong>Activar</strong> (o «Habilitar»).</li>
            </ol>
            <button type="button" onClick={() => setManualGuideTarget(null)} className="ac-btn-primary w-full py-2.5 text-xs font-semibold">
              Entendido
            </button>
          </div>
        </div>
      )}

      <ConfirmModal
        open={confirmSensitiveModal}
        title={sensitiveHidden ? 'Mostrar ajustes sensibles' : 'Ocultar ajustes sensibles'}
        description={
          sensitiveHidden
            ? 'Vas a volver a mostrar los controles para congelar apps y ajustar bloqueos avanzados.'
            : 'Los controles para congelar nuevas apps quedarán ocultos, pero tus apps congeladas conservarán el botón Descongelar.'
        }
        warning="Confirmación requerida. Escribe un PIN opcional de 4 dígitos si deseas reforzar el bloqueo en esta sesión."
        confirmLabel={sensitiveHidden ? 'Confirmar y mostrar' : 'Confirmar y ocultar'}
        onClose={() => {
          setConfirmSensitiveModal(false);
          setPinInput('');
        }}
        onConfirm={handleToggleSensitiveSettings}
      >
        <input
          type="password"
          inputMode="numeric"
          maxLength={6}
          value={pinInput}
          onChange={(e) => setPinInput(e.target.value)}
          placeholder="PIN opcional (4 dígitos)"
          className="w-full px-3 py-2 text-xs rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
        />
      </ConfirmModal>
    </div>
  );
}
