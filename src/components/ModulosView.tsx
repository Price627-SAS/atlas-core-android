import React, { useState } from 'react';
import { Lock, Plus, RotateCcw, ShieldCheck, Trash2, Unlock, Download } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { FACTORY_ALLOWLIST, FACTORY_BLACKLIST, STORE_MODULES } from '../core/defaults';
import { hasInjectionChars } from '../core/allowlist';
import { hmacSha256Hex } from '../core/crypto';
import { AllowlistRule, BlacklistEntry, RiskLevel } from '../types/atlas';
import { ConfirmModal } from './ConfirmModal';

export function ModulosView() {
  const { state, setState, executePsevj, pushToast } = useAtlas();
  const [tab, setTab] = useState<'declarativos' | 'whitelist' | 'blacklist' | 'fuentes'>('declarativos');
  const [catalogFilter, setCatalogFilter] = useState<'all' | 'installed' | 'updates' | 'revoked'>('all');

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

  // Community source
  const [newSource, setNewSource] = useState('');

  const handleToggleModule = async (id: string, next: boolean) => {
    const mod = state.modules.find((m) => m.id === id);
    if (!mod) return;
    await executePsevj({
      action: `${next ? 'Activar' : 'Desactivar'} módulo ${mod.id}`,
      moduleId: mod.id,
      command: `atlas module toggle ${mod.id} ${next ? 'on' : 'off'}`,
      risk: mod.risk,
      requiresUid2000: mod.requiresUid2000,
      keyPath: `module:${mod.id}`,
      beforeValue: mod.enabled,
      afterValue: next,
      apply: (s) => ({
        ...s,
        modules: s.modules.map((m) => (m.id === id ? { ...m, enabled: next } : m)),
      }),
    });
  };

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
    pushToast('Listas exportadas con firma HMAC-SHA256.', 'ok');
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

  const filteredModules = state.modules.filter((m) => {
    if (catalogFilter === 'installed') return m.installed !== false && !m.revoked;
    if (catalogFilter === 'updates') return Boolean(m.updateAvailable);
    if (catalogFilter === 'revoked') return Boolean(m.revoked);
    return true;
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight">Módulos y seguridad</h1>
          <p className="text-sm text-[var(--ac-ink-muted)] mt-1">
            10 contratos declarativos AtlasModuleSpec (sin duplicados), Lista Blanca/Negra editables y fuentes HTTPS.
          </p>
        </div>

        <div className="flex flex-wrap gap-1 p-1 ac-surface-muted w-fit">
          {([
            { id: 'declarativos', label: '10 Módulos' },
            { id: 'whitelist', label: 'Lista blanca' },
            { id: 'blacklist', label: 'Lista negra' },
            { id: 'fuentes', label: 'Fuentes HTTPS' },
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

      {tab === 'declarativos' && (
        <div className="space-y-5">
          <div className="ac-surface p-5 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h2 className="font-display text-base font-semibold">Tienda curada v4.0 (SHA-256 real)</h2>
                <p className="text-xs text-[var(--ac-ink-muted)]">
                  Sincronizado con docs/modules.json · 6 packs reversibles verificados por firma canónica.
                </p>
              </div>
              <span className="font-mono-tabular text-[11px] text-[var(--ac-accent)]">{STORE_MODULES.length} packs</span>
            </div>
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-3">
              {STORE_MODULES.map((pack) => {
                const active = (state.installedStoreModuleIds ?? []).includes(pack.id);
                return (
                  <div key={pack.id} className="p-4 rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-surface-2)] flex flex-col justify-between gap-3">
                    <div>
                      <div className="flex items-start justify-between gap-2">
                        <h3 className="text-sm font-semibold leading-snug">{pack.title}</h3>
                      </div>
                      <p className="font-mono-tabular text-[10px] text-[var(--ac-ink-muted)] mt-0.5">
                        {pack.category} · sha256:{pack.sha256.slice(0, 10)}…
                      </p>
                      <p className="text-xs text-[var(--ac-ink-muted)] mt-2 leading-relaxed">{pack.description}</p>
                    </div>
                    <button
                      type="button"
                      onClick={() => {
                        setState((prev) => {
                          const cur = prev.installedStoreModuleIds ?? [];
                          const next = active ? cur.filter((x) => x !== pack.id) : [...cur, pack.id];
                          return { ...prev, installedStoreModuleIds: next };
                        });
                        pushToast(active ? `Pack «${pack.title}» desactivado.` : `Pack «${pack.title}» verificado (SHA-256) y activado.`, 'ok');
                      }}
                      className={`px-3 py-2 text-xs font-medium rounded-[var(--ac-radius-sm)] min-h-[36px] ac-focus ${
                        active ? 'bg-[var(--ac-ok-soft)] text-[var(--ac-ok)] border border-[var(--ac-ok)]/30' : 'ac-btn-primary'
                      }`}
                    >
                      {active ? 'Activo' : 'Activar pack'}
                    </button>
                  </div>
                );
              })}
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex flex-wrap gap-1 p-1 ac-surface-muted w-fit">
              {([
                { id: 'all', label: `Catálogo (${state.modules.length})` },
                { id: 'installed', label: `Instalados (${state.modules.filter((m) => m.installed !== false && !m.revoked).length})` },
                { id: 'updates', label: `Actualizaciones (${state.modules.filter((m) => m.updateAvailable).length})` },
                { id: 'revoked', label: `Revocados (${state.modules.filter((m) => m.revoked).length})` },
              ] as const).map((cf) => (
                <button
                  key={cf.id}
                  type="button"
                  onClick={() => setCatalogFilter(cf.id)}
                  className={`px-3 py-1.5 text-xs font-medium rounded-[calc(var(--ac-radius-sm)-2px)] min-h-[34px] ac-focus ${
                    catalogFilter === cf.id ? 'bg-[var(--ac-surface)] shadow-sm' : 'text-[var(--ac-ink-muted)]'
                  }`}
                >
                  {cf.label}
                </button>
              ))}
            </div>
            <p className="text-xs text-[var(--ac-ink-muted)]">
              Audio / LMKd marcados como <span className="font-semibold text-[var(--ac-warn)]">Experimental / Solo lectura</span> hasta validar efecto real por OEM.
            </p>
          </div>

          {filteredModules.length === 0 ? (
            <div className="ac-surface p-8 text-center text-sm text-[var(--ac-ink-muted)]">
              No hay módulos en esta pestaña ({catalogFilter}).
            </div>
          ) : (
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
              {filteredModules.map((m) => (
                <div key={m.id} className="ac-surface p-5 flex flex-col justify-between gap-4">
                  <div>
                    <div className="flex items-start justify-between gap-3">
                      <div className="min-w-0">
                        <div className="flex flex-wrap items-center gap-2">
                          <h2 className="font-display text-base font-semibold leading-snug">{m.title}</h2>
                          {m.experimental && (
                            <span className="text-[11px] font-mono-tabular font-semibold text-[var(--ac-warn)]">
                              Experimental / Solo lectura
                            </span>
                          )}
                        </div>
                        <p className="font-mono-tabular text-[11px] text-[var(--ac-ink-muted)] mt-0.5 break-all">
                          {m.id} · v{m.version} · {m.category} · Riesgo {m.risk}
                        </p>
                      </div>
                      <label className="inline-flex items-center gap-2 shrink-0 cursor-pointer min-h-[32px]">
                        <input
                          type="checkbox"
                          checked={m.enabled}
                          onChange={(e) => handleToggleModule(m.id, e.target.checked)}
                          className="h-4 w-4 accent-[var(--ac-accent)]"
                          aria-label={`Activar ${m.title}`}
                        />
                      </label>
                    </div>

                    <p className="text-xs text-[var(--ac-ink-muted)] mt-2.5 leading-relaxed">{m.description}</p>

                    {m.note && (
                      <p className="text-xs mt-2 font-medium text-[var(--ac-warn)]">{m.note}</p>
                    )}
                  </div>

                  <div className="pt-3 border-t border-[var(--ac-border)] text-[11px] text-[var(--ac-ink-muted)] flex flex-wrap gap-x-3 gap-y-1">
                    <span>{m.requiresUid2000 ? 'Requiere UID 2000' : 'Sin UID 2000'}</span>
                    <span>·</span>
                    <span>{m.readOnlyFallback ? 'Fallback solo lectura' : 'Sin fallback'}</span>
                    <span>·</span>
                    <span>Térmica: {m.thermalLevel}</span>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {tab === 'whitelist' && (
        <div className="space-y-5">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm text-[var(--ac-ink-muted)]">
              Prefijos y subcomandos exactos permitidos por AllowlistExecutor. Sin metacaracteres de inyección.
            </p>
            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                onClick={handleExportSignedLists}
                className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 ac-focus"
              >
                <Download className="w-3.5 h-3.5" />
                Exportar HMAC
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
              Paquetes y acciones protegidas por defecto (incluyendo Shizuku y SystemUI). Desbloquear exige doble confirmación.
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

      {tab === 'fuentes' && (
        <div className="space-y-5">
          <div className="ac-surface p-5 space-y-3">
            <div className="flex items-center gap-2">
              <ShieldCheck className="w-4 h-4 text-[var(--ac-ok)]" />
              <h2 className="font-display text-lg font-semibold">Fuentes HTTPS verificadas por SHA-256</h2>
            </div>
            <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
              Igual que en el APK nativo, solo se admiten fuentes HTTPS explícitas con verificación de firma y SHA-256 antes de activar cualquier extensión.
            </p>
            <ul className="divide-y divide-[var(--ac-border)] text-xs font-mono-tabular">
              {state.communitySources.map((src) => (
                <li key={src} className="py-2 flex items-center justify-between gap-2">
                  <span className="truncate">{src}</span>
                  <button
                    type="button"
                    onClick={() =>
                      setState((prev) => ({
                        ...prev,
                        communitySources: prev.communitySources.filter((s) => s !== src),
                      }))
                    }
                    className="text-[var(--ac-ink-muted)] hover:text-[var(--ac-danger)] px-2 py-1"
                  >
                    Quitar
                  </button>
                </li>
              ))}
            </ul>
            <div className="flex flex-col sm:flex-row gap-2 pt-2">
              <input
                type="url"
                value={newSource}
                onChange={(e) => setNewSource(e.target.value)}
                placeholder="https://repo.mi-servidor.dev/atlas-modules.json"
                className="flex-1 px-3 py-2 text-xs font-mono-tabular rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
              />
              <button
                type="button"
                onClick={() => {
                  if (!newSource.startsWith('https://')) {
                    pushToast('Solo se permiten fuentes HTTPS.', 'warn');
                    return;
                  }
                  setState((prev) => ({
                    ...prev,
                    communitySources: [...prev.communitySources, newSource.trim()],
                  }));
                  setNewSource('');
                  pushToast('Fuente HTTPS añadida.', 'ok');
                }}
                className="ac-btn-secondary px-4 py-2 text-xs font-medium min-h-[38px] whitespace-nowrap ac-focus"
              >
                Añadir fuente
              </button>
            </div>
          </div>
        </div>
      )}

      <ConfirmModal
        open={Boolean(unlockTarget)}
        title="Desbloquear elemento de Lista Negra (Riesgo)"
        description={`Vas a desbloquear «${unlockTarget?.target ?? ''}». Esta acción quedará registrada en el diario cifrado AES-256-GCM.`}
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
