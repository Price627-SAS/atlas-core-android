import React, { useState } from 'react';
import {
  ChevronDown,
  ChevronUp,
  Download,
  Lock,
  RotateCcw,
  Search,
  ShieldCheck,
  Stethoscope,
  Trash2,
} from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { decryptJournalEntry, redactDiagnosticText, verifyJournalChain } from '../core/crypto';
import { PARITY_MATRIX } from '../core/defaults';
import { downloadTextFile, parityMatrixToCsv, parityMatrixToMarkdown } from '../core/parityExport';
import { beginnerJournalStatusLabel, formatStorageTrimStatus, humanizeForBeginners } from '../core/antiJargon';
import { evaluateJournalGuidance, stripTechnicalNoise } from '../core/journalHonesty';
import { OEM_COMPAT_MATRIX_V44, TRAFFIC_LIGHT_META } from '../core/truthEngine';
import { JournalEntry, JournalStatus } from '../types/atlas';
import { ConfirmModal } from './ConfirmModal';
import { AtlasJournalIcon, AtlasSearchIcon, AtlasShieldIcon } from './AtlasIcons';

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
  const [expandedTechIds, setExpandedTechIds] = useState<Record<string, boolean>>({});
  const [showClearModal, setShowClearModal] = useState(false);
  const [diagResults, setDiagResults] = useState<DiagCheck[] | null>(null);

  const isBeginner = state.uxMode === 'principiante';
  const newestReversible = state.journal.find((j) => j.reversible && !j.rolledBack && j.keyPath);

  const toggleTech = (id: string) => {
    setExpandedTechIds((prev) => ({ ...prev, [id]: !prev[id] }));
  };

  const filtered = state.journal.filter((j) => {
    if (statusFilter !== 'ALL' && j.status !== statusFilter) return false;
    if (!search.trim()) return true;
    const q = search.toLowerCase();
    return (
      j.action.toLowerCase().includes(q) ||
      (!isBeginner && j.command.toLowerCase().includes(q)) ||
      (!isBeginner && j.moduleId.toLowerCase().includes(q)) ||
      (j.diagnosticDetail?.toLowerCase().includes(q) ?? false)
    );
  });

  const handleVerifyChain = async () => {
    const res = await verifyJournalChain(state.journal);
    setChainResult(res);
    pushToast(
      res.valid
        ? isBeginner
          ? `Tu historial está íntegro (${res.checked} registro${res.checked === 1 ? '' : 's'}).`
          : `Cadena SHA-256 íntegra (${res.checked} entradas verificadas).`
        : isBeginner
          ? 'Se detectó un registro que no coincide.'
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
      pushToast('No se pudo abrir el detalle cifrado.', 'danger');
    }
  };

  const handleExportRedacted = () => {
    const raw = JSON.stringify(
      {
        app: 'Atlas Core v4.4.1',
        package: 'com.atlascore.android',
        exportedAt: new Date().toISOString(),
        dns: state.settings.privateDnsHost,
        privilegeMode: state.privilegeMode,
        thermalC: state.telemetry.tempC ?? 'No disponible',
        entriesCount: state.journal.length,
        entries: state.journal.map((j) => ({
          seq: j.seq,
          status: j.status,
          probeStatus: j.probeStatus ?? 'NOT_APPLICABLE',
          exitCode: j.exitCode,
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
    downloadTextFile(`atlas-core-diario-redactado-${Date.now()}.json`, redacted, 'application/json');
    pushToast(
      isBeginner ? 'Historial exportado sin datos privados.' : 'Diario exportado con DNS privado y secretos redactados.',
      'ok',
    );
  };

  const handleRunSafeDiagnostic = async () => {
    const chain = await verifyJournalChain(state.journal);
    const hasPrivateDns = Boolean(state.settings.privateDnsHost.trim());
    const checks: DiagCheck[] = [
      {
        id: 'diag.priv',
        label: isBeginner ? 'Permiso para hacer ajustes' : 'Conexión con Shizuku',
        desc: isBeginner
          ? 'Comprueba si Atlas Core puede aplicar mejoras seguras.'
          : 'Comprueba si el modo actual permite cambios sin root.',
        before: state.privilegeMode === 'shizuku' ? 'Disponible' : 'Solo lectura',
        after: 'Sin cambios',
        status: state.privilegeMode === 'shizuku' ? 'OK' : 'READ_ONLY',
        detail: isBeginner
          ? 'En la app Android se comprueba el permiso real del sistema.'
          : 'En el APK nativo consulta Shizuku.pingBinder() y UID 2000 real.',
      },
      {
        id: 'diag.thermal',
        label: 'Temperatura y batería',
        desc: 'Verifica que el equipo esté en una zona segura.',
        before: `${state.telemetry.tempC !== null ? `${state.telemetry.tempC} °C${state.telemetry.isSimulatedTemp ? ' (sim)' : ''}` : 'N/D'} · ${state.telemetry.batteryPct !== null ? `${state.telemetry.batteryPct}%` : 'N/D'}`,
        after:
          state.telemetry.tempC === null
            ? 'No disponible en web'
            : state.telemetry.tempC <= 38
              ? 'Normal'
              : state.telemetry.tempC >= 42
                ? 'Alta'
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
            ? 'El navegador no expone temperatura real; la app Android lee el sensor.'
            : state.telemetry.tempC <= 38
              ? 'Temperatura normal.'
              : 'Protección por calor activa.',
      },
      {
        id: 'diag.anim',
        label: 'Fluidez y animaciones',
        desc: 'Lee tu ajuste actual sin cambiar tu perfil.',
        before: `${state.settings.animationScale}x`,
        after: `Sin cambios (${state.activeProfileId})`,
        status: 'OK',
        detail: isBeginner ? 'Tu perfil permanece igual.' : 'En el APK lee window, transition y animator.',
      },
      {
        id: 'diag.net',
        label: isBeginner ? 'Filtro seguro de internet' : 'DNS privado (protegido)',
        desc: 'Solo lectura: nunca modifica tu conexión.',
        before: hasPrivateDns ? 'Configurado (oculto)' : 'Automático',
        after: 'Sin cambios',
        status: 'OK',
        detail: isBeginner
          ? 'Tu conexión está protegida y no se alteró.'
          : 'DNS privado protegido: no se vuelve automático sin confirmación.',
      },
      {
        id: 'diag.journal',
        label: isBeginner ? 'Seguridad del historial' : 'Integridad del Diario cifrado',
        desc: isBeginner
          ? 'Comprueba que ningún registro haya sido modificado.'
          : 'Comprueba la cadena SHA-256 de los registros.',
        before: `${state.journal.length} registro(s)`,
        after: chain.valid ? 'Íntegro' : 'Revisar',
        status: chain.valid ? 'OK' : 'FAIL',
        detail: chain.valid
          ? isBeginner
            ? 'Todos los registros están en orden.'
            : `Cadena verificada (${chain.checked} entradas).`
          : 'Se detectó una diferencia en el historial.',
      },
    ];
    setDiagResults(checks);
    pushToast(
      `Comprobación completa: ${checks.filter((c) => c.status === 'OK').length}/${checks.length} bien.`,
      'ok',
    );
  };

  const handleExportDiagnosticReport = (format: 'json' | 'md' | 'csv' = 'json') => {
    if (!diagResults) return;
    if (format === 'csv') {
      downloadTextFile(`atlas-core-paridad-${Date.now()}.csv`, parityMatrixToCsv(PARITY_MATRIX), 'text/csv;charset=utf-8');
      pushToast('Exportación CSV lista.', 'ok');
      return;
    }
    if (format === 'md') {
      const header = `# Atlas Core v4.4.1 — Informe de Diagnóstico\n\n- Exportado: ${new Date().toISOString()}\n- Perfil activo: ${state.activeProfileId}\n\n## Comprobaciones seguras\n\n| Comprobación | Estado | Antes | Después | Detalle |\n| --- | --- | --- | --- | --- |\n${diagResults.map((c) => `| ${c.label} | ${c.status} | ${c.before} | ${c.after} | ${c.detail} |`).join('\n')}\n\n`;
      const md = redactDiagnosticText(`${header}${parityMatrixToMarkdown(PARITY_MATRIX, '4.4.1')}`, state.settings.privateDnsHost);
      downloadTextFile(`atlas-core-diagnostico-${Date.now()}.md`, md, 'text/markdown;charset=utf-8');
      pushToast('Informe Markdown exportado (redactado).', 'ok');
      return;
    }
    const raw = JSON.stringify(
      {
        app: 'Atlas Core v4.4.1',
        type: 'prueba_diagnostico_seguro',
        exportedAt: new Date().toISOString(),
        dns: state.settings.privateDnsHost,
        activeProfileId: state.activeProfileId,
        checks: diagResults,
      },
      null,
      2,
    );
    downloadTextFile(
      `atlas-core-diagnostico-seguro-${Date.now()}.json`,
      redactDiagnosticText(raw, state.settings.privateDnsHost),
      'application/json',
    );
    pushToast('Reporte de diagnóstico exportado (redactado).', 'ok');
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div className="flex items-start gap-3">
          <div className="w-11 h-11 rounded-[16px_8px_16px_8px] bg-[var(--ac-area-journal-soft)] text-[var(--ac-area-journal)] flex items-center justify-center shrink-0 mt-0.5">
            <AtlasJournalIcon className="w-6 h-6" active />
          </div>
          <div>
            <h1 className="font-display text-2xl sm:text-3xl font-extrabold tracking-tight">Diario de cambios</h1>
            <p className="text-sm text-[var(--ac-ink-muted)] mt-1">
              {isBeginner
                ? 'Aquí ves qué cambió en lenguaje claro y puedes deshacerlo cuando quieras.'
                : 'Historial cifrado (AES-256-GCM) con trazas completas, sondas reales y restauración segura.'}
            </p>
          </div>
        </div>

        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={handleRunSafeDiagnostic}
            className="ac-btn-secondary px-3.5 py-2 text-xs font-semibold min-h-[40px] inline-flex items-center gap-1.5 whitespace-nowrap border-[var(--ac-accent)] text-[var(--ac-accent)] ac-focus"
          >
            <Stethoscope className="w-3.5 h-3.5" />
            Comprobar estado
          </button>
          {!isBeginner && (
            <button
              type="button"
              onClick={handleVerifyChain}
              className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 whitespace-nowrap ac-focus"
            >
              <AtlasShieldIcon className="w-3.5 h-3.5" />
              Verificar SHA-256
            </button>
          )}
          <button
            type="button"
            onClick={handleExportRedacted}
            className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 whitespace-nowrap ac-focus"
          >
            <Download className="w-3.5 h-3.5" />
            {isBeginner ? 'Exportar copia' : 'Exportar redactado'}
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
            className="ac-btn-sculpted px-3.5 py-2 text-xs font-bold min-h-[40px] inline-flex items-center gap-1.5 whitespace-nowrap ac-focus"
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
        <div className="ac-card-expressive p-5 space-y-3 border-[var(--ac-border-strong)]">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h2 className="font-display text-base font-semibold">Resultado de la comprobación</h2>
              <p className="text-xs text-[var(--ac-ink-muted)]">
                No se modificó tu conexión ni tu perfil.
              </p>
            </div>
            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                onClick={() => handleExportDiagnosticReport('json')}
                className="ac-btn-secondary px-3 py-1.5 text-xs font-medium min-h-[34px] inline-flex items-center gap-1.5 ac-focus"
              >
                <Download className="w-3.5 h-3.5" />
                Exportar JSON
              </button>
              {!isBeginner && (
                <>
                  <button
                    type="button"
                    onClick={() => handleExportDiagnosticReport('md')}
                    className="ac-btn-secondary px-3 py-1.5 text-xs font-medium min-h-[34px] ac-focus"
                  >
                    Markdown
                  </button>
                  <button
                    type="button"
                    onClick={() => handleExportDiagnosticReport('csv')}
                    className="ac-btn-secondary px-3 py-1.5 text-xs font-medium min-h-[34px] ac-focus"
                  >
                    Exportar CSV
                  </button>
                </>
              )}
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
                    <span className="text-[11px] font-semibold" style={{ color: tone }}>
                      {c.status === 'OK'
                        ? 'Bien'
                        : c.status === 'READ_ONLY'
                          ? 'Solo lectura'
                          : c.status === 'WARN'
                            ? 'Atención'
                            : 'Revisar'}
                    </span>
                  </div>
                  <p className="text-[11px] text-[var(--ac-ink-muted)]">{c.desc}</p>
                  <p className="text-[11px]">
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

      {chainResult && !isBeginner && (
        <div
          className="p-4 rounded-[16px] border text-sm"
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

      {/* Search + filter */}
      <div className="flex flex-col sm:flex-row gap-3 items-stretch sm:items-center justify-between">
        <div className="relative flex-1 max-w-md">
          <AtlasSearchIcon className="w-4 h-4 text-[var(--ac-ink-muted)] absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="search"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder={isBeginner ? 'Buscar un cambio…' : 'Buscar acción, comando o detalle…'}
            className="w-full pl-9 pr-3 py-2 text-sm rounded-[14px_7px_14px_7px] border border-[var(--ac-border)] bg-[var(--ac-surface)] text-[var(--ac-ink)] ac-focus"
          />
        </div>
        <select
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value as 'ALL' | JournalStatus)}
          className="px-3 py-2 text-xs rounded-[14px] border border-[var(--ac-border)] bg-[var(--ac-surface)] text-[var(--ac-ink)] min-h-[40px] ac-focus"
        >
          <option value="ALL">Todos ({state.journal.length})</option>
          <option value="OK">{isBeginner ? 'Completado' : 'OK'}</option>
          <option value="ROLLED_BACK">{isBeginner ? 'Deshecho' : 'ROLLED_BACK'}</option>
          <option value="FAILED_VERIFICATION">{isBeginner ? 'No comprobado' : 'FAILED_VERIFICATION'}</option>
          <option value="BLOCKED_THERMAL">{isBeginner ? 'Pausado por calor' : 'BLOCKED_THERMAL'}</option>
          <option value="BLOCKED_PRIVILEGE">{isBeginner ? 'Requiere permiso' : 'BLOCKED_PRIVILEGE'}</option>
          <option value="BLOCKED_ALLOWLIST">{isBeginner ? 'No permitido' : 'BLOCKED_ALLOWLIST'}</option>
        </select>
      </div>

      {filtered.length === 0 ? (
        <div className="ac-card-expressive p-10 text-center space-y-2">
          <Lock className="w-6 h-6 mx-auto text-[var(--ac-ink-muted)]" />
          <p className="text-sm font-medium">Todavía no hay cambios registrados en esta vista.</p>
          <p className="text-xs text-[var(--ac-ink-muted)]">
            Pulsa «Comprobar todo» en el Panel o ajusta una opción en Herramientas para ver aquí el historial.
          </p>
        </div>
      ) : (
        <div className="space-y-3">
          {filtered.map((entry) => {
            const isDecrypted = decryptedId === entry.id;
            const isTechOpen = Boolean(expandedTechIds[entry.id]);
            const isTrimLike =
              entry.probeStatus === 'APPLIED_NO_PROBE' ||
              entry.probeStatus === 'PROBE_FAILED' ||
              /fstrim/i.test(entry.command);
            const trimInfo = isTrimLike ? formatStorageTrimStatus(entry.probeStatus, isBeginner) : null;

            const isFailedEntry =
              entry.probeStatus === 'PROBE_FAILED' ||
              entry.status === 'FAILED_VERIFICATION' ||
              entry.status === 'BLOCKED_ALLOWLIST' ||
              entry.status === 'BLOCKED_THERMAL';
            const guidance = evaluateJournalGuidance(
              entry.action,
              entry.command,
              entry.diagnosticDetail,
              entry.probeStatus,
              isFailedEntry,
            );

            const statusColor =
              guidance.isUnverified || entry.probeStatus === 'APPLIED_NO_PROBE'
                ? 'var(--ac-warn)'
                : isFailedEntry
                  ? 'var(--ac-danger)'
                  : entry.status === 'ROLLED_BACK'
                    ? 'var(--ac-ink-muted)'
                    : 'var(--ac-ok)';

            const statusLabel = isBeginner
              ? guidance.honestStatusLabel || beginnerJournalStatusLabel(entry.status, entry.probeStatus)
              : entry.probeStatus === 'APPLIED_NO_PROBE'
                ? 'No verificado (APPLIED_NO_PROBE)'
                : entry.probeStatus === 'PROBE_FAILED'
                  ? 'PROBE_FAILED'
                  : entry.status;

            const rawHumanTitle = humanizeForBeginners(entry.action, isBeginner);
            const simpleTitle = isBeginner ? stripTechnicalNoise(rawHumanTitle) : rawHumanTitle;
            const rawDetail = guidance.plainExplanation
              ?? (trimInfo ? trimInfo.summary : entry.diagnosticDetail ? humanizeForBeginners(entry.diagnosticDetail, isBeginner) : '');
            const simpleDetail = rawDetail ? (isBeginner ? stripTechnicalNoise(rawDetail) : rawDetail) : null;

            return (
              <div key={entry.id} className="ac-card-expressive p-5 space-y-3">
                <div className="flex flex-col sm:flex-row sm:items-start justify-between gap-3">
                  <div className="min-w-0 space-y-1">
                    <div className="flex flex-wrap items-center gap-x-2 gap-y-0.5 text-xs">
                      <span className={isBeginner ? 'text-[var(--ac-ink-muted)]' : 'font-mono-tabular text-[var(--ac-ink-muted)]'}>
                        #{entry.seq}
                      </span>
                      <span className="font-semibold" style={{ color: statusColor }}>
                        {statusLabel}
                      </span>
                      <span className="text-[var(--ac-ink-muted)]">·</span>
                      <span className="text-[var(--ac-ink-muted)]">
                        {new Date(entry.timestamp).toLocaleString()}
                      </span>
                    </div>
                    <h2 className="font-display text-base font-semibold text-[var(--ac-ink)]">{simpleTitle}</h2>
                    {simpleDetail && (
                      <p
                        className="text-xs leading-relaxed"
                        style={{ color: guidance.isUnverified || entry.probeStatus === 'APPLIED_NO_PROBE' ? 'var(--ac-warn)' : 'var(--ac-ink-muted)' }}
                      >
                        {simpleDetail}
                      </p>
                    )}
                    {guidance.recommendedAction !== 'none' && guidance.actionLabel && (
                      <p className="text-[11px] font-medium text-[var(--ac-accent)] pt-0.5">
                        Alternativa segura en APK Android: {guidance.actionLabel}
                      </p>
                    )}
                  </div>

                  <div className="flex flex-wrap items-center gap-2 shrink-0">
                    {entry.reversible && !entry.rolledBack && (
                      <button
                        type="button"
                        onClick={() => rollbackEntry(entry.id)}
                        className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[36px] inline-flex items-center gap-1 ac-focus"
                      >
                        <RotateCcw className="w-3 h-3" />
                        Deshacer
                      </button>
                    )}
                    {entry.rolledBack && (
                      <span className="text-xs text-[var(--ac-ink-muted)]">Deshecho</span>
                    )}
                    {!isBeginner && (
                      <button
                        type="button"
                        onClick={() => toggleTech(entry.id)}
                        className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[36px] inline-flex items-center gap-1 ac-focus"
                      >
                        <span>Ver detalle técnico</span>
                        {isTechOpen ? <ChevronUp className="w-3.5 h-3.5" /> : <ChevronDown className="w-3.5 h-3.5" />}
                      </button>
                    )}
                  </div>
                </div>

                {/* Detalle técnico íntegro SOLO en modo Avanzado/Experto colapsable */}
                {!isBeginner && isTechOpen && (
                  <div className="pt-3 border-t border-[var(--ac-border)] space-y-3">
                    <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                      <p className="font-mono-tabular text-[var(--ac-ink-muted)] break-all">
                        cmd: {entry.command}
                        {typeof entry.exitCode === 'number' ? ` · exit=${entry.exitCode}` : ''}
                        {entry.probeStatus ? ` · probe=${entry.probeStatus}` : ''}
                      </p>
                      <button
                        type="button"
                        onClick={() => (isDecrypted ? setDecryptedId(null) : handleDecrypt(entry))}
                        className="ac-btn-secondary px-3 py-1.5 text-xs font-medium min-h-[34px] ac-focus"
                      >
                        {isDecrypted ? 'Ocultar payload' : 'Descifrar AES-256'}
                      </button>
                    </div>

                    <div className="grid grid-cols-2 sm:grid-cols-5 gap-2 text-[11px]">
                      {entry.steps.map((st, idx) => (
                        <div key={`${entry.id}_${idx}`} className="ac-surface-muted p-2">
                          <p className="font-semibold">
                            {st.phase} · {st.status === 'ok' ? 'OK' : st.status === 'fail' ? 'Fallo' : 'Sin sonda/Bloq.'}
                          </p>
                          <p className="text-[var(--ac-ink-muted)] mt-0.5 leading-snug">{st.detail}</p>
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
                )}
              </div>
            );
          })}
        </div>
      )}

      {/* Matriz de compatibilidad OEM v4.4.0 */}
      <section className="ac-surface p-5 space-y-4">
        <div>
          <h2 className="font-display text-lg font-bold text-[var(--ac-ink)]">Compatibilidad por fabricante</h2>
          <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
            Estado honesto y alternativa recomendada para cada marca (Honor, Samsung, Xiaomi, Pixel y Motorola).
          </p>
        </div>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
          {OEM_COMPAT_MATRIX_V44.map((oem) => (
            <div key={oem.id} className="p-4 rounded-2xl border border-[var(--ac-border)] bg-[var(--ac-surface-2)] space-y-2.5">
              <div className="flex items-center justify-between gap-2">
                <span className="font-display text-sm font-bold text-[var(--ac-ink)]">{oem.vendor}</span>
                <span className="text-xs text-[var(--ac-ink-muted)]">{oem.skin}</span>
              </div>
              <div className="space-y-2">
                {oem.features.map((f) => {
                  const meta = TRAFFIC_LIGHT_META[f.status];
                  return (
                    <div key={f.feature} className="text-xs space-y-0.5">
                      <div className="flex items-center justify-between gap-2">
                        <span className="font-semibold text-[var(--ac-ink)]">{f.feature}</span>
                        <span
                          className="text-xs font-semibold px-2 py-0.5 rounded-full whitespace-nowrap shrink-0"
                          style={{ color: meta.colorVar, backgroundColor: meta.softBgVar }}
                        >
                          {meta.beginnerLabel}
                        </span>
                      </div>
                      <p className="text-[var(--ac-ink-muted)] leading-snug">{f.note} Alternativa: {f.alternative}</p>
                    </div>
                  );
                })}
              </div>
            </div>
          ))}
        </div>
      </section>

      <ConfirmModal
        open={showClearModal}
        title="Limpiar diario (No se puede deshacer)"
        description={`Se borrarán SOLO los ${state.journal.length} registros del historial. NO se borran tus copias previas, ajustes, perfiles ni claves de seguridad.`}
        warning="No se puede deshacer una vez borrados los registros. Antes de confirmar puedes pulsar «Exportar copia» para guardar un respaldo."
        requireSecondCheck
        secondCheckLabel="Confirmo que quiero borrar los registros del diario y entiendo que no se puede deshacer."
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
