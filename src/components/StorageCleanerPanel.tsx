import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertTriangle,
  FolderOpen,
  FolderSearch,
  Lock,
  RotateCcw,
  Search,
  Shield,
  Sparkles,
  Trash2,
  XCircle,
} from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import {
  CLEANER_MODULES,
  classifyFileCategory,
  classifyFileSafety,
  CleanerModuleId,
  CleanerTrashBatch,
  describeFileItem,
  detectRemovedAppLeftovers,
  emptyTrashForever,
  executeConfirmedCleanup,
  findLargeFiles,
  formatBytesHuman,
  groupDuplicateFiles,
  moduleForFileItem,
  permanentlyDeleteTrashBatch,
  permanentlyDeleteTrashItem,
  redactCleanerPath,
  restoreSingleTrashItem,
  restoreTrashBatch,
  ScannedFileItem,
} from '../core/storageCleaner';
import { StorageSafetyClass } from '../types/atlas';
import { AtlasSwitch } from './AtlasSwitch';
import { ConfirmModal } from './ConfirmModal';

type CleanerSubTab = 'limpiar' | 'restos' | 'grandes' | 'repetidos' | 'via';
type SortMode = 'size_desc' | 'name_asc' | 'date_desc';

interface StorageCleanerPanelProps {
  initialSubTab?: CleanerSubTab;
  onOpenPermissions?: () => void;
}

const SAFETY_LABELS: Record<StorageSafetyClass, { label: string; badgeClass: string }> = {
  SAFE_CLEAN: {
    label: 'Seguro para limpiar',
    badgeClass: 'bg-[var(--ac-ok-soft)] text-[var(--ac-ok)]',
  },
  MANUAL_REVIEW: {
    label: 'Revisar antes',
    badgeClass: 'bg-[var(--ac-warn-soft)] text-[var(--ac-warn)]',
  },
  PERSONAL_PROTECTED: {
    label: 'Protegido (personal)',
    badgeClass: 'bg-[var(--ac-danger-soft)] text-[var(--ac-danger)]',
  },
};

