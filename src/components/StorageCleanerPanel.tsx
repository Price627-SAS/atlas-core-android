import React, { useEffect, useMemo, useRef, useState } from 'react';
import { FolderSearch, RotateCcw, Shield, Trash2 } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import {
  classifyFileCategory,
  CleanerTrashBatch,
  detectRemovedAppLeftovers,
  emptyTrashForever,
  executeConfirmedCleanup,
  findLargeFiles,
  formatBytesHuman,
  groupDuplicateFiles,
  restoreTrashBatch,
  ScannedFileItem,
} from '../core/storageCleaner';
import { ConfirmModal } from './ConfirmModal';

type CleanerSubTab = 'limpiar' | 'restos' | 'grandes' | 'repetidos' | 'via';

interface StorageCleanerPanelProps {
  initialSubTab?: CleanerSubTab;
  onOpenPermissions?: () => void;
}

export function StorageCleanerPanel({ initialSubTab = 'limpiar', onOpenPermissions }: StorageCleanerPanelProps = {}) {
  const { state, executePsevj, pushToast } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  const [subTab, setSubTab] = useState<CleanerSubTab>(initialSubTab);
  useEffect(() => {
    setSubTab(initialSubTab);
  }, [initialSubTab]);

  const [files, setFiles] = useState<ScannedFileItem[]>([]);
  const [selectedIds, setSelectedIds] = useState<string[]>([]);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [confirmEmptyTrash, setConfirmEmptyTrash] = useState(false);
  const [trashBatches, setTrashBatches] = useState<CleanerTrashBatch[]>([]);
  const [lastProbeNote, setLastProbeNote] = useState<string | null>(null);

  const handleFilesSelected = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const picked = Array.from(e.target.files ?? []);
    if (picked.length === 0) return;
    const scanned: ScannedFileItem[] = [];
    for (let i = 0; i < picked.length; i++) {
      const f = picked[i];
      const relPath = (f as File & { webkitRelativePath?: string }).webkitRelativePath || f.name;
      let hashHex: string | undefined;
      if (f.size > 0 && f.size <= 8 * 1024 * 1024 && globalThis.crypto?.subtle) {
        try {
          const buf = await f.arrayBuffer();
          const digest = await globalThis.crypto.subtle.digest('SHA-256', buf);
          hashHex = Array.from(new Uint8Array(digest))
            .map((b) => b.toString(16).padStart(2, '0'))
            .join('');
        } catch {
          hashHex = undefined;
        }
      }
      scanned.push({
        id: `f_${Date.now()}_${i}`,
        name: f.name,
        path: relPath,
        sizeBytes: f.size,
        lastModifiedMs: f.lastModified,
        category: classifyFileCategory(f.name, f.size, undefined, relPath),
        hashHex,
      });
    }
    setFiles(scanned);
    setSelectedIds([]);
    setLastProbeNote(null);
    pushToast(`Se analizaron ${scanned.length} archivo(s) reales localmente (no subidos a ningún servidor).`, 'ok');
    e.target.value = '';
  };

  const largeFiles = useMemo(() => findLargeFiles(files, 1024 * 1024), [files]);
  const duplicateGroups = useMemo(() => groupDuplicateFiles(files), [files]);
  const leftovers = useMemo(
    () => detectRemovedAppLeftovers(files, state.packages.map((p) => p.packageName)),
    [files, state.packages],
  );
  const cleanupCandidates = useMemo(
    () => files.filter((f) => f.category === 'cache' || f.category === 'temp' || f.category === 'leftover'),
    [files],
  );

  const selectedBytes = useMemo(
    () => files.filter((f) => selectedIds.includes(f.id)).reduce((acc, f) => acc + f.sizeBytes, 0),
    [files, selectedIds],
  );

  const activeTrashBatches = trashBatches.filter((b) => !b.restored);
  const totalTrashItems = activeTrashBatches.reduce((acc, b) => acc + b.items.length, 0);
  const totalTrashBytes = activeTrashBatches.reduce((acc, b) => acc + b.totalBytes, 0);

  const toggleSelected = (id: string) => {
    setSelectedIds((prev) => (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]));
  };

  const handleConfirmCleanup = async () => {
    const res = executeConfirmedCleanup(files, selectedIds, true);
    setConfirmOpen(false);
    if (res.blockedReason || !res.trashBatch) {
      pushToast(res.blockedReason ?? 'Sin cambios.', 'warn');
      return;
    }
    setFiles(res.remaining);
    setSelectedIds([]);
    setTrashBatches((prev) => [res.trashBatch!, ...prev]);
    const note = isBeginner
      ? `Se apartaron ${res.deleted.length} elemento(s) (${formatBytesHuman(res.trashBatch.totalBytes)}) en la papelera reversible. Sin sonda en navegador (solo en Android se comprueba el espacio real).`
      : `Limpieza lógica aplicada (${res.deleted.length} ítems, ${formatBytesHuman(res.trashBatch.totalBytes)}). En web solo se retiran de la vista previa (en Android mueve a papelera y mide StatFs).`;
    setLastProbeNote(note);

    await executePsevj({
      action: `Apartar ${res.deleted.length} archivo(s) en papelera`,
      moduleId: 'atlas.storage_cleaner',
      command: `atlas cleaner trash --confirm --count ${res.deleted.length}`,
      risk: 'Normal',
      requiresUid2000: false,
      reversible: false,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => s,
    });
  };

  const handleRestoreBatch = (batchId: string) => {
    const batch = trashBatches.find((b) => b.id === batchId);
    if (!batch || batch.restored) return;
    const { restoredFiles, updatedBatch } = restoreTrashBatch(files, batch);
    setFiles(restoredFiles);
    setTrashBatches((prev) => prev.map((b) => (b.id === batchId ? updatedBatch : b)));
    pushToast('Elementos restaurados desde la papelera.', 'ok');
  };

  const handleEmptyTrashForever = async () => {
    const res = emptyTrashForever(trashBatches, true, true);
    setConfirmEmptyTrash(false);
    if (res.blockedReason) {
      pushToast(res.blockedReason, 'warn');
      return;
    }
    setTrashBatches(res.remainingBatches);
    await executePsevj({
      action: `Vaciar papelera definitiva (${res.purgedItems} archivo(s), No se puede deshacer)`,
      moduleId: 'atlas.storage_cleaner',
      command: `atlas cleaner purge-trash --confirmed --count ${res.purgedItems}`,
      risk: 'Riesgo',
      requiresUid2000: false,
      riskOverrideConfirmed: true,
      reversible: false,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => s,
    });
  };

  return (
    <div className="ac-surface p-5 space-y-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="font-display text-base font-semibold">
            {isBeginner ? 'Liberar espacio, restos y archivos' : 'Limpieza segura, restos de apps, grandes, duplicados y puente'}
          </h2>
          <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
            {isBeginner
              ? 'Nada se borra sin tu confirmación. Todo pasa primero a una papelera reversible antes de eliminarse definitivamente.'
              : 'Equivalente propio de Atlas Core (Scoped Storage en APK; análisis local File API en web). Cero marcas externas y confirmación explícita.'}
          </p>
        </div>

        <input
          ref={fileInputRef}
          type="file"
          multiple
          onChange={handleFilesSelected}
          className="hidden"
          aria-label="Seleccionar archivos para analizar"
        />
        <button
          type="button"
          onClick={() => fileInputRef.current?.click()}
          className="ac-btn-primary px-3.5 py-2 text-xs font-semibold min-h-[38px] inline-flex items-center gap-1.5 ac-focus"
        >
          <FolderSearch className="w-3.5 h-3.5" />
          {isBeginner ? 'Elegir archivos para revisar' : 'Analizar archivos reales'}
        </button>
      </div>

      <div className="flex flex-wrap gap-1 p-1 ac-surface-muted w-fit">
        {([
          { id: 'limpiar', label: isBeginner ? 'Cachés y temporales' : 'Basura y cachés' },
          { id: 'restos', label: 'Restos de apps quitadas' },
          { id: 'grandes', label: 'Archivos grandes' },
          { id: 'repetidos', label: isBeginner ? 'Archivos repetidos' : 'Duplicados SHA-256' },
          { id: 'via', label: isBeginner ? 'Vía de permisos' : 'Puente unificado' },
        ] as const).map((t) => (
          <button
            key={t.id}
            type="button"
            onClick={() => setSubTab(t.id)}
            className={`px-3 py-1.5 text-xs font-medium rounded-[calc(var(--ac-radius-sm)-2px)] min-h-[34px] ac-focus ${
              subTab === t.id ? 'bg-[var(--ac-surface)] shadow-sm' : 'text-[var(--ac-ink-muted)]'
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      {lastProbeNote && (
        <p className="text-xs p-3 rounded-[var(--ac-radius-sm)] bg-[var(--ac-ok-soft)] text-[var(--ac-ok)]">
          {lastProbeNote}
        </p>
      )}

      {subTab !== 'via' && files.length === 0 && (
        <div className="p-6 rounded-[var(--ac-radius-sm)] border border-dashed border-[var(--ac-border-strong)] bg-[var(--ac-surface-2)] text-center space-y-2">
          <p className="text-sm font-medium">No inventamos archivos ni restos falsos</p>
          <p className="text-xs text-[var(--ac-ink-muted)]">
            {subTab === 'restos'
              ? 'En la app Android analizamos carpetas huérfanas de aplicaciones desinstaladas antes de proponer limpieza. Aquí puedes elegir archivos locales para probar el filtro.'
              : isBeginner
                ? 'Pulsa «Elegir archivos para revisar» para buscar archivos repetidos, pesados o temporales en tu dispositivo de forma privada. En la app Android también revisa la caché real del equipo.'
                : 'En navegador usa File API local con SHA-256 real. En APK Android analiza cacheDir/externalCacheDir/filesDir y restos con StatFs y sonda posterior.'}
          </p>
        </div>
      )}

      {subTab === 'limpiar' && files.length > 0 && (
        <div className="space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
            <span className="text-[var(--ac-ink-muted)]">
              Candidatos detectados: <strong className="text-[var(--ac-ink)]">{cleanupCandidates.length}</strong> · Seleccionados: <strong className="text-[var(--ac-accent)]">{selectedIds.length} ({formatBytesHuman(selectedBytes)})</strong>
            </span>
            <button
              type="button"
              disabled={selectedIds.length === 0}
              onClick={() => setConfirmOpen(true)}
              className="ac-btn-primary px-3 py-1.5 text-xs font-semibold min-h-[34px] inline-flex items-center gap-1.5 disabled:opacity-50"
            >
              <Trash2 className="w-3.5 h-3.5" />
              Apartar seleccionados en papelera
            </button>
          </div>
          <ul className="divide-y divide-[var(--ac-border)] rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-surface-2)] max-h-60 overflow-y-auto">
            {files.map((f) => (
              <li key={f.id} className="px-3 py-2 flex items-center justify-between gap-3 text-xs">
                <label className="inline-flex items-center gap-2.5 min-w-0 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={selectedIds.includes(f.id)}
                    onChange={() => toggleSelected(f.id)}
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                  <span className="truncate font-medium">{f.name}</span>
                </label>
                <span className="font-mono-tabular text-[var(--ac-ink-muted)] shrink-0">
                  {f.category} · {formatBytesHuman(f.sizeBytes)}
                </span>
              </li>
            ))}
          </ul>
        </div>
      )}

      {subTab === 'restos' && files.length > 0 && (
        <div className="space-y-3">
          {leftovers.length === 0 ? (
            <p className="text-xs text-[var(--ac-ink-muted)]">
              No se detectaron paquetes o carpetas residuales de aplicaciones quitadas en tu selección. En Android analiza carpetas huérfanas reales sin inventar cifras.
            </p>
          ) : (
            <>
              <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                <span>
                  Posibles restos de apps quitadas: <strong>{leftovers.length}</strong>
                </span>
                <button
                  type="button"
                  onClick={() => {
                    setSelectedIds(leftovers.map((l) => l.id));
                    setConfirmOpen(true);
                  }}
                  className="ac-btn-primary px-3 py-1.5 text-xs font-semibold min-h-[34px] inline-flex items-center gap-1.5"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                  Apartar restos en papelera
                </button>
              </div>
              <ul className="divide-y divide-[var(--ac-border)] rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-surface-2)]">
                {leftovers.map((f) => (
                  <li key={f.id} className="px-3 py-2 flex items-center justify-between gap-2 text-xs">
                    <span className="truncate font-medium">{f.path || f.name}</span>
                    <span className="font-mono-tabular text-[var(--ac-warn)] shrink-0">{formatBytesHuman(f.sizeBytes)}</span>
                  </li>
                ))}
              </ul>
            </>
          )}
        </div>
      )}

      {subTab === 'grandes' && files.length > 0 && (
        <div className="space-y-2">
          {largeFiles.length === 0 ? (
            <p className="text-xs text-[var(--ac-ink-muted)]">No se detectaron archivos mayores a 1 MB en la selección.</p>
          ) : (
            <ul className="divide-y divide-[var(--ac-border)] rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-surface-2)]">
              {largeFiles.map((f) => (
                <li key={f.id} className="px-3 py-2 flex items-center justify-between gap-2 text-xs">
                  <span className="truncate font-medium">{f.name}</span>
                  <span className="font-mono-tabular text-[var(--ac-warn)] shrink-0">{formatBytesHuman(f.sizeBytes)}</span>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}

      {subTab === 'repetidos' && files.length > 0 && (
        <div className="space-y-3">
          {duplicateGroups.length === 0 ? (
            <p className="text-xs text-[var(--ac-ink-muted)]">No se encontraron archivos repetidos en tu selección.</p>
          ) : (
            duplicateGroups.map((g) => (
              <div key={g.key} className="p-3 rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-surface-2)] space-y-1.5">
                <div className="flex items-center justify-between text-xs">
                  <span className="font-semibold">{g.files.length} copias idénticas</span>
                  <span className="font-mono-tabular text-[var(--ac-accent)]">
                    Recuperable: {formatBytesHuman(g.reclaimableBytes)}
                  </span>
                </div>
                <p className="text-[11px] text-[var(--ac-ink-muted)]">{g.files.map((f) => f.name).join(' · ')}</p>
              </div>
            ))
          )}
        </div>
      )}

      {subTab === 'via' && (
        <div className="p-4 rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-surface-2)] space-y-2.5 text-xs">
          <div className="flex items-center gap-2 font-semibold">
            <Shield className="w-4 h-4 text-[var(--ac-accent)]" />
            <span>{isBeginner ? 'Vía de permisos segura (solo Android)' : 'Puente avanzado propio apoyado en Shizuku / Dhizuku'}</span>
          </div>
          <p className="text-[var(--ac-ink-muted)] leading-relaxed">
            {isBeginner
              ? 'En la app Android puedes usar el asistente principal o el secundario para tareas de limpieza y control de apps en segundo plano, siempre pidiéndote permiso antes.'
              : 'No se copian marcas ni binarios externos. La vía avanzada de Atlas Core reutiliza los enlaces reales Shizuku (UID 2000) y Dhizuku (DeviceOwner IPC) ya integrados en Mi teléfono → Permisos.'}
          </p>
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="font-semibold text-[var(--ac-warn)]">Solo en Android</span>
            {onOpenPermissions && (
              <button
                type="button"
                onClick={onOpenPermissions}
                className="ac-btn-secondary px-3 py-1.5 text-xs font-semibold ac-focus"
              >
                Abrir Apps y permisos →
              </button>
            )}
          </div>
        </div>
      )}

      {activeTrashBatches.length > 0 && (
        <div className="pt-3 border-t border-[var(--ac-border)] space-y-2.5">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h3 className="text-xs font-semibold">
              Papelera reversible ({totalTrashItems} elemento(s) · {formatBytesHuman(totalTrashBytes)})
            </h3>
            <button
              type="button"
              onClick={() => setConfirmEmptyTrash(true)}
              className="px-3 py-1.5 rounded-[var(--ac-radius-sm)] border border-[var(--ac-danger)]/50 text-[11px] font-semibold text-[var(--ac-danger)] hover:bg-[var(--ac-danger-soft)] ac-focus"
            >
              Vaciar papelera (No se puede deshacer)
            </button>
          </div>
          {activeTrashBatches.map((b) => (
            <div key={b.id} className="flex items-center justify-between gap-2 text-xs p-2.5 rounded-[var(--ac-radius-sm)] bg-[var(--ac-surface-2)]">
              <span>
                {b.items.length} elemento(s) · {formatBytesHuman(b.totalBytes)}
              </span>
              <button
                type="button"
                onClick={() => handleRestoreBatch(b.id)}
                className="text-[var(--ac-accent)] font-semibold inline-flex items-center gap-1 hover:underline"
              >
                <RotateCcw className="w-3.5 h-3.5" />
                Restaurar
              </button>
            </div>
          ))}
        </div>
      )}

      <ConfirmModal
        open={confirmOpen}
        title="Confirmar limpieza segura"
        description={`Se apartarán ${selectedIds.length} archivo(s) (${formatBytesHuman(selectedBytes)}) en la papelera reversible.`}
        warning="Podrás restaurarlos desde la papelera en cualquier momento."
        confirmLabel="Apartar en papelera"
        onClose={() => setConfirmOpen(false)}
        onConfirm={handleConfirmCleanup}
      />

      <ConfirmModal
        open={confirmEmptyTrash}
        title="Vaciar papelera definitivamente — No se puede deshacer"
        description={`Se eliminarán de forma permanente ${totalTrashItems} elemento(s) (${formatBytesHuman(totalTrashBytes)}) guardados en la papelera.`}
        warning="No se puede deshacer: los elementos se perderán por completo y no podrán recuperarse."
        requireSecondCheck
        danger
        secondCheckLabel="Entiendo que esta acción NO se puede deshacer y perderé estos elementos."
        confirmLabel="Vaciar definitivamente"
        onClose={() => setConfirmEmptyTrash(false)}
        onConfirm={handleEmptyTrashForever}
      />
    </div>
  );
}
