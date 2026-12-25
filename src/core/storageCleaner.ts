/**
 * Atlas Core — Módulo K: Equivalentes propios de limpieza segura, archivos grandes y duplicados.
 * Sin copiar marcas ni fingir permisos. Nada se borra sin confirmación explícita del usuario.
 */

export interface ScannedFileItem {
  id: string;
  name: string;
  path: string;
  sizeBytes: number;
  lastModifiedMs: number;
  category: 'cache' | 'temp' | 'large' | 'duplicate' | 'leftover' | 'other';
  hashHex?: string;
}

export interface DuplicateGroup {
  key: string;
  sizeBytes: number;
  files: ScannedFileItem[];
  reclaimableBytes: number;
}

export interface CleanerTrashBatch {
  id: string;
  createdAtMs: number;
  items: ScannedFileItem[];
  totalBytes: number;
  restored: boolean;
}

export const LARGE_FILE_DEFAULT_THRESHOLD_BYTES = 10 * 1024 * 1024; // 10 MB

export function formatBytesHuman(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes <= 0) return '0 B';
  if (bytes < 1024) return `${Math.round(bytes)} B`;
  const kb = bytes / 1024;
  if (kb < 1024) return `${kb.toFixed(1)} KB`;
  const mb = kb / 1024;
  if (mb < 1024) return `${mb.toFixed(1)} MB`;
  return `${(mb / 1024).toFixed(2)} GB`;
}

export function classifyFileCategory(
  name: string,
  sizeBytes: number,
  largeThresholdBytes: number = LARGE_FILE_DEFAULT_THRESHOLD_BYTES,
  path: string = '',
): ScannedFileItem['category'] {
  const lower = name.toLowerCase();
  const pathLower = path.toLowerCase();
  if (
    lower.endsWith('.apk') ||
    lower.endsWith('.obb') ||
    pathLower.includes('android/data/') ||
    pathLower.includes('android/obb/') ||
    lower.includes('uninstalled') ||
    lower.includes('residual') ||
    lower.includes('leftover')
  ) {
    return 'leftover';
  }
  if (lower.endsWith('.tmp') || lower.endsWith('.temp') || lower.endsWith('.bak') || lower.endsWith('.log')) {
    return 'temp';
  }
  if (lower.includes('cache') || lower.endsWith('.cache') || lower.endsWith('.exo')) {
    return 'cache';
  }
  if (sizeBytes >= largeThresholdBytes) {
    return 'large';
  }
  return 'other';
}

export function detectRemovedAppLeftovers(
  files: ScannedFileItem[],
  installedPackages: string[] = [],
): ScannedFileItem[] {
  const installed = new Set(installedPackages.map((p) => p.toLowerCase()));
  return files.filter((f) => {
    if (f.category === 'leftover') return true;
    const match = /\b([a-z][a-z0-9_]*(\.[a-z0-9_]+){2,})\b/i.exec(`${f.path} ${f.name}`);
    if (!match) return false;
    return !installed.has(match[1].toLowerCase());
  });
}

export function findLargeFiles(
  files: ScannedFileItem[],
  minBytes: number = LARGE_FILE_DEFAULT_THRESHOLD_BYTES,
): ScannedFileItem[] {
  return [...files]
    .filter((f) => f.sizeBytes >= minBytes)
    .sort((a, b) => b.sizeBytes - a.sizeBytes);
}

export function groupDuplicateFiles(files: ScannedFileItem[]): DuplicateGroup[] {
  const byKey = new Map<string, ScannedFileItem[]>();
  for (const f of files) {
    const key = f.hashHex ? `${f.sizeBytes}:${f.hashHex}` : `${f.sizeBytes}:${f.name.toLowerCase()}`;
    const list = byKey.get(key) ?? [];
    list.push(f);
    byKey.set(key, list);
  }
  const groups: DuplicateGroup[] = [];
  for (const [key, list] of byKey.entries()) {
    if (list.length > 1) {
      const sizeBytes = list[0].sizeBytes;
      groups.push({
        key,
        sizeBytes,
        files: list,
        reclaimableBytes: sizeBytes * (list.length - 1),
      });
    }
  }
  return groups.sort((a, b) => b.reclaimableBytes - a.reclaimableBytes);
}

/**
 * Pure confirmation-gated cleanup: strictly refuses to delete anything when confirmed !== true.
 */
export function executeConfirmedCleanup(
  files: ScannedFileItem[],
  selectedIds: string[],
  confirmed: boolean,
  nowMs: number = Date.now(),
): {
  deleted: ScannedFileItem[];
  remaining: ScannedFileItem[];
  trashBatch: CleanerTrashBatch | null;
  blockedReason: string | null;
} {
  if (!confirmed) {
    return {
      deleted: [],
      remaining: files,
      trashBatch: null,
      blockedReason: 'Confirmación requerida: no se eliminó ningún archivo.',
    };
  }
  const sel = new Set(selectedIds);
  if (sel.size === 0) {
    return {
      deleted: [],
      remaining: files,
      trashBatch: null,
      blockedReason: 'No seleccionaste ningún archivo para limpiar.',
    };
  }
  const deleted = files.filter((f) => sel.has(f.id));
  const remaining = files.filter((f) => !sel.has(f.id));
  const totalBytes = deleted.reduce((acc, f) => acc + f.sizeBytes, 0);
  const trashBatch: CleanerTrashBatch = {
    id: `trash_${nowMs}`,
    createdAtMs: nowMs,
    items: deleted,
    totalBytes,
    restored: false,
  };
  return { deleted, remaining, trashBatch, blockedReason: null };
}

export function restoreTrashBatch(
  currentFiles: ScannedFileItem[],
  batch: CleanerTrashBatch,
): { restoredFiles: ScannedFileItem[]; updatedBatch: CleanerTrashBatch } {
  const existingIds = new Set(currentFiles.map((f) => f.id));
  const toRestore = batch.items.filter((i) => !existingIds.has(i.id));
  return {
    restoredFiles: [...toRestore, ...currentFiles],
    updatedBatch: { ...batch, restored: true },
  };
}

/**
 * Irreversible permanent purge: requires explicit confirmed === true AND irreversibleAck === true.
 */
export function emptyTrashForever(
  batches: CleanerTrashBatch[],
  confirmed: boolean,
  irreversibleAck: boolean,
): { remainingBatches: CleanerTrashBatch[]; purgedItems: number; purgedBytes: number; blockedReason: string | null } {
  if (!confirmed || !irreversibleAck) {
    return {
      remainingBatches: batches,
      purgedItems: 0,
      purgedBytes: 0,
      blockedReason: 'No se vació la papelera: se requiere doble confirmación explícita porque no se puede deshacer.',
    };
  }
  const active = batches.filter((b) => !b.restored);
  const purgedItems = active.reduce((acc, b) => acc + b.items.length, 0);
  const purgedBytes = active.reduce((acc, b) => acc + b.totalBytes, 0);
  return {
    remainingBatches: batches.filter((b) => b.restored),
    purgedItems,
    purgedBytes,
    blockedReason: null,
  };
}