export function StorageCleanerPanel({ initialSubTab = 'limpiar', onOpenPermissions }: StorageCleanerPanelProps = {}) {
  const { state, executePsevj, pushToast } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const dirInputRef = useRef<HTMLInputElement | null>(null);
  const cancelScanRef = useRef(false);

  const [subTab, setSubTab] = useState<CleanerSubTab>(initialSubTab);
  useEffect(() => {
    setSubTab(initialSubTab);
  }, [initialSubTab]);

  const [files, setFiles] = useState<ScannedFileItem[]>([]);
  const [selectedIds, setSelectedIds] = useState<string[]>([]);
  const [searchQuery, setSearchQuery] = useState('');
  const [moduleFilter, setModuleFilter] = useState<CleanerModuleId | 'all'>('all');
  const [sortMode, setSortMode] = useState<SortMode>('size_desc');
  const [showFullPaths, setShowFullPaths] = useState(false);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [confirmEmptyTrash, setConfirmEmptyTrash] = useState(false);
  const [pendingPermDeleteBatch, setPendingPermDeleteBatch] = useState<string | null>(null);
  const [pendingPermDeleteItem, setPendingPermDeleteItem] = useState<{ batchId: string; itemId: string; name: string } | null>(null);
  const [trashBatches, setTrashBatches] = useState<CleanerTrashBatch[]>([]);
  const [lastProbeNote, setLastProbeNote] = useState<string | null>(null);
  const [scanError, setScanError] = useState<string | null>(null);
  const [permissionState, setPermissionState] = useState<'idle' | 'partial' | 'denied' | 'scanned'>('idle');
  const scanCacheRef = useRef<Map<string, { sizeBytes: number; lastModifiedMs: number; item: ScannedFileItem }>>(new Map());
  const [scanProgress, setScanProgress] = useState<{
    active: boolean;
    processed: number;
    total: number;
    foundBytes: number;
    sourceLabel: string;
    currentFolder: string;
  } | null>(null);

  const getAgeLabel = (ms: number) => {
    if (!ms || ms <= 0) return 'Fecha N/D';
    const days = Math.floor(Math.max(0, Date.now() - ms) / 86_400_000);
    if (days === 0) return 'Hoy';
    if (days === 1) return 'Hace 1 día';
    if (days < 30) return `Hace ${days} días`;
    if (days < 365) return `Hace ${Math.floor(days / 30)} mes(es)`;
    return `Hace ${Math.floor(days / 365)} año(s)`;
  };

  const getSafetyReason = (item: ScannedFileItem, safety: StorageSafetyClass) => {
    if (safety === 'PERSONAL_PROTECTED') {
      return 'No tocar: foto, documento, chat o archivo sensible protegido.';
    }
    if (safety === 'SAFE_CLEAN') {
      if (item.category === 'cache') return 'Caché temporal recreable.';
      if (item.category === 'temp') return 'Archivo temporal o registro antiguo.';
      if (item.category === 'thumbnail') return 'Miniatura regenerable automáticamente.';
      return 'Elemento temporal seguro para apartar.';
    }
    if (item.category === 'apk') return 'Instalador APK: revisa si aún lo necesitas.';
    if (item.category === 'duplicate') return 'Posible repetido: conserva al menos una copia.';
    if (item.category === 'large') return 'Archivo pesado: revísalo antes de confirmar.';
    return 'Revísalo manualmente antes de limpiar.';
  };

  const categoryTitle = (cat: string) => {
    const map: Record<string, string> = {
      cache: 'Cachés',
      temp: 'Temporales y registros',
      thumbnail: 'Miniaturas',
      leftover: 'Restos de apps',
      apk: 'Instaladores APK',
      download: 'Descargas antiguas',
      large: 'Archivos grandes',
      duplicate: 'Archivos repetidos',
      personal: 'Protegidos (No tocar)',
    };
    return map[cat] ?? 'Otros archivos';
  };

  const getExtensionBadge = (name: string) => {
    const dot = name.lastIndexOf('.');
    return dot > 0 && dot < name.length - 1 ? name.slice(dot + 1).toUpperCase().slice(0, 6) : 'ARCHIVO';
  };

  const processPickedFiles = async (rawList: { file: File; path: string; originLabel: string }[], sourceLabel: string) => {
    cancelScanRef.current = false;
    setScanError(null);
    setScanProgress({ active: true, processed: 0, total: rawList.length, foundBytes: 0, sourceLabel, currentFolder: sourceLabel });

    const scanned: ScannedFileItem[] = [];
    let foundBytes = 0;
    const BATCH_SIZE = 4;
    const startedAt = Date.now();
    const TIMEOUT_MS = 20_000;
    try {
      for (let start = 0; start < rawList.length; start += BATCH_SIZE) {
        if (Date.now() - startedAt > TIMEOUT_MS) {
          setScanProgress(null);
          setPermissionState(scanned.length > 0 ? 'partial' : 'idle');
          if (scanned.length > 0) setFiles([...scanned]);
          setScanError(`El análisis alcanzó el tiempo límite (20 s) tras revisar ${scanned.length} archivo(s). Puedes reintentar con una carpeta más concreta.`);
          return;
        }
        if (cancelScanRef.current) {
          setScanProgress(null);
          setPermissionState(scanned.length > 0 ? 'partial' : 'idle');
          if (scanned.length > 0) {
            setFiles([...scanned]);
            setSelectedIds([]);
          }
          pushToast(`Escaneo cancelado tras revisar ${scanned.length} archivo(s).`, 'warn');
          return;
        }
        const batch = rawList.slice(start, start + BATCH_SIZE);
        const batchResults = await Promise.all(
          batch.map(async ({ file: f, path: relPath, originLabel }, offset) => {
            const cached = scanCacheRef.current.get(relPath);
            if (cached && cached.sizeBytes === f.size && cached.lastModifiedMs === f.lastModified) {
              return { ...cached.item, originLabel };
            }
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
            const item: ScannedFileItem = {
              id: `f_${Date.now()}_${start + offset}`,
              name: f.name,
              path: relPath,
              sizeBytes: f.size,
              lastModifiedMs: f.lastModified,
              category: classifyFileCategory(f.name, f.size, undefined, relPath),
              safetyClass: classifyFileSafety(f.name, relPath),
              originLabel,
              hashHex,
            };
            scanCacheRef.current.set(relPath, { sizeBytes: f.size, lastModifiedMs: f.lastModified, item });
            return item;
          }),
        );
        for (const item of batchResults) {
          scanned.push(item);
          foundBytes += item.sizeBytes;
        }
        const lastFolder = batch[batch.length - 1]?.path.split('/').slice(0, -1).join('/') || sourceLabel;
        if (start % (BATCH_SIZE * 2) === 0 || start + BATCH_SIZE >= rawList.length) {
          setFiles([...scanned]);
          setScanProgress({
            active: true,
            processed: Math.min(rawList.length, start + batch.length),
            total: rawList.length,
            foundBytes,
            sourceLabel,
            currentFolder: lastFolder,
          });
        }
      }
      setFiles(scanned);
      setSelectedIds([]);
      setLastProbeNote(null);
      setScanProgress(null);
      setPermissionState('scanned');
      if (scanned.length === 0) {
        pushToast('La carpeta seleccionada no contiene archivos para analizar.', 'info');
      } else {
        pushToast(`Se analizaron ${scanned.length} archivo(s) reales localmente (índice incremental activo, nada subido).`, 'ok');
      }
    } catch (err) {
      setScanProgress(null);
      const msg = err instanceof Error ? err.message : 'No se pudo completar la lectura local.';
      setScanError(`Error real al leer archivos: ${msg}`);
      pushToast(msg, 'danger');
    }
  };

  const handleFilesSelected = async (e: React.ChangeEvent<HTMLInputElement>, originLabel: string) => {
    const picked = Array.from(e.target.files ?? []);
    e.target.value = '';
    if (picked.length === 0) return;
    const mapped = picked.map((f) => ({
      file: f,
      path: (f as File & { webkitRelativePath?: string }).webkitRelativePath || f.name,
      originLabel,
    }));
    await processPickedFiles(mapped, originLabel);
  };

  const handleDirectoryPicker = async () => {
    setScanError(null);
    const picker = (
      window as unknown as {
        showDirectoryPicker?: (opts?: { mode?: 'read' }) => Promise<FileSystemDirectoryHandle>;
      }
    ).showDirectoryPicker;

    if (typeof picker !== 'function') {
      dirInputRef.current?.click();
      return;
    }

    try {
      const rootHandle = await picker({ mode: 'read' });
      const collected: { file: File; path: string; originLabel: string }[] = [];
      cancelScanRef.current = false;
      setScanProgress({ active: true, processed: 0, total: 0, foundBytes: 0, sourceLabel: rootHandle.name, currentFolder: rootHandle.name });

      const walk = async (dir: FileSystemDirectoryHandle, prefix: string, depth: number) => {
        if (cancelScanRef.current || depth > 6 || collected.length >= 1500) return;
        const iter = (dir as unknown as { values: () => AsyncIterable<FileSystemHandle> }).values();
        for await (const entry of iter) {
          if (cancelScanRef.current || collected.length >= 1500) break;
          if (entry.kind === 'file') {
            try {
              const fh = entry as FileSystemFileHandle;
              const f = await fh.getFile();
              collected.push({ file: f, path: `${prefix}/${f.name}`, originLabel: `Carpeta: ${rootHandle.name}` });
              if (collected.length % 15 === 0) {
                setScanProgress({
                  active: true,
                  processed: collected.length,
                  total: collected.length,
                  foundBytes: collected.reduce((a, b) => a + b.file.size, 0),
                  sourceLabel: rootHandle.name,
                  currentFolder: prefix,
                });
              }
            } catch {
              // Skip unreadable single file cleanly
            }
          } else if (entry.kind === 'directory') {
            await walk(entry as FileSystemDirectoryHandle, `${prefix}/${entry.name}`, depth + 1);
          }
        }
      };

      await walk(rootHandle, rootHandle.name, 0);
      await processPickedFiles(collected, rootHandle.name);
    } catch (err) {
      setScanProgress(null);
      const name = err instanceof Error ? err.name : '';
      if (name === 'AbortError') {
        setPermissionState((prev) => (prev === 'idle' ? 'partial' : prev));
        pushToast('Selección de carpeta cancelada. No se accedió a ninguna carpeta.', 'info');
      } else {
        setPermissionState('denied');
        const msg = err instanceof Error ? err.message : 'El navegador restringió el acceso a esa carpeta.';
        setScanError(`Acceso bloqueado o restringido: ${msg}`);
        pushToast('No se pudo abrir la carpeta seleccionada.', 'warn');
      }
    }
  };

  const largeFiles = useMemo(() => findLargeFiles(files, 1024 * 1024), [files]);
  const duplicateGroups = useMemo(() => groupDuplicateFiles(files), [files]);
  const leftovers = useMemo(
    () => detectRemovedAppLeftovers(files, state.packages.map((p) => p.packageName)),
    [files, state.packages],
  );
  const safeCleanCandidates = useMemo(
    () => files.filter((f) => (f.safetyClass ?? classifyFileSafety(f.name, f.path)) === 'SAFE_CLEAN'),
    [files],
  );

  const visibleFiles = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    const filtered = files.filter((f) => {
      const modOk = moduleFilter === 'all' || moduleForFileItem(f) === moduleFilter;
      if (!modOk) return false;
      if (!q) return true;
      return (
        f.name.toLowerCase().includes(q) ||
        redactCleanerPath(f.path, isBeginner).toLowerCase().includes(q) ||
        f.category.toLowerCase().includes(q) ||
        describeFileItem(f).toLowerCase().includes(q)
      );
    });
    return [...filtered].sort((a, b) => {
      if (sortMode === 'name_asc') return a.name.localeCompare(b.name);
      if (sortMode === 'date_desc') return b.lastModifiedMs - a.lastModifiedMs;
      return b.sizeBytes - a.sizeBytes;
    });
  }, [files, searchQuery, moduleFilter, sortMode, isBeginner]);

  const selectedBytes = useMemo(
    () => files.filter((f) => selectedIds.includes(f.id)).reduce((acc, f) => acc + f.sizeBytes, 0),
    [files, selectedIds],
  );

  const activeTrashBatches = trashBatches.filter((b) => !b.restored && b.items.length > 0);
  const totalTrashItems = activeTrashBatches.reduce((acc, b) => acc + b.items.length, 0);
  const totalTrashBytes = activeTrashBatches.reduce((acc, b) => acc + b.totalBytes, 0);

  const toggleSelected = (item: ScannedFileItem) => {
    const safety = item.safetyClass ?? classifyFileSafety(item.name, item.path);
    if (safety === 'PERSONAL_PROTECTED') {
      pushToast('Este archivo está protegido por seguridad (foto, documento, banco o mensajería).', 'warn');
      return;
    }
    setSelectedIds((prev) => (prev.includes(item.id) ? prev.filter((x) => x !== item.id) : [...prev, item.id]));
  };

  const selectAllSafe = () => {
    const safeIds = safeCleanCandidates.map((f) => f.id);
    if (safeIds.length === 0) {
      pushToast('No hay elementos clasificados como seguros para limpiar automáticamente.', 'info');
      return;
    }
    setSelectedIds(safeIds);
    pushToast(`Seleccionados ${safeIds.length} archivo(s) seguros para apartar.`, 'ok');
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
      ? `Se apartaron ${res.deleted.length} elemento(s) (${formatBytesHuman(res.trashBatch.totalBytes)}) en la papelera reversible (0 B liberados todavía; el espacio se libera al vaciarla). Sin sonda en navegador.`
      : `Apartados en papelera (${res.deleted.length} ítems, ${formatBytesHuman(res.trashBatch.totalBytes)}, 0 B liberados hasta vaciar la papelera). En Android verifica copia y borrado real.`;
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
    const { restoredFiles, updatedBatch, renamedPaths, blockedPaths } = restoreTrashBatch(files, batch);
    setFiles(restoredFiles);
    setTrashBatches((prev) => prev.map((b) => (b.id === batchId ? updatedBatch : b)));
    if (blockedPaths.length > 0) {
      pushToast(`Se conservaron ${blockedPaths.length} elemento(s) en papelera porque su ruta original no es segura.`, 'warn');
    } else if (renamedPaths.length > 0) {
      pushToast(`Lote restaurado (${renamedPaths.length} renombrado(s) para no sobrescribir archivos existentes).`, 'ok');
    } else {
      pushToast('Lote restaurado a su ubicación original.', 'ok');
    }
  };

  const handleRestoreItem = (batchId: string, itemId: string) => {
    const batch = trashBatches.find((b) => b.id === batchId);
    if (!batch || batch.restored) return;
    const { restoredFiles, updatedBatch, renamedTo, blockedReason } = restoreSingleTrashItem(files, batch, itemId);
    if (blockedReason) {
      pushToast(blockedReason, 'warn');
      return;
    }
    setFiles(restoredFiles);
    setTrashBatches((prev) => prev.map((b) => (b.id === batchId ? updatedBatch : b)));
    pushToast(
      renamedTo
        ? `Restaurado como «${renamedTo}» para no sobrescribir el archivo existente.`
        : 'Archivo restaurado a su ubicación original.',
      'ok',
    );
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
      action: `Vaciar papelera definitiva (${res.purgedItems} archivo(s), ${formatBytesHuman(res.freedBytes)} liberados, No se puede deshacer)`,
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

  const handlePermanentDeleteBatch = async (batchId: string) => {
    const res = permanentlyDeleteTrashBatch(trashBatches, batchId, true, true);
    setPendingPermDeleteBatch(null);
    if (res.blockedReason) {
      pushToast(res.blockedReason, 'warn');
      return;
    }
    setTrashBatches(res.remainingBatches);
    pushToast(`Lote borrado definitivamente (${res.purgedItems} elemento(s)).`, 'ok');
    await executePsevj({
      action: `Borrar lote permanente de papelera (${res.purgedItems} elemento(s))`,
      moduleId: 'atlas.storage_cleaner',
      command: `atlas cleaner purge-batch --id ${batchId}`,
      risk: 'Riesgo',
      requiresUid2000: false,
      riskOverrideConfirmed: true,
      reversible: false,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => s,
    });
  };

  const handlePermanentDeleteItem = async (batchId: string, itemId: string, name: string) => {
    const res = permanentlyDeleteTrashItem(trashBatches, batchId, itemId, true, true);
    setPendingPermDeleteItem(null);
    if (res.blockedReason) {
      pushToast(res.blockedReason, 'warn');
      return;
    }
    setTrashBatches(res.remainingBatches);
    pushToast(`«${name}» borrado definitivamente.`, 'ok');
    await executePsevj({
      action: `Borrar archivo permanente: ${name}`,
      moduleId: 'atlas.storage_cleaner',
      command: `atlas cleaner purge-item --batch ${batchId} --id ${itemId}`,
      risk: 'Riesgo',
      requiresUid2000: false,
      riskOverrideConfirmed: true,
      reversible: false,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => s,
    });
  };

  return (
    <div className="ac-card-expressive p-5 space-y-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="font-display text-base font-semibold">
            {isBeginner ? 'Liberar espacio, restos y archivos' : 'Limpieza segura por ruta, restos, grandes, duplicados y puente'}
          </h2>
          <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5 leading-relaxed">
            {isBeginner
              ? 'Tus fotos, documentos, chats y apps de banco están bloqueados para que nunca se borren por error. Todo va primero a una papelera reversible.'
              : 'Clasificación segura por ruta/extensión (SAFE_CLEAN / MANUAL_REVIEW / PERSONAL_PROTECTED). En web analiza archivos reales con File System Access / File API y SHA-256.'}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <input
            ref={fileInputRef}
            type="file"
            multiple
            onChange={(e) => handleFilesSelected(e, 'Archivos elegidos')}
            className="hidden"
            aria-label="Seleccionar archivos para analizar"
          />
          <input
            ref={dirInputRef}
            type="file"
            multiple
            {...({ webkitdirectory: '' } as React.InputHTMLAttributes<HTMLInputElement>)}
            onChange={(e) => handleFilesSelected(e, 'Carpeta elegida')}
            className="hidden"
            aria-label="Seleccionar carpeta para analizar"
          />
          <button
            type="button"
            disabled={Boolean(scanProgress?.active)}
            onClick={handleDirectoryPicker}
            className="ac-btn-primary px-4 py-2.5 text-xs font-semibold rounded-full min-h-[44px] inline-flex items-center gap-1.5 disabled:opacity-50 ac-focus"
          >
            <FolderOpen className="w-4 h-4" />
            {permissionState === 'scanned'
              ? 'Elegir otra carpeta'
              : isBeginner
                ? 'Analizar carpeta'
                : 'Elegir carpeta (SAF Web)'}
          </button>
          {permissionState !== 'scanned' && (
            <button
              type="button"
              disabled={Boolean(scanProgress?.active)}
              onClick={() => fileInputRef.current?.click()}
              className="ac-btn-secondary px-4 py-2.5 text-xs font-semibold rounded-full min-h-[44px] inline-flex items-center gap-1.5 disabled:opacity-50 ac-focus"
            >
              <FolderSearch className="w-4 h-4" />
              {isBeginner ? 'Elegir archivos' : 'Archivos sueltos'}
            </button>
          )}
        </div>
      </div>

      {/* Explicit permission / scope state pill bar */}
      <div className="flex flex-wrap items-center justify-between gap-2 px-3.5 py-2.5 rounded-2xl bg-[var(--ac-surface-2)] border border-[var(--ac-border)] text-xs">
        <span className="text-[var(--ac-ink-muted)]">
          Estado del acceso:{' '}
          <strong className="text-[var(--ac-ink)]">
            {permissionState === 'idle'
              ? isBeginner
                ? 'Aún no elegiste archivos o carpeta'
                : 'Sin carpeta autorizada todavía'
              : permissionState === 'partial'
                ? 'Permiso parcial o interrumpido'
                : permissionState === 'denied'
                  ? 'Acceso denegado por el sistema'
                  : `Carpeta lista · ${files.length} archivo(s) analizado(s)`}
          </strong>
        </span>
        {!isBeginner && (
          <span className="text-[var(--ac-ink-muted)]">
            Android: App-specific sin permiso · Android/data y obb según selector/Shizuku
          </span>
        )}
      </div>

      {/* Honest Android/data & Android/obb explanation card */}
      <div className="p-3.5 rounded-2xl border border-[var(--ac-border)] bg-[var(--ac-surface-2)] space-y-2 text-xs">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <span className="font-semibold text-[var(--ac-ink)] flex items-center gap-1.5">
            <Shield className="w-4 h-4 text-[var(--ac-accent)]" />
            Acceso a carpetas protegidas de otras apps
          </span>
          <span className="px-2.5 py-0.5 rounded-full bg-[var(--ac-warn-soft)] text-[var(--ac-warn)] font-semibold text-xs">
            Restringido por el sistema
          </span>
        </div>
        <p className="text-[var(--ac-ink-muted)] leading-relaxed">
          {isBeginner
            ? 'Por privacidad, tu teléfono protege las carpetas internas de otras aplicaciones. Si autorizas una carpeta desde el selector, se analiza al momento y puedes detenerlo cuando quieras.'
            : 'Scoped Storage + MagicOS devuelven null en File.listFiles() sobre Android/data y Android/obb. El APK ofrece selector de carpeta (ACTION_OPEN_DOCUMENT_TREE), listado solo lectura vía Shizuku (ls -1) y enlace a Almacenamiento del sistema.'}
        </p>
      </div>

      {/* Real scan progress + Cancel */}
      {scanProgress?.active && (
        <div className="p-3.5 rounded-[14px] border border-[var(--ac-accent)]/40 bg-[var(--ac-accent-soft)] space-y-2">
          <div className="flex items-center justify-between gap-2 text-xs">
            <div className="space-y-0.5 min-w-0">
              <span className="font-semibold text-[var(--ac-ink)] block truncate">
                Analizando «{scanProgress.currentFolder}»… ({scanProgress.processed}
                {scanProgress.total > 0 ? ` / ${scanProgress.total}` : ''}
                {scanProgress.total > 0 ? ` · ${Math.min(100, Math.round((scanProgress.processed / scanProgress.total) * 100))}%` : ''})
              </span>
              <span className="text-[11px] text-[var(--ac-ink-muted)]">
                Espacio encontrado hasta ahora: {formatBytesHuman(scanProgress.foundBytes)}
              </span>
            </div>
            <button
              type="button"
              onClick={() => {
                cancelScanRef.current = true;
              }}
              className="ac-btn-secondary px-2.5 py-1 text-[11px] font-semibold inline-flex items-center gap-1"
            >
              <XCircle className="w-3.5 h-3.5" />
              Cancelar
            </button>
          </div>
          <div className="h-1.5 rounded-full bg-[var(--ac-surface)] overflow-hidden">
            <div
              className="h-full bg-[var(--ac-accent)] transition-all"
              style={{
                width:
                  scanProgress.total > 0
                    ? `${Math.min(100, Math.round((scanProgress.processed / scanProgress.total) * 100))}%`
                    : '45%',
              }}
            />
          </div>
        </div>
      )}

      {scanError && (
        <div className="p-3 rounded-[14px] border border-[var(--ac-danger)]/50 bg-[var(--ac-danger-soft)] text-xs text-[var(--ac-danger)] flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-start gap-2 min-w-0">
            <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
            <span>{scanError}</span>
          </div>
          <button
            type="button"
            onClick={handleDirectoryPicker}
            className="px-3 py-1.5 rounded-[10px] bg-[var(--ac-danger)] text-white font-semibold text-[11px] shrink-0 ac-focus"
          >
            Reintentar escaneo
          </button>
        </div>
      )}

      <p className="text-[11px] text-[var(--ac-ink-muted)] leading-relaxed px-3 py-2 rounded-[12px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)]">
        Honestidad técnica: este módulo separa cachés accesibles, temporales, descargas, repetidos, APK y registros. No limpia caché privada de otras apps si Android la restringe ni promete liberar RAM desde aquí.
      </p>

      <div className="flex flex-wrap gap-1 p-1 ac-surface-muted w-fit">
        {([
          { id: 'limpiar', label: isBeginner ? 'Cachés y temporales' : 'Basura y seguridad' },
          { id: 'restos', label: 'Restos de apps quitadas' },
          { id: 'grandes', label: 'Archivos grandes' },
          { id: 'repetidos', label: isBeginner ? 'Archivos repetidos' : 'Duplicados SHA-256' },
          { id: 'via', label: isBeginner ? 'Permisos de limpieza' : 'Puente unificado' },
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
          <p className="text-sm font-medium">
            {permissionState === 'scanned'
              ? 'No se encontraron archivos en esa selección (0 resultados reales)'
              : 'No inventamos archivos ni restos falsos'}
          </p>
          <p className="text-xs text-[var(--ac-ink-muted)]">
            {subTab === 'restos'
              ? 'En la app Android analizamos carpetas huérfanas de apps desinstaladas antes de proponer limpieza (explicando si el fabricante bloquea Android/data). Aquí puedes elegir una carpeta real para probar el detector.'
              : isBeginner
                ? 'Pulsa «Analizar carpeta» o «Elegir archivos» para revisar archivos repetidos, pesados o temporales sin subir nada a internet.'
                : 'En navegador analiza carpetas reales mediante File System Access / webkitdirectory y hash SHA-256 local. En Android explora StorageStatsManager, SAF y cachés app-specific reales.'}
          </p>
        </div>
      )}

      {subTab === 'limpiar' && files.length > 0 && (
        <div className="space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
            <span className="text-[var(--ac-ink-muted)]">
              Seguros: <strong className="text-[var(--ac-ok)]">{safeCleanCandidates.length}</strong> · Seleccionados:{' '}
              <strong className="text-[var(--ac-accent)]">
                {selectedIds.length} ({formatBytesHuman(selectedBytes)})
              </strong>
            </span>
            <div className="flex flex-wrap items-center gap-2">
              <button
                type="button"
                onClick={selectAllSafe}
                className="ac-btn-secondary px-3 py-1.5 text-xs font-medium min-h-[34px] inline-flex items-center gap-1"
              >
                <Sparkles className="w-3.5 h-3.5 text-[var(--ac-ok)]" />
                Seleccionar solo seguros
              </button>
              <button
                type="button"
                disabled={selectedIds.length === 0}
                onClick={() => setConfirmOpen(true)}
                className="ac-btn-primary px-3 py-1.5 text-xs font-semibold min-h-[34px] inline-flex items-center gap-1.5 disabled:opacity-50"
              >
                <Trash2 className="w-3.5 h-3.5" />
                Apartar en papelera
              </button>
            </div>
          </div>

          <div className="flex flex-wrap gap-2 items-center">
            <div className="relative flex-1 min-w-[200px]">
              <Search className="w-3.5 h-3.5 text-[var(--ac-ink-muted)] absolute left-3 top-1/2 -translate-y-1/2" />
              <input
                type="search"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Filtrar por nombre, ruta o tipo…"
                className="w-full pl-8 pr-3 py-1.5 text-xs rounded-[12px] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
              />
            </div>
            <select
              value={sortMode}
              onChange={(e) => setSortMode(e.target.value as SortMode)}
              aria-label="Ordenar archivos"
              className="px-2.5 py-1.5 text-xs rounded-[12px] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
            >
              <option value="size_desc">Más pesados primero</option>
              <option value="date_desc">Más recientes</option>
              <option value="name_asc">Nombre (A–Z)</option>
            </select>
            <div className="px-1">
              <AtlasSwitch
                checked={showFullPaths}
                onChange={setShowFullPaths}
                label="Ruta completa"
              />
            </div>
          </div>

          <div className="flex flex-wrap gap-1.5">
            <button
              type="button"
              onClick={() => setModuleFilter('all')}
              className={`px-2.5 py-1 text-[11px] font-medium rounded-full border ac-focus ${
                moduleFilter === 'all'
                  ? 'bg-[var(--ac-accent)] text-[var(--ac-accent-ink)] border-transparent'
                  : 'border-[var(--ac-border)] bg-[var(--ac-surface)] text-[var(--ac-ink-muted)]'
              }`}
            >
              Todos módulos
            </button>
            {CLEANER_MODULES.map((m) => (
              <button
                key={m.id}
                type="button"
                onClick={() => setModuleFilter(moduleFilter === m.id ? 'all' : m.id)}
                title={m.description}
                className={`px-2.5 py-1 text-[11px] font-medium rounded-full border ac-focus ${
                  moduleFilter === m.id
                    ? 'bg-[var(--ac-accent)] text-[var(--ac-accent-ink)] border-transparent'
                    : 'border-[var(--ac-border)] bg-[var(--ac-surface)] text-[var(--ac-ink-muted)]'
                }`}
              >
                {m.label}
              </button>
            ))}
          </div>

          <div className="space-y-3 max-h-96 overflow-y-auto pr-0.5">
            {Array.from(
              visibleFiles.reduce((map, item) => {
                const list = map.get(item.category) ?? [];
                list.push(item);
                map.set(item.category, list);
                return map;
              }, new Map<string, ScannedFileItem[]>()),
            ).map(([cat, groupList]) => {
              const selectableIds = groupList
                .filter((x) => (x.safetyClass ?? classifyFileSafety(x.name, x.path)) !== 'PERSONAL_PROTECTED')
                .map((x) => x.id);
              const allGroupSelected = selectableIds.length > 0 && selectableIds.every((id) => selectedIds.includes(id));
              const groupBytes = groupList.reduce((acc, x) => acc + x.sizeBytes, 0);
              return (
                <div key={cat} className="rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-surface-2)] overflow-hidden">
                  <div className="px-3 py-2 border-b border-[var(--ac-border)] flex items-center justify-between gap-2 bg-[var(--ac-surface)]">
                    <span className="text-xs font-semibold text-[var(--ac-ink)]">
                      {categoryTitle(cat)} ({groupList.length} · {formatBytesHuman(groupBytes)})
                    </span>
                    {selectableIds.length > 0 ? (
                      <button
                        type="button"
                        onClick={() => {
                          setSelectedIds((prev) =>
                            allGroupSelected
                              ? prev.filter((id) => !selectableIds.includes(id))
                              : Array.from(new Set([...prev, ...selectableIds])),
                          );
                        }}
                        className="text-[11px] font-semibold text-[var(--ac-accent)] hover:underline ac-focus"
                      >
                        {allGroupSelected ? 'Quitar grupo' : 'Elegir grupo'}
                      </button>
                    ) : (
                      <span className="text-[10px] font-semibold text-[var(--ac-danger)]">Bloqueado</span>
                    )}
                  </div>
                  <ul className="divide-y divide-[var(--ac-border)]">
                    {groupList.map((f) => {
                      const safety = f.safetyClass ?? classifyFileSafety(f.name, f.path);
                      const safetyMeta = SAFETY_LABELS[safety];
                      const isProtected = safety === 'PERSONAL_PROTECTED';
                      const shownPath = showFullPaths ? f.path : redactCleanerPath(f.path, isBeginner);
                      return (
                        <li key={f.id} className="px-3 py-2.5 flex items-start justify-between gap-3 text-xs">
                          <label className={`inline-flex items-start gap-2.5 min-w-0 ${isProtected ? 'cursor-not-allowed opacity-85' : 'cursor-pointer'}`}>
                            {isProtected ? (
                              <Lock className="w-4 h-4 text-[var(--ac-danger)] shrink-0 mt-0.5" aria-label="Archivo personal protegido" />
                            ) : (
                              <input
                                type="checkbox"
                                checked={selectedIds.includes(f.id)}
                                onChange={() => toggleSelected(f)}
                                className="h-4 w-4 accent-[var(--ac-accent)] mt-0.5"
                              />
                            )}
                            <div className="min-w-0 space-y-0.5">
                              <div className="flex flex-wrap items-center gap-1.5">
                                <p className="truncate font-medium text-[var(--ac-ink)]">{f.name}</p>
                                <span className="px-1.5 py-0.5 text-[9px] font-mono-tabular rounded bg-[var(--ac-surface)] border border-[var(--ac-border)] text-[var(--ac-ink-muted)]">
                                  {getExtensionBadge(f.name)}
                                </span>
                                {f.originLabel && (
                                  <span className="px-1.5 py-0.5 text-[9px] rounded bg-[var(--ac-accent-soft)] text-[var(--ac-accent)]">
                                    {f.originLabel}
                                  </span>
                                )}
                              </div>
                              <p className={`text-[10px] text-[var(--ac-ink-muted)] ${showFullPaths ? 'break-all' : 'truncate'}`}>
                                {shownPath} · {getAgeLabel(f.lastModifiedMs)}
                              </p>
                              <p className="text-[10px] text-[var(--ac-ink)] leading-snug">
                                Qué es: {describeFileItem(f)}
                              </p>
                              <p className={`text-[10px] leading-snug ${isProtected ? 'text-[var(--ac-danger)]' : 'text-[var(--ac-ink-muted)]'}`}>
                                {getSafetyReason(f, safety)}
                              </p>
                            </div>
                          </label>
                          <div className="flex flex-col items-end gap-1 shrink-0">
                            <span className={`text-[10px] font-semibold px-2 py-0.5 rounded-full ${safetyMeta.badgeClass}`}>
                              {safety === 'PERSONAL_PROTECTED' ? 'No tocar' : safety === 'SAFE_CLEAN' ? 'Seguro' : 'Revisar'}
                            </span>
                            <span className="font-mono-tabular text-[11px] text-[var(--ac-ink-muted)]">
                              {formatBytesHuman(f.sizeBytes)}
                            </span>
                          </div>
                        </li>
                      );
                    })}
                  </ul>
                </div>
              );
            })}
          </div>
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
                    const safeLeftovers = leftovers
                      .filter((l) => (l.safetyClass ?? classifyFileSafety(l.name, l.path)) !== 'PERSONAL_PROTECTED')
                      .map((l) => l.id);
                    setSelectedIds(safeLeftovers);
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
                    <span className="truncate font-medium">{redactCleanerPath(f.path || f.name, isBeginner)}</span>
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
            <span>{isBeginner ? 'Cómo pide permiso en Android (en lenguaje claro)' : 'Puente unificado: StorageManager / SAF / MediaStore / Shizuku'}</span>
          </div>
          <p className="text-[var(--ac-ink-muted)] leading-relaxed">
            {isBeginner
              ? 'En el teléfono Android analiza primero tus carpetas permitidas sin pedir acceso completo. Para revisar restos dentro de Android/data te pedirá elegir la carpeta directamente cuando sea necesario.'
              : 'No se copian marcas ni binarios externos. En Android lee StorageStatsManager, MediaStore, cacheDir/externalCacheDir y usa SAF (ACTION_OPEN_DOCUMENT_TREE) o Shizuku/Dhizuku según restricción OEM (Honor/MagicOS).'}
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
            <div key={b.id} className="p-2.5 rounded-[var(--ac-radius-sm)] bg-[var(--ac-surface-2)] space-y-2 text-xs">
              <div className="flex items-center justify-between gap-2">
                <span className="font-semibold">
                  Lote · {b.items.length} elemento(s) · {formatBytesHuman(b.totalBytes)}
                </span>
                <div className="flex items-center gap-3">
                  <button
                    type="button"
                    onClick={() => handleRestoreBatch(b.id)}
                    className="text-[var(--ac-accent)] font-semibold inline-flex items-center gap-1 hover:underline"
                  >
                    <RotateCcw className="w-3.5 h-3.5" />
                    Restaurar lote
                  </button>
                  <button
                    type="button"
                    onClick={() => setPendingPermDeleteBatch(b.id)}
                    className="text-[var(--ac-danger)] font-semibold hover:underline"
                  >
                    Borrar lote
                  </button>
                </div>
              </div>
              <ul className="space-y-1 pl-1">
                {b.items.slice(0, 6).map((item) => (
                  <li key={item.id} className="flex items-center justify-between gap-2 text-[11px] text-[var(--ac-ink-muted)]">
                    <span className="truncate">{item.name} ({formatBytesHuman(item.sizeBytes)})</span>
                    <div className="flex items-center gap-2.5 shrink-0">
                      <button
                        type="button"
                        onClick={() => handleRestoreItem(b.id, item.id)}
                        className="text-[var(--ac-accent)] hover:underline"
                      >
                        Restaurar
                      </button>
                      <button
                        type="button"
                        onClick={() => setPendingPermDeleteItem({ batchId: b.id, itemId: item.id, name: item.name })}
                        className="text-[var(--ac-danger)] hover:underline"
                      >
                        Borrar
                      </button>
                    </div>
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </div>
      )}

      <ConfirmModal
        open={confirmOpen}
        title="Confirmar limpieza segura"
        description={`Se apartarán ${selectedIds.length} archivo(s) (${formatBytesHuman(selectedBytes)}) en la papelera reversible.`}
        warning="Las fotos, documentos y apps críticas quedan protegidos. Podrás restaurarlos desde la papelera en cualquier momento."
        requireSecondCheck
        secondCheckLabel="Confirmo mover los elementos seleccionados a la papelera reversible."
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

      <ConfirmModal
        open={Boolean(pendingPermDeleteBatch)}
        title="Borrar lote definitivamente — No se puede deshacer"
        description="Este lote se eliminará de forma permanente de la papelera y no podrá restaurarse."
        warning="No se puede deshacer."
        requireSecondCheck
        danger
        secondCheckLabel="Entiendo que NO se puede deshacer y deseo borrar el lote definitivamente."
        confirmLabel="Borrar definitivamente"
        onClose={() => setPendingPermDeleteBatch(null)}
        onConfirm={() => {
          if (pendingPermDeleteBatch) {
            handlePermanentDeleteBatch(pendingPermDeleteBatch);
          }
        }}
      />

      <ConfirmModal
        open={Boolean(pendingPermDeleteItem)}
        title="Borrar elemento definitivamente — No se puede deshacer"
        description={`«${pendingPermDeleteItem?.name ?? ''}» se eliminará de forma permanente de la papelera y no podrá restaurarse.`}
        warning="No se puede deshacer."
        requireSecondCheck
        danger
        secondCheckLabel="Entiendo que NO se puede deshacer y deseo borrarlo definitivamente."
        confirmLabel="Borrar definitivamente"
        onClose={() => setPendingPermDeleteItem(null)}
        onConfirm={() => {
          if (pendingPermDeleteItem) {
            handlePermanentDeleteItem(pendingPermDeleteItem.batchId, pendingPermDeleteItem.itemId, pendingPermDeleteItem.name);
          }
        }}
      />
    </div>
  );
}
