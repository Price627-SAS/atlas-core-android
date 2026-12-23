import React, { useState } from 'react';
import { Info, Pause, Play, Plus, ShieldCheck, Zap } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { AuditedPackage, StandbyBucket, TriggerRule } from '../types/atlas';

function computePkgRisk(p: AuditedPackage): number {
  if (p.critical) return 5;
  let score = p.trackersCount * 14;
  if (p.permissions.some((x) => x.toLowerCase().includes('fondo'))) score += 20;
  if (p.hasBootCompleted && !p.bootContained) score += 15;
  if (p.wakeLocksPerHour > 10 && !p.bgRestricted) score += 15;
  return Math.min(100, score);
}

export function AuditoriaView() {
  const { state, setState, executePsevj, pushToast } = useAtlas();
  const [tab, setTab] = useState<'permisos' | 'doze' | 'disparadores'>('permisos');
  const [newRuleName, setNewRuleName] = useState('');
  const [newRuleThreshold, setNewRuleThreshold] = useState('25');

  const toggleBootContain = async (pkg: AuditedPackage) => {
    const next = !pkg.bootContained;
    await executePsevj({
      action: `${next ? 'Contener' : 'Restaurar'} segundo plano / BOOT_COMPLETED de ${pkg.label}`,
      moduleId: 'atlas.autostart_boot_audit',
      command: `cmd appops set ${pkg.packageName} RUN_IN_BACKGROUND ${next ? 'ignore' : 'allow'}`,
      risk: 'Avanzado',
      requiresUid2000: true,
      keyPath: `package.boot:${pkg.id}`,
      beforeValue: pkg.bootContained,
      afterValue: next,
      apply: (s) => ({
        ...s,
        packages: s.packages.map((p) => (p.id === pkg.id ? { ...p, bootContained: next } : p)),
      }),
    });
  };

  const setBucket = async (pkg: AuditedPackage, bucket: StandbyBucket) => {
    const before = pkg.standbyBucket;
    await executePsevj({
      action: `Ahorro en segundo plano (${pkg.label}: ${before} → ${bucket})`,
      moduleId: 'atlas.doze_wakelock_control',
      command: `am set-standby-bucket ${pkg.packageName} ${bucket}`,
      risk: 'Normal',
      requiresUid2000: true,
      keyPath: `package.bucket:${pkg.id}`,
      beforeValue: before,
      afterValue: bucket,
      diagnosticDetail: `En el APK nativo verifica antes/después con «am get-standby-bucket ${pkg.packageName}» (algunos OEM retrasan el cambio).`,
      apply: (s) => ({
        ...s,
        packages: s.packages.map((p) => (p.id === pkg.id ? { ...p, standbyBucket: bucket } : p)),
      }),
    });
  };

  const toggleFreeze = async (pkg: AuditedPackage) => {
    const next = !pkg.frozen;
    await executePsevj({
      action: `${next ? 'Congelar' : 'Reactivar'} usuario 0: ${pkg.label}`,
      moduleId: 'atlas.debloat',
      command: next ? `pm disable-user --user 0 ${pkg.packageName}` : `pm enable ${pkg.packageName}`,
      risk: next ? 'Avanzado' : 'Normal',
      requiresUid2000: true,
      keyPath: `package.frozen:${pkg.id}`,
      beforeValue: pkg.frozen,
      afterValue: next,
      apply: (s) => ({
        ...s,
        packages: s.packages.map((p) => (p.id === pkg.id ? { ...p, frozen: next } : p)),
      }),
    });
  };

  const toggleDozeWhitelist = async (pkg: AuditedPackage) => {
    const next = !pkg.dozeWhitelisted;
    await executePsevj({
      action: `${next ? 'Añadir a' : 'Quitar de'} Doze whitelist: ${pkg.label}`,
      moduleId: 'atlas.doze_wakelock_control',
      command: `dumpsys deviceidle whitelist ${next ? '+' : '-'}${pkg.packageName}`,
      risk: 'Normal',
      requiresUid2000: true,
      keyPath: `package.doze:${pkg.id}`,
      beforeValue: pkg.dozeWhitelisted,
      afterValue: next,
      apply: (s) => ({
        ...s,
        packages: s.packages.map((p) => (p.id === pkg.id ? { ...p, dozeWhitelisted: next } : p)),
      }),
    });
  };

  const evaluateTrigger = async (rule: TriggerRule) => {
    if (state.automationsPaused) {
      pushToast('Automatizaciones en pausa global. Reanuda el motor para disparar reglas.', 'warn');
      return;
    }
    await executePsevj({
      action: `Disparador evaluado: ${rule.name}`,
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
    pushToast('Regla de disparador persistida con histéresis de 120 s.', 'ok');
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight">Auditoría y automatización</h1>
          <p className="text-sm text-[var(--ac-ink-muted)] mt-1">
            Permisos, sensores, BOOT_COMPLETED, Doze/Standby y disparadores con histéresis de 120 s.
          </p>
        </div>

        <div className="flex flex-wrap gap-1 p-1 ac-surface-muted w-fit">
          {([
            { id: 'permisos', label: 'Permisos y sensores' },
            { id: 'doze', label: 'Doze y wakelocks' },
            { id: 'disparadores', label: 'Disparadores' },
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

      <div className="ac-surface-muted px-4 py-3 flex items-start gap-2.5 text-xs text-[var(--ac-ink-muted)]">
        <Info className="w-4 h-4 text-[var(--ac-accent)] shrink-0 mt-0.5" />
        <span>
          Vista previa web — en el APK nativo `PackageManager` y `SensorManager` auditan todas las aplicaciones reales instaladas en tu teléfono.
        </span>
      </div>

      {tab === 'permisos' && (
        <div className="ac-surface divide-y divide-[var(--ac-border)]">
          {state.packages.map((p) => {
            const risk = computePkgRisk(p);
            return (
              <div key={p.id} className="p-5 flex flex-col lg:flex-row lg:items-center justify-between gap-4">
                <div className="min-w-0 space-y-1">
                  <div className="flex flex-wrap items-center gap-x-2 gap-y-0.5">
                    <h2 className="font-display text-base font-semibold">{p.label}</h2>
                    <span className="text-xs font-mono-tabular text-[var(--ac-ink-muted)]">
                      {p.packageName}
                    </span>
                    {p.critical && (
                      <span className="inline-flex items-center gap-1 text-xs text-[var(--ac-ok)] font-medium">
                        <ShieldCheck className="w-3.5 h-3.5" />
                        Excluida por seguridad
                      </span>
                    )}
                  </div>
                  <p className="text-xs text-[var(--ac-ink-muted)]">
                    Permisos: {p.permissions.join(' · ')}
                  </p>
                  <p className="text-xs text-[var(--ac-ink-muted)] tabular-nums">
                    Sensores: {p.sensorsUsed.join(', ')} · Rastreadores: {p.trackersCount} · BOOT_COMPLETED: {p.hasBootCompleted ? (p.bootContained ? 'Contenido' : 'Activo') : 'No'}
                  </p>
                </div>

                <div className="flex flex-wrap items-center gap-3 shrink-0">
                  <span
                    className="font-mono-tabular text-xs font-semibold"
                    style={{
                      color: risk >= 60 ? 'var(--ac-danger)' : risk >= 30 ? 'var(--ac-warn)' : 'var(--ac-ok)',
                    }}
                  >
                    Riesgo {risk}/100
                  </span>

                  {!p.critical && (
                    <>
                      <button
                        type="button"
                        onClick={() => toggleBootContain(p)}
                        className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[38px] whitespace-nowrap ac-focus"
                      >
                        {p.bootContained ? 'Permitir fondo' : 'Fondo Off'}
                      </button>
                      <button
                        type="button"
                        onClick={() => toggleFreeze(p)}
                        className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[38px] whitespace-nowrap ac-focus"
                      >
                        {p.frozen ? 'Reactivar' : 'Congelar (u0)'}
                      </button>
                    </>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      )}

      {tab === 'doze' && (
        <div className="ac-surface overflow-x-auto">
          <table className="w-full text-left text-xs border-collapse">
            <thead>
              <tr className="border-b border-[var(--ac-border)] text-[var(--ac-ink-muted)]">
                <th className="py-3 px-4 font-medium">Aplicación</th>
                <th className="py-3 px-4 font-medium text-right">Wakelocks/h</th>
                <th className="py-3 px-4 font-medium">Standby Bucket (am)</th>
                <th className="py-3 px-4 font-medium">Doze Whitelist</th>
                <th className="py-3 px-4 font-medium">Estado</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[var(--ac-border)]">
              {state.packages.map((p) => (
                <tr key={p.id}>
                  <td className="py-3 px-4">
                    <p className="font-medium text-sm">{p.label}</p>
                    <p className="font-mono-tabular text-[11px] text-[var(--ac-ink-muted)]">{p.packageName}</p>
                  </td>
                  <td className="py-3 px-4 text-right font-mono-tabular">{p.wakeLocksPerHour}</td>
                  <td className="py-3 px-4">
                    <select
                      disabled={p.critical}
                      value={p.standbyBucket}
                      onChange={(e) => setBucket(p, e.target.value as StandbyBucket)}
                      className="px-2.5 py-1.5 rounded border border-[var(--ac-border)] bg-[var(--ac-bg)] font-mono-tabular text-xs disabled:opacity-50 ac-focus"
                    >
                      <option value="active">active</option>
                      <option value="working_set">working_set</option>
                      <option value="frequent">frequent</option>
                      <option value="rare">rare</option>
                      <option value="restricted">restricted</option>
                    </select>
                  </td>
                  <td className="py-3 px-4">
                    <button
                      type="button"
                      disabled={p.critical}
                      onClick={() => toggleDozeWhitelist(p)}
                      className={`px-2.5 py-1.5 rounded border font-mono-tabular text-xs disabled:opacity-50 ac-focus ${
                        p.dozeWhitelisted
                          ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                          : 'border-[var(--ac-border)]'
                      }`}
                    >
                      {p.dozeWhitelisted ? '-Doze (Quitar)' : '+Doze (Excepción)'}
                    </button>
                  </td>
                  <td className="py-3 px-4 text-[var(--ac-ink-muted)]">
                    {p.critical ? 'Exclusión crítica' : p.frozen ? 'Congelada' : 'Reversible'}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {tab === 'disparadores' && (
        <div className="space-y-5">
          {/* Global pause matching APK OptimizarScreen */}
          <div className="ac-surface p-5 flex flex-wrap items-center justify-between gap-4">
            <div>
              <h2 className="font-display text-base font-semibold">Automatización (histéresis 120 s)</h2>
              <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
                {state.automationsPaused
                  ? 'Motor en pausa global: ninguna regla se dispara automáticamente.'
                  : 'Motor activo: evalúa batería, temperatura y horario nocturno pasando por AllowlistExecutor.'}
              </p>
            </div>
            <button
              type="button"
              onClick={() => {
                const next = !state.automationsPaused;
                setState((prev) => ({ ...prev, automationsPaused: next }));
                pushToast(next ? 'Automatizaciones pausadas globalmente.' : 'Automatizaciones activas.', 'info');
              }}
              className={`px-4 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 ac-focus ${
                state.automationsPaused ? 'ac-btn-primary' : 'ac-btn-secondary'
              }`}
            >
              {state.automationsPaused ? <Play className="w-3.5 h-3.5" /> : <Pause className="w-3.5 h-3.5" />}
              {state.automationsPaused ? 'Reanudar motor' : 'Pausar todo'}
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
              Crear regla (histéresis 120 s)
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
                  <p className="text-[11px] font-mono-tabular text-[var(--ac-ink-muted)]">
                    Métrica: {rule.metric} {rule.operator} {rule.threshold} · Histéresis {rule.hysteresisSec} s · Cooldown {rule.cooldownMin} min · {rule.lastTriggeredAt ? `Última: ${new Date(rule.lastTriggeredAt).toLocaleTimeString()}` : 'Sin disparos recientes'}
                  </p>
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
    </div>
  );
}
