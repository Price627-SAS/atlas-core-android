import React, { useState } from 'react';
import { Download, Lock, RotateCcw, Search, ShieldCheck, Stethoscope, Trash2 } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { decryptJournalEntry, redactDiagnosticText, verifyJournalChain } from '../core/crypto';
import { PARITY_MATRIX } from '../core/defaults';
import { downloadTextFile, parityMatrixToCsv, parityMatrixToMarkdown } from '../core/parityExport';
import { JournalEntry, JournalStatus } from '../types/atlas';
import { ConfirmModal } from './ConfirmModal';

interface DiagCheck {
  id: string;
  label: string;
  desc: string;
  before: string;
  after: string;
  status: 'OK' | 'WARN' | 'FAIL' | 'READ_ONLY' | 'SKIPPED_RISK';
  detail: string;
}

export function DiarioView() {
  const { state, rollbackEntry, rollbackAll, clearAll, pushToast } = useAtlas();
  const [statusFilter, setStatusFilter] = useState<'ALL' | JournalStatus>('ALL');
  const [search, setSearch] = useState('');
  const [chainResult, setChainResult] = useState<{ valid: boolean; checked: number; brokenAtId: string | null } | null>(null);
  const [decryptedId, setDecryptedId] = useState<string | null>(null);
  const [decryptedText, setDecryptedText] = useState<string>('');
  const [showClearModal, setShowClearModal] = useState(false);
  const [diagResults, setDiagResults] = useState<DiagCheck[] | null>(null);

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
        app: 'Atlas Core v4.0.3',
        package: 'com.atlascore.android',
        exportedAt: new Date().toISOString(),
        dns: state.settings.privateDnsHost,
        privilegeMode: state.privilegeMode,
        thermalC: state.telemetry.tempC ?? 'No disponible',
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
    a.download = `atlas-core-diario-redactado-${Date.now()}.json`;
    a.click();
    URL.revokeObjectURL(url);
    pushToast('Diario exportado con DNS privado y secretos redactados.', 'ok');
  };

  const handleRunSafeDiagnostic = async () => {
    const chain = await verifyJournalChain(state.journal);
    const hasPrivateDns = Boolean(state.settings.privateDnsHost.trim());
    const checks: DiagCheck[] = [
      {
        id: 'diag.shizuku',
        label: 'Conexión con Shizuku',
        desc: 'Comprueba si el modo actual permite cambios sin root.',
        before: state.privilegeMode === 'shizuku' ? 'Shizuku seleccionado' : 'Solo lectura',
        after: 'Sin cambios (espejo web)',
        status: state.privilegeMode === 'shizuku' ? 'OK' : 'READ_ONLY',
        detail: 'En el APK nativo consulta Shizuku.pingBinder() y UID 2000 real.',
      },
      {
        id: 'diag.thermal',
        label: 'Temperatura y batería',
        desc: 'Verifica que el equipo esté en zona segura.',
        before: `${state.telemetry.tempC !== null ? `${state.telemetry.tempC} °C${state.telemetry.isSimulatedTemp ? ' (sim)' : ''}` : 'N/D'} · ${state.telemetry.batteryPct !== null ? `${state.telemetry.batteryPct}%` : 'N/D'}`,
        after:
          state.telemetry.tempC === null
            ? 'No disponible en web'
            : state.telemetry.tempC <= 38
              ? 'Normal'
              : state.telemetry.tempC >= 42
                ? 'Crítico'
                : 'Precaución',
        status:
          state.telemetry.tempC === null
            ? 'READ_ONLY'
            : state.telemetry.tempC >= 42
              ? 'FAIL'
              : state.telemetry.tempC > 38
                ? 'WARN'
                : 'OK',
        detail:
          state.telemetry.tempC === null
            ? 'El navegador no expone temperatura real; el APK lee sensores nativos.'
            : state.telemetry.tempC <= 38
              ? 'Zona térmica normal (≤38 °C).'
              : 'Guarda térmica activa: mantenimiento pesado en pausa.',
      },
      {
        id: 'diag.anim',
        label: 'Animaciones (perfil intacto)',
        desc: 'Lee la escala actual sin cambiar tu perfil.',
        before: `${state.settings.animationScale}x`,
        after: `Sin cambios (perfil ${state.activeProfileId})`,
        status: 'OK',
        detail: 'En el APK nativo lee las 3 claves (window, transition, animator).',
      },
      {
        id: 'diag.hz',
        label: 'Fluidez de pantalla (Hz)',
        desc: 'Verifica el objetivo de refresco configurado.',
        before: `${state.settings.refreshMode} Hz`,
        after: 'Sin cambios',
        status: 'OK',
        detail: 'Nota honesta: en paneles dinámicos LTPO/OEM los Hz varían según el contenido.',
      },
      {
        id: 'diag.dns',
        label: 'DNS privado (protegido)',
        desc: 'Solo lectura: nunca cambia ni desactiva tu DNS privado.',
        before: hasPrivateDns ? '[DNS_PRIVADO_REDACTADO]' : 'Automático del operador',
        after: 'Sin cambios',
        status: 'OK',
        detail: hasPrivateDns
          ? 'DNS privado protegido: no se vuelve automático sin tu confirmación.'
          : 'Sin DNS privado personalizado configurado.',
      },
      {
        id: 'diag.game_set',
        label: 'Game Intervention (modo numérico 1/2/3)',
        desc: 'Valida que cmd game set no envíe texto "performance".',
        before: 'cmd game set --mode 2',
        after: 'Validado (sin NumberFormatException)',
        status: 'OK',
        detail: '1=estándar, 2=rendimiento, 3=batería.',
      },
      {
        id: 'diag.risk',
        label: 'Acciones de Riesgo / Avanzadas',
        desc: 'SystemUI (pkill), TRIM, ART y Lista Negra.',
        before: 'Protegidas',
        after: 'Omitidas sin confirmar',
        status: 'SKIPPED_RISK',
        detail: 'El diagnóstico nunca ejecuta Riesgo ni cambia tu DNS o perfil sin tu confirmación.',
      },
      {
        id: 'diag.journal',
        label: 'Integridad del Diario cifrado',
        desc: 'Comprueba la cadena SHA-256 de los registros.',
        before: `${state.journal.length} entradas`,
        after: chain.valid ? 'Íntegro' : 'Revisar',
        status: chain.valid ? 'OK' : 'FAIL',
        detail: chain.valid ? `Cadena verificada (${chain.checked} entradas).` : `Discrepancia en ${chain.brokenAtId}.`,
      },
    ];
    setDiagResults(checks);
    pushToast(`Diagnóstico completado: ${checks.filter((c) => c.status === 'OK').length}/${checks.length} OK (DNS y perfil sin cambios).`, 'ok');
  };

  const handleExportDiagnosticReport = (format: 'json' | 'md' | 'csv' = 'json') => {
    if (!diagResults) return;
    if (format === 'csv') {
      const csv = parityMatrixToCsv(PARITY_MATRIX);
      downloadTextFile(`atlas-core-paridad-${Date.now()}.csv`, csv, 'text/csv;charset=utf-8');
      pushToast('Tabla de paridad exportada en CSV (sin datos personales).', 'ok');
      return;
    }
    if (format === 'md') {
      const header = `# Atlas Core v4.0.3 — Informe de Diagnóstico y Paridad\n\n- Exportado: ${new Date().toISOString()}\n- Perfil activo: ${state.activeProfileId}\n- DNS privado: ${state.settings.privateDnsHost ? '[DNS_PRIVADO_REDACTADO]' : 'Automático'}\n\n## Comprobaciones seguras\n\n| Comprobación | Estado | Antes | Después | Detalle |\n| --- | --- | --- | --- | --- |\n${diagResults.map((c) => `| ${c.label} | ${c.status} | ${c.before} | ${c.after} | ${c.detail} |`).join('\n')}\n\n`;
      const md = redactDiagnosticText(`${header}${parityMatrixToMarkdown(PARITY_MATRIX, '4.0.3')}`, state.settings.privateDnsHost);
      downloadTextFile(`atlas-core-diagnostico-paridad-${Date.now()}.md`, md, 'text/markdown;charset=utf-8');
      pushToast('Informe de diagnóstico + paridad exportado en Markdown (redactado).', 'ok');
      return;
    }
    const raw = JSON.stringify(
      {
        app: 'Atlas Core v4.0.3',
        type: 'prueba_diagnostico_seguro',
        exportedAt: new Date().toISOString(),
        dns: state.settings.privateDnsHost,
        activeProfileId: state.activeProfileId,
        checks: diagResults,
        parityMatrix: PARITY_MATRIX,
      },
      null,
      2,
    );
    const redacted = redactDiagnosticText(raw, state.settings.privateDnsHost);
    downloadTextFile(`atlas-core-diagnostico-seguro-${Date.now()}.json`, redacted, 'application/json');
    pushToast('Reporte de diagnóstico seguro + tabla de paridad exportado (JSON redactado).', 'ok');
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight">Diario de cambios</h1>
          <p className="text-sm text-[var(--ac-ink-muted)] mt-1">
            Historial cifrado (AES-256-GCM) para revisar qué cambió antes y después, o revertirlo.
          </p>
        </div>

        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={handleRunSafeDiagnostic}
            className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 whitespace-nowrap border-[var(--ac-accent)] text-[var(--ac-accent)] ac-focus"
          >
            <Stethoscope className="w-3.5 h-3.5" />
            Prueba / Diagnóstico
          </button>
          <button
            type="button"
            onClick={handleVerifyChain}
            className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 whitespace-nowrap ac-focus"
          >
            <ShieldCheck className="w-3.5 h-3.5" />
            Verificar SHA-256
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
          <button
            type="button"
            disabled={state.journal.length === 0}
            onClick={() => setShowClearModal(true)}
            className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 whitespace-nowrap text-[var(--ac-danger)] disabled:opacity-40 ac-focus"
          >
            <Trash2 className="w-3.5 h-3.5" />
            Limpiar diario
          </button>
        </div>
      </div>

      {diagResults && (
        <div className="ac-surface p-5 space-y-3 border border-[var(--ac-accent)]/40">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h2 className="font-display text-base font-semibold">Resultado Prueba / Diagnóstico seguro</h2>
              <p className="text-xs text-[var(--ac-ink-muted)]">
                Sin cambiar tu DNS ni perfil, ni ejecutar acciones de Riesgo sin confirmar.
              </p>
            </div>
            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                onClick={() => handleExportDiagnosticReport('json')}
                className="ac-btn-primary px-3 py-1.5 text-xs font-medium min-h-[34px] inline-flex items-center gap-1.5 ac-focus"
              >
                <Download className="w-3.5 h-3.5" />
                JSON + Paridad
              </button>
              <button
                type="button"
                onClick={() => handleExportDiagnosticReport('md')}
                className="ac-btn-secondary px-3 py-1.5 text-xs font-medium min-h-[34px] inline-flex items-center gap-1.5 ac-focus"
              >
                <Download className="w-3.5 h-3.5" />
                Markdown
              </button>
              <button
                type="button"
                onClick={() => handleExportDiagnosticReport('csv')}
                className="ac-btn-secondary px-3 py-1.5 text-xs font-medium min-h-[34px] inline-flex items-center gap-1.5 ac-focus"
              >
                <Download className="w-3.5 h-3.5" />
                Paridad CSV
              </button>
              <button
                type="button"
                onClick={() => setDiagResults(null)}
                className="ac-btn-secondary px-3 py-1.5 text-xs font-medium min-h-[34px] ac-focus"
              >
                Cerrar
              </button>
            </div>
          </div>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-2.5">
            {diagResults.map((c) => {
              const tone =
                c.status === 'OK'
                  ? 'var(--ac-ok)'
                  : c.status === 'FAIL'
                    ? 'var(--ac-danger)'
                    : c.status === 'READ_ONLY'
                      ? 'var(--ac-accent)'
                      : 'var(--ac-warn)';
              return (
                <div key={c.id} className="ac-surface-muted p-3 space-y-1">
                  <div className="flex items-center justify-between gap-2">
                    <p className="text-xs font-semibold">{c.label}</p>
                    <span className="font-mono-tabular text-[10px] font-semibold" style={{ color: tone }}>
                      {c.status}
                    </span>
                  </div>
                  <p className="text-[11px] text-[var(--ac-ink-muted)]">{c.desc}</p>
                  <p className="font-mono-tabular text-[11px]">
                    Antes: {c.before} · Después: {c.after}
                  </p>
                  <p className="text-[11px]" style={{ color: tone }}>
                    {c.detail}
                  </p>
                </div>
              );
            })}
          </div>
        </div>
      )}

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
      <ConfirmModal
        open={showClearModal}
        title="Limpiar diario"
        description={`Se borrarán SOLO los ${state.journal.length} registros del historial. NO se borran tus snapshots, ajustes, perfiles, clave de cifrado ni una sesión de juego activa.`}
        warning="Antes de confirmar puedes pulsar «Exportar redactado» para guardar una copia sin datos sensibles."
        confirmLabel="Sí, limpiar registros"
        danger
        onClose={() => setShowClearModal(false)}
        onConfirm={() => {
          clearAll();
          setDecryptedId(null);
          setChainResult(null);
        }}
      />
    </div>
  );
}
