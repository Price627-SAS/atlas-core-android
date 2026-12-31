import React, { useState } from 'react';
import { Lock, Plus, RotateCcw, ShieldCheck, Trash2, Unlock, Download } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { FACTORY_ALLOWLIST, FACTORY_BLACKLIST } from '../core/defaults';
import { hasInjectionChars } from '../core/allowlist';
import { hmacSha256Hex } from '../core/crypto';
import { AllowlistRule, AtlasRoute, BlacklistEntry, NavSection, RiskLevel } from '../types/atlas';
import { ConfirmModal } from './ConfirmModal';
import { SignedCatalogPanel } from './SignedCatalogPanel';
import { AtlasCatalogIcon } from './AtlasIcons';

interface ModulosViewProps {
  onNavigate?: (target: NavSection | AtlasRoute) => void;
  initialQuery?: string;
}

export function ModulosView({ onNavigate, initialQuery }: ModulosViewProps = {}) {
  const { state, setState, executePsevj, pushToast } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';
  const [tab, setTab] = useState<'declarativos' | 'whitelist' | 'blacklist'>('declarativos');

  // Allowlist form
  const [wlPrefix, setWlPrefix] = useState('settings put global');
  const [wlSub, setWlSub] = useState('');
  const [wlVals, setWlVals] = useState('0 | 1');
  const [wlRisk, setWlRisk] = useState<RiskLevel>('Normal');

  // Blacklist form
  const [blTarget, setBlTarget] = useState('');
  const [blKind, setBlKind] = useState<'package' | 'action'>('package');
  const [blReason, setBlReason] = useState('');
  const [unlockTarget, setUnlockTarget] = useState<BlacklistEntry | null>(null);

  const handleAddAllowlist = (e: React.FormEvent) => {
    e.preventDefault();
    if (!wlSub.trim()) return;
    if (hasInjectionChars(wlPrefix) || hasInjectionChars(wlSub)) {
      pushToast('Rechazado: se detectaron metacaracteres de inyección.', 'danger');
      return;
    }
    const rule: AllowlistRule = {
      id: `wl.custom_${Date.now()}`,
      prefix: wlPrefix.trim(),
      subcommand: wlSub.trim(),
      allowedValues: wlVals.trim() || 'validado',
      risk: wlRisk,
      enabled: true,
      description: 'Regla personalizada añadida por el usuario.',
      isFactory: false,
    };
    setState((prev) => ({ ...prev, allowlist: [rule, ...prev.allowlist] }));
    setWlSub('');
    pushToast('Regla añadida a la Lista Blanca.', 'ok');
  };

  const handleExportSignedLists = async () => {
    const payload = { allowlist: state.allowlist, blacklist: state.blacklist, exportedAt: new Date().toISOString() };
    const hmac = await hmacSha256Hex(JSON.stringify(payload));
    const blob = new Blob([JSON.stringify({ ...payload, hmac }, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `atlas-core-lists-${Date.now()}.json`;
    a.click();
    URL.revokeObjectURL(url);
    pushToast(isBeginner ? 'Listas guardadas con sello de seguridad.' : 'Listas exportadas con firma HMAC-SHA256.', 'ok');
  };

  const handleAddBlacklist = (e: React.FormEvent) => {
    e.preventDefault();
    if (!blTarget.trim()) return;
    const entry: BlacklistEntry = {
      id: `bl.custom_${Date.now()}`,
      target: blTarget.trim(),
      kind: blKind,
      reason: blReason.trim() || 'Protección manual añadida por el usuario.',
      protected: true,
      unlockedAt: null,
    };
    setState((prev) => ({ ...prev, blacklist: [entry, ...prev.blacklist] }));
    setBlTarget('');
    setBlReason('');
    pushToast('Elemento añadido a la Lista Negra.', 'ok');
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div className="flex items-start gap-3">
          <div className="w-11 h-11 rounded-[16px_8px_16px_8px] bg-[var(--ac-accent-soft)] text-[var(--ac-accent)] flex items-center justify-center shrink-0 mt-0.5">
            <AtlasCatalogIcon className="w-6 h-6" active />
          </div>
          <div>
            <h1 className="font-display text-2xl sm:text-3xl font-extrabold tracking-tight">Catálogo único y seguridad</h1>
            <p className="text-sm text-[var(--ac-ink-muted)] mt-1">
              {isBeginner
                ? 'Un solo catálogo con todas las funciones integradas de Atlas Core, sin descargas obligatorias.'
                : 'Lista única de módulos integrados (sin requerir descargas) más Lista Blanca y Lista Negra editables.'}
            </p>
          </div>
        </div>

        <div className="flex flex-wrap gap-1.5 p-1.5 ac-bento-sculpted w-fit">
          {([
            { id: 'declarativos', label: `Catálogo único (${10 + state.modules.length + 48})` },
            { id: 'whitelist', label: 'Lista blanca' },
            { id: 'blacklist', label: 'Lista negra' },
          ] as const).map((t) => (
            <button
              key={t.id}
              type="button"
              onClick={() => setTab(t.id)}
              className={`px-3.5 py-2 text-xs font-semibold rounded-[14px_6px_14px_6px] min-h-[38px] whitespace-nowrap transition-colors ac-focus ${
                tab === t.id ? 'bg-[var(--ac-accent-soft)] text-[var(--ac-accent)] border border-[var(--ac-accent)]/35' : 'text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
              }`}
            >
              {t.label}
            </button>
          ))}
        </div>
      </div>

      {tab === 'declarativos' && <SignedCatalogPanel onNavigate={onNavigate} initialQuery={initialQuery} />}

      {tab === 'whitelist' && (
        <div className="space-y-5">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm text-[var(--ac-ink-muted)]">
              {isBeginner
                ? 'Acciones exactas permitidas por Atlas Core. Se bloquea cualquier texto peligroso.'
                : 'Prefijos y subcomandos exactos permitidos por AllowlistExecutor. Sin metacaracteres de inyección.'}
            </p>
            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                onClick={handleExportSignedLists}
                className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 ac-focus"
              >
                <Download className="w-3.5 h-3.5" />
                {isBeginner ? 'Exportar listas' : 'Exportar HMAC'}
              </button>
              <button
                type="button"
                onClick={() => {
                  setState((prev) => ({ ...prev, allowlist: FACTORY_ALLOWLIST }));
                  pushToast('Lista Blanca restaurada a valores de fábrica.', 'ok');
                }}
                className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 ac-focus"
              >
                <RotateCcw className="w-3.5 h-3.5" />
                Restaurar fábrica
              </button>
            </div>
          </div>

          <form onSubmit={handleAddAllowlist} className="ac-surface p-5 grid grid-cols-1 sm:grid-cols-5 gap-3 items-end">
            <div>
              <label className="block text-xs text-[var(--ac-ink-muted)] mb-1">Prefijo exacto</label>
              <input
                type="text"
                value={wlPrefix}
                onChange={(e) => setWlPrefix(e.target.value)}
                className="w-full px-3 py-2 text-xs font-mono-tabular rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
                required
              />
            </div>
            <div>
              <label className="block text-xs text-[var(--ac-ink-muted)] mb-1">Subcomando</label>
              <input
                type="text"
                value={wlSub}
                onChange={(e) => setWlSub(e.target.value)}
                placeholder="animator_duration_scale"
                className="w-full px-3 py-2 text-xs font-mono-tabular rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
                required
              />
            </div>
            <div>
              <label className="block text-xs text-[var(--ac-ink-muted)] mb-1">Valores permitidos</label>
              <input
                type="text"
                value={wlVals}
                onChange={(e) => setWlVals(e.target.value)}
                className="w-full px-3 py-2 text-xs rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
              />
            </div>
            <div>
              <label className="block text-xs text-[var(--ac-ink-muted)] mb-1">Nivel de riesgo</label>
              <select
                value={wlRisk}
                onChange={(e) => setWlRisk(e.target.value as RiskLevel)}
                className="w-full px-3 py-2 text-xs rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
              >
                <option value="Seguro">Seguro</option>
                <option value="Normal">Normal</option>
                <option value="Avanzado">Avanzado</option>
                <option value="Experto">Experto</option>
                <option value="Riesgo">Riesgo</option>
              </select>
            </div>
            <button type="submit" className="ac-btn-primary px-4 py-2 text-xs font-medium min-h-[38px] inline-flex items-center justify-center gap-1.5 ac-focus">
              <Plus className="w-3.5 h-3.5" />
              Añadir regla
            </button>
          </form>

          <div className="ac-surface overflow-x-auto">
            <table className="w-full text-left text-xs border-collapse">
              <thead>
                <tr className="border-b border-[var(--ac-border)] text-[var(--ac-ink-muted)]">
                  <th className="py-3 px-4 font-medium">Activa</th>
                  <th className="py-3 px-4 font-medium">Comando permitido</th>
                  <th className="py-3 px-4 font-medium">Parámetros</th>
                  <th className="py-3 px-4 font-medium">Riesgo</th>
                  <th className="py-3 px-4 font-medium text-right">Acción</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--ac-border)]">
                {state.allowlist.map((r) => (
                  <tr key={r.id} className="hover:bg-[var(--ac-surface-2)]/60">
                    <td className="py-3 px-4">
                      <input
                        type="checkbox"
                        checked={r.enabled}
                        onChange={(e) =>
                          setState((prev) => ({
                            ...prev,
                            allowlist: prev.allowlist.map((x) =>
                              x.id === r.id ? { ...x, enabled: e.target.checked } : x,
                            ),
                          }))
                        }
                        className="h-4 w-4 accent-[var(--ac-accent)]"
                      />
                    </td>
                    <td className="py-3 px-4">
                      <p className="font-mono-tabular font-medium">
                        {r.prefix} {r.subcommand}
                      </p>
                      <p className="text-[var(--ac-ink-muted)] mt-0.5">{r.description}</p>
                    </td>
                    <td className="py-3 px-4 font-mono-tabular text-[var(--ac-ink-muted)]">{r.allowedValues}</td>
                    <td className="py-3 px-4">{r.risk}</td>
                    <td className="py-3 px-4 text-right">
                      {!r.isFactory && (
                        <button
                          type="button"
                          onClick={() =>
                            setState((prev) => ({
                              ...prev,
                              allowlist: prev.allowlist.filter((x) => x.id !== r.id),
                            }))
                          }
                          className="p-2 text-[var(--ac-danger)] hover:bg-[var(--ac-danger-soft)] rounded"
                          aria-label="Eliminar regla"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {tab === 'blacklist' && (
        <div className="space-y-5">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm text-[var(--ac-ink-muted)]">
              {isBeginner
                ? 'Apps y acciones protegidas por defecto. Para desbloquear alguna necesitas confirmar dos veces.'
                : 'Paquetes y acciones protegidas por defecto (incluyendo Shizuku y SystemUI). Desbloquear exige doble confirmación.'}
            </p>
            <button
              type="button"
              onClick={() => {
                setState((prev) => ({ ...prev, blacklist: FACTORY_BLACKLIST }));
                pushToast('Lista Negra restaurada a valores protegidos.', 'ok');
              }}
              className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 ac-focus"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              Restaurar protección
            </button>
          </div>

          <form onSubmit={handleAddBlacklist} className="ac-surface p-5 grid grid-cols-1 sm:grid-cols-4 gap-3 items-end">
            <div>
              <label className="block text-xs text-[var(--ac-ink-muted)] mb-1">Paquete o acción</label>
              <input
                type="text"
                value={blTarget}
                onChange={(e) => setBlTarget(e.target.value)}
                placeholder="com.vendor.critical"
                className="w-full px-3 py-2 text-xs font-mono-tabular rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
                required
              />
            </div>
            <div>
              <label className="block text-xs text-[var(--ac-ink-muted)] mb-1">Tipo</label>
              <select
                value={blKind}
                onChange={(e) => setBlKind(e.target.value as 'package' | 'action')}
                className="w-full px-3 py-2 text-xs rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
              >
                <option value="package">Paquete</option>
                <option value="action">Acción</option>
              </select>
            </div>
            <div>
              <label className="block text-xs text-[var(--ac-ink-muted)] mb-1">Motivo</label>
              <input
                type="text"
                value={blReason}
                onChange={(e) => setBlReason(e.target.value)}
                placeholder="Evitar fallo crítico"
                className="w-full px-3 py-2 text-xs rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
              />
            </div>
            <button type="submit" className="ac-btn-primary px-4 py-2 text-xs font-medium min-h-[38px] ac-focus">
              Proteger elemento
            </button>
          </form>

          <div className="ac-surface divide-y divide-[var(--ac-border)]">
            {state.blacklist.map((b) => (
              <div key={b.id} className="p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <div className="min-w-0">
                  <p className="font-mono-tabular text-sm font-medium break-all">{b.target}</p>
                  <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
                    {b.kind === 'package' ? 'Paquete' : 'Acción'} · {b.reason}
                  </p>
                  {b.irreversibleNote && (
                    <p className="text-xs text-[var(--ac-danger)] mt-0.5">{b.irreversibleNote}</p>
                  )}
                </div>
                <div className="flex items-center gap-2 shrink-0">
                  {b.protected ? (
                    <button
                      type="button"
                      onClick={() => setUnlockTarget(b)}
                      className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[38px] inline-flex items-center gap-1.5 text-[var(--ac-warn)] ac-focus"
                    >
                      <Unlock className="w-3.5 h-3.5" />
                      Desbloquear
                    </button>
                  ) : (
                    <button
                      type="button"
                      onClick={() =>
                        setState((prev) => ({
                          ...prev,
                          blacklist: prev.blacklist.map((x) =>
                            x.id === b.id ? { ...x, protected: true, unlockedAt: null } : x,
                          ),
                        }))
                      }
                      className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[38px] inline-flex items-center gap-1.5 ac-focus"
                    >
                      <Lock className="w-3.5 h-3.5" />
                      Volver a proteger
                    </button>
                  )}
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      <ConfirmModal
        open={Boolean(unlockTarget)}
        title="Desbloquear elemento de Lista Negra (Riesgo)"
        description={
          isBeginner
            ? `Vas a desbloquear «${unlockTarget?.target ?? ''}». Este cambio quedará anotado en tu diario seguro.`
            : `Vas a desbloquear «${unlockTarget?.target ?? ''}». Esta acción quedará registrada en el diario cifrado AES-256-GCM.`
        }
        warning={unlockTarget?.irreversibleNote ?? unlockTarget?.reason}
        requireSecondCheck
        danger
        secondCheckLabel="Asumo la responsabilidad de desbloquear este elemento protegido."
        confirmLabel="Desbloquear ahora"
        onClose={() => setUnlockTarget(null)}
        onConfirm={() => {
          if (!unlockTarget) return;
          const target = unlockTarget;
          executePsevj({
            action: `Desbloquear Lista Negra: ${target.target}`,
            moduleId: 'atlas.blacklist',
            command: `atlas blacklist unlock ${target.target}`,
            risk: 'Riesgo',
            skipAllowlist: true,
            riskOverrideConfirmed: true,
            apply: (s) => ({
              ...s,
              blacklist: s.blacklist.map((x) =>
                x.id === target.id ? { ...x, protected: false, unlockedAt: new Date().toISOString() } : x,
              ),
            }),
          });
        }}
      />
    </div>
  );
}
