import React, { useState } from 'react';
import { Download, Lock, RotateCcw, Search, ShieldCheck } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { decryptJournalEntry, redactDiagnosticText, verifyJournalChain } from '../core/crypto';
import { JournalEntry, JournalStatus } from '../types/atlas';

export function DiarioView() {
  const { state, rollbackEntry, rollbackAll, pushToast } = useAtlas();
  const [statusFilter, setStatusFilter] = useState<'ALL' | JournalStatus>('ALL');
  const [search, setSearch] = useState('');
  const [chainResult, setChainResult] = useState<{ valid: boolean; checked: number; brokenAtId: string | null } | null>(null);
  const [decryptedId, setDecryptedId] = useState<string | null>(null);
  const [decryptedText, setDecryptedText] = useState<string>('');

  const newestReversible = state.journal.find((j) => j.reversible && !j.rolledBack && j.keyPath);

  const filtered = state.journal.filter((j) => {
    if (statusFilter !== 'ALL' && j.status !== statusFilter) return false;
    if (!search.trim()) return true;
    const q = search.toLowerCase();
    return (
      j.action.toLowerCase().includes(q) ||
      j.command.toLowerCase().includes(q) ||
      j.moduleId.toLowerCase().includes(q) ||
      (j.diagnosticDetail?.toLowerCase().includes(q) ?? false)
    );
  });

  const handleVerifyChain = async () => {
    const res = await verifyJournalChain(state.journal);
    setChainResult(res);
    pushToast(
      res.valid
        ? `Cadena SHA-256 íntegra (${res.checked} entradas verificadas).`
        : `Integridad rota en ${res.brokenAtId}.`,
      res.valid ? 'ok' : 'danger',
    );
  };

  const handleDecrypt = async (entry: JournalEntry) => {
    try {
      const plain = await decryptJournalEntry(entry.encrypted);
      setDecryptedId(entry.id);
      setDecryptedText(JSON.stringify(plain, null, 2));
    } catch {
      pushToast('No se pudo descifrar la entrada (clave inválida o rotada).', 'danger');
    }
  };

  const handleExportRedacted = () => {
    const raw = JSON.stringify(
      {
        app: 'Atlas Core v2.8.0',
        package: 'com.atlascore.android',
        exportedAt: new Date().toISOString(),
        dns: state.settings.privateDnsHost,
        privilegeMode: state.privilegeMode,
        thermalC: state.telemetry.tempC,
        entriesCount: state.journal.length,
        entries: state.journal.map((j) => ({
          seq: j.seq,
          status: j.status,
          moduleId: j.moduleId,
          command: j.command,
          diagnosticDetail: j.diagnosticDetail,
          hash: j.hash,
          prevHash: j.prevHash,
        })),
      },
      null,
      2,
    );
    const redacted = redactDiagnosticText(raw, state.settings.privateDnsHost);
    const blob = new Blob([redacted], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `atlas-core-diagnostico-redactado-${Date.now()}.json`;
    a.click();
    URL.revokeObjectURL(url);
    pushToast('Diagnóstico exportado con DNS personal y secretos redactados.', 'ok');
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight">Diario transaccional cifrado</h1>
          <p className="text-sm text-[var(--ac-ink-muted)] mt-1">
            AES-256-GCM con IV aleatorio por entrada, AAD (id y timestamp) y encadenamiento SHA-256.
          </p>
        </div>

        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={handleVerifyChain}
            className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 whitespace-nowrap ac-focus"
          >
            <ShieldCheck className="w-3.5 h-3.5" />
            Verificar cadena SHA-256
          </button>
          <button
            type="button"
            onClick={handleExportRedacted}
            className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 whitespace-nowrap ac-focus"
          >
            <Download className="w-3.5 h-3.5" />
            Exportar redactado
          </button>
          <button
            type="button"
            disabled={!newestReversible}
            onClick={() => newestReversible && rollbackEntry(newestReversible.id)}
            className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 whitespace-nowrap disabled:opacity-40 ac-focus"
          >
            <RotateCcw className="w-3.5 h-3.5" />
            Deshacer último
          </button>
          <button
            type="button"
            onClick={() => rollbackAll()}
            className="ac-btn-primary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 whitespace-nowrap ac-focus"
          >
            <RotateCcw className="w-3.5 h-3.5" />
            Deshacer todo
          </button>
        </div>
      </div>

      {chainResult && (
        <div
          className="p-4 rounded-[var(--ac-radius-sm)] border text-sm"
          style={{
            backgroundColor: chainResult.valid ? 'var(--ac-ok-soft)' : 'var(--ac-danger-soft)',
            borderColor: chainResult.valid ? 'var(--ac-ok)' : 'var(--ac-danger)',
          }}
        >
          {chainResult.valid
            ? `Integridad verificada: ${chainResult.checked} entrada(s) enlazadas correctamente mediante SHA-256.`
            : `Alerta: discrepancia en la cadena SHA-256 detectada en ${chainResult.brokenAtId}.`}
        </div>
      )}

      {/* Filters */}
      <div className="flex flex-col sm:flex-row gap-3 items-stretch sm:items-center justify-between">
        <div className="relative flex-1 max-w-md">
          <Search className="w-4 h-4 text-[var(--ac-ink-muted)] absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="search"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Buscar acción, comando o detalle…"
            className="w-full pl-9 pr-3 py-2 text-sm rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-surface)] ac-focus"
          />
        </div>
        <select
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value as 'ALL' | JournalStatus)}
          className="px-3 py-2 text-xs rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-surface)] min-h-[40px] ac-focus"
        >
          <option value="ALL">Todos los estados ({state.journal.length})</option>
          <option value="OK">OK</option>
          <option value="ROLLED_BACK">ROLLED_BACK</option>
          <option value="FAILED_VERIFICATION">FAILED_VERIFICATION</option>
          <option value="BLOCKED_THERMAL">BLOCKED_THERMAL</option>
          <option value="BLOCKED_PRIVILEGE">BLOCKED_PRIVILEGE</option>
          <option value="BLOCKED_ALLOWLIST">BLOCKED_ALLOWLIST</option>
          <option value="RISK_OVERRIDE">RISK_OVERRIDE</option>
        </select>
      </div>

      {filtered.length === 0 ? (
        <div className="ac-surface p-10 text-center space-y-2">
          <Lock className="w-6 h-6 mx-auto text-[var(--ac-ink-muted)]" />
          <p className="text-sm font-medium">Sin transacciones registradas en esta vista.</p>
          <p className="text-xs text-[var(--ac-ink-muted)]">
            Ejecuta «Todo listo» en Inicio o ajusta un control en Herramientas para generar tu primera entrada cifrada P-S-E-V-J.
          </p>
        </div>
      ) : (
        <div className="space-y-3">
          {filtered.map((entry) => {
            const isDecrypted = decryptedId === entry.id;
            const statusColor =
              entry.status === 'OK'
                ? 'var(--ac-ok)'
                : entry.status === 'ROLLED_BACK'
                  ? 'var(--ac-ink-muted)'
                  : entry.status === 'FAILED_VERIFICATION' || entry.status === 'BLOCKED_ALLOWLIST' || entry.status === 'BLOCKED_THERMAL'
                    ? 'var(--ac-danger)'
                    : 'var(--ac-warn)';
            return (
              <div key={entry.id} className="ac-surface p-5 space-y-3">
                <div className="flex flex-col sm:flex-row sm:items-start justify-between gap-3">
                  <div className="min-w-0">
                    <div className="flex flex-wrap items-center gap-x-2 gap-y-0.5 text-xs">
                      <span className="font-mono-tabular text-[var(--ac-ink-muted)]">#{entry.seq}</span>
                      <span className="font-mono-tabular font-semibold" style={{ color: statusColor }}>
                        {entry.status}
                      </span>
                      <span className="text-[var(--ac-ink-muted)]">·</span>
                      <span className="text-[var(--ac-ink-muted)]">
                        {new Date(entry.timestamp).toLocaleString()}
                      </span>
                      <span className="text-[var(--ac-ink-muted)]">·</span>
                      <span className="text-[var(--ac-ink-muted)]">{entry.risk}</span>
                    </div>
                    <h2 className="font-display text-base font-semibold mt-1">{entry.action}</h2>
                    <p className="font-mono-tabular text-xs text-[var(--ac-ink-muted)] mt-0.5 break-all">
                      {entry.command}
                    </p>
                    {entry.diagnosticDetail && (
                      <p className="text-xs text-[var(--ac-warn)] mt-1 leading-snug">
                        Causa / detalle: {entry.diagnosticDetail}
                      </p>
                    )}
                  </div>

                  <div className="flex flex-wrap items-center gap-2 shrink-0">
                    <button
                      type="button"
                      onClick={() => (isDecrypted ? setDecryptedId(null) : handleDecrypt(entry))}
                      className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[36px] ac-focus"
                    >
                      {isDecrypted ? 'Ocultar payload' : 'Descifrar AES-256'}
                    </button>
                    {entry.reversible && !entry.rolledBack && (
                      <button
                        type="button"
                        onClick={() => rollbackEntry(entry.id)}
                        className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[36px] inline-flex items-center gap-1 ac-focus"
                      >
                        <RotateCcw className="w-3 h-3" />
                        Revertir
                      </button>
                    )}
                    {entry.rolledBack && (
                      <span className="text-xs text-[var(--ac-ink-muted)]">Revertido</span>
                    )}
                  </div>
                </div>

                {/* P-S-E-V-J Step timeline */}
                <div className="grid grid-cols-2 sm:grid-cols-5 gap-2 pt-2 border-t border-[var(--ac-border)] text-[11px]">
                  {entry.steps.map((st, idx) => (
                    <div key={`${entry.id}_${idx}`} className="ac-surface-muted p-2">
                      <p className="font-semibold">
                        {st.phase} · {st.status === 'ok' ? 'OK' : st.status === 'fail' ? 'Fallo' : 'Bloq.'}
                      </p>
                      <p className="text-[var(--ac-ink-muted)] mt-0.5 leading-snug line-clamp-2">{st.detail}</p>
                    </div>
                  ))}
                </div>

                <p className="font-mono-tabular text-[10px] text-[var(--ac-ink-muted)] break-all">
                  SHA-256: {entry.hash.slice(0, 28)}… ← Prev: {entry.prevHash.slice(0, 18)}… · AAD: {entry.encrypted.aad}
                </p>

                {isDecrypted && (
                  <pre className="p-3 ac-surface-muted text-[11px] font-mono-tabular overflow-x-auto max-h-56">
                    {decryptedText}
                  </pre>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
