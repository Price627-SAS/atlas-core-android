/**
 * Atlas Core — Módulo K: Equivalentes propios de limpieza segura, archivos grandes y duplicados.
 * Sin copiar marcas ni fingir permisos. Nada se borra sin confirmación explícita del usuario.
 */

import { StorageSafetyClass } from '../types/atlas';

export interface ScannedFileItem {
  id: string;
  name: string;
  path: string;
  sizeBytes: number;
  lastModifiedMs: number;
  category: 'cache' | 'temp' | 'large' | 'duplicate' | 'leftover' | 'thumbnail' | 'apk' | 'other';
  safetyClass?: StorageSafetyClass;
  originLabel?: string;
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

export function classifyFileSafety(name: string, path: string = ''): StorageSafetyClass {
  const lower = name.toLowerCase();
  const pathLower = path.toLowerCase().replace(/\\/g, '/');

  // Nunca permitir selección automática sobre fotos, videos personales, documentos ni mensajería/bancos
  const personalExt =
    /\.(jpg|jpeg|png|heic|heif|webp|raw|dng|mp4|mov|mkv|avi|pdf|doc|docx|xls|xlsx|ppt|pptx|txt|md|odt|kdbx|p12|pfx|key)$/i;
  const protectedFolders = [
    '/dcim',
    'dcim/',
    '/camera',
    'camera/',
    '/pictures',
    'pictures/',
    '/movies',
    '/documents',
    'documents/',
    'whatsapp',
    'telegram',
    'signal',
    'banco',
    'bank',
    'bbva',
    'santander',
    'banorte',
    'nubank',
    'hsbc',
    'paypal',
    'mercadopago',
  ];

  const isInCacheSubdir = pathLower.includes('/cache') || pathLower.includes('cache/') || pathLower.includes('.thumbs') || pathLower.includes('thumbnails');
  if (!isInCacheSubdir && (personalExt.test(lower) || protectedFolders.some((f) => pathLower.includes(f)))) {
    return 'PERSONAL_PROTECTED';
  }

  if (
    lower.endsWith('.tmp') ||
    lower.endsWith('.temp') ||
    lower.endsWith('.bak') ||
    lower.endsWith('.log') ||
    lower.endsWith('.exo') ||
    lower.endsWith('.cache') ||
    pathLower.includes('/cache') ||
    pathLower.includes('cache/') ||
    pathLower.includes('.thumbnails') ||
    lower.includes('thumbnail')
  ) {
    return 'SAFE_CLEAN';
  }

  return 'MANUAL_REVIEW';
}

export function classifyFileCategory(
  name: string,
  sizeBytes: number,
  largeThresholdBytes: number = LARGE_FILE_DEFAULT_THRESHOLD_BYTES,
  path: string = '',
): ScannedFileItem['category'] {
  const lower = name.toLowerCase();
  const pathLower = path.toLowerCase().replace(/\\/g, '/');
  if (lower.endsWith('.apk') || lower.endsWith('.apks') || lower.endsWith('.xapk')) {
    return 'apk';
  }
  if (pathLower.includes('.thumbnails') || lower.includes('thumbcache') || lower.includes('thumbnail')) {
    return 'thumbnail';
  }
  if (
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

export function redactCleanerPath(path: string, isBeginner: boolean): string {
  if (!isBeginner) return path;
  const normalized = path.replace(/\\/g, '/');
  const parts = normalized.split('/').filter(Boolean);
  if (parts.length <= 2) return parts.join('/');
  return `…/${parts.slice(-2).join('/')}`;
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
  // Defensa adicional: jamás limpiar archivos clasificados PERSONAL_PROTECTED en lotes automáticos
  const safeSelectable = files.filter((f) => sel.has(f.id) && (f.safetyClass ?? classifyFileSafety(f.name, f.path)) !== 'PERSONAL_PROTECTED');
  if (safeSelectable.length === 0) {
    return {
      deleted: [],
      remaining: files,
      trashBatch: null,
      blockedReason: 'Los archivos seleccionados son personales o protegidos y no se pueden limpiar automáticamente.',
    };
  }
  const safeIds = new Set(safeSelectable.map((f) => f.id));
  const deleted = safeSelectable;
  const remaining = files.filter((f) => !safeIds.has(f.id));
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

export function restoreSingleTrashItem(
  currentFiles: ScannedFileItem[],
  batch: CleanerTrashBatch,
  itemId: string,
): { restoredFiles: ScannedFileItem[]; updatedBatch: CleanerTrashBatch } {
  const target = batch.items.find((i) => i.id === itemId);
  if (!target) {
    return { restoredFiles: currentFiles, updatedBatch: batch };
  }
  const remainingBatchItems = batch.items.filter((i) => i.id !== itemId);
  const existingIds = new Set(currentFiles.map((f) => f.id));
  const restoredFiles = existingIds.has(target.id) ? currentFiles : [target, ...currentFiles];
  return {
    restoredFiles,
    updatedBatch: {
      ...batch,
      items: remainingBatchItems,
      totalBytes: remainingBatchItems.reduce((acc, i) => acc + i.sizeBytes, 0),
      restored: remainingBatchItems.length === 0,
    },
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

export type CleanerModuleId = 'cadaveres' | 'sistema' | 'apps' | 'duplicados' | 'grandes' | 'restos';

export const CLEANER_MODULES: { id: CleanerModuleId; label: string; description: string }[] = [
  { id: 'cadaveres', label: 'Cadáveres', description: 'Carpetas y restos de apps que ya desinstalaste.' },
  { id: 'sistema', label: 'Sistema', description: 'Miniaturas, temporales y registros regenerables.' },
  { id: 'apps', label: 'Aplicaciones', description: 'Cachés accesibles y temporales de apps.' },
  { id: 'duplicados', label: 'Duplicados', description: 'Copias idénticas verificadas con SHA-256.' },
  { id: 'grandes', label: 'Grandes', description: 'Archivos pesados para revisión manual.' },
  { id: 'restos', label: 'Restos', description: 'Instaladores APK y otros archivos sueltos.' },
];

export function moduleForFileItem(item: ScannedFileItem): CleanerModuleId {
  if (item.category === 'leftover') return 'cadaveres';
  if (item.category === 'thumbnail' || item.category === 'temp') return 'sistema';
  if (item.category === 'cache') return 'apps';
  if (item.category === 'duplicate') return 'duplicados';
  if (item.category === 'large') return 'grandes';
  return 'restos';
}

export function describeFileItem(item: ScannedFileItem): string {
  switch (item.category) {
    case 'leftover':
      return 'Resto residual o carpeta huérfana de una app desinstalada.';
    case 'cache':
      return 'Caché temporal recreable automáticamente.';
    case 'thumbnail':
      return 'Vista previa en miniatura regenerable.';
    case 'temp':
      return 'Archivo temporal o registro antiguo.';
    case 'apk':
      return 'Paquete instalador de aplicación (.apk/.xapk).';
    case 'duplicate':
      return 'Copia idéntica de otro archivo existente.';
    case 'large':
      return 'Archivo pesado para revisión manual.';
    default:
      return 'Archivo general en la carpeta analizada.';
  }
}

export function permanentlyDeleteTrashBatch(
  batches: CleanerTrashBatch[],
  batchId: string,
  confirmed: boolean,
  irreversibleAck: boolean,
): { remainingBatches: CleanerTrashBatch[]; purgedItems: number; purgedBytes: number; blockedReason: string | null } {
  if (!confirmed || !irreversibleAck) {
    return {
      remainingBatches: batches,
      purgedItems: 0,
      purgedBytes: 0,
      blockedReason: 'Se requiere doble confirmación explícita para borrar este lote definitivamente.',
    };
  }
  const target = batches.find((b) => b.id === batchId);
  const purgedItems = target?.items.length ?? 0;
  const purgedBytes = target?.totalBytes ?? 0;
  return {
    remainingBatches: batches.filter((b) => b.id !== batchId),
    purgedItems,
    purgedBytes,
    blockedReason: null,
  };
}

export function permanentlyDeleteTrashItem(
  batches: CleanerTrashBatch[],
  batchId: string,
  itemId: string,
  confirmed: boolean,
  irreversibleAck: boolean,
): { remainingBatches: CleanerTrashBatch[]; purgedBytes: number; blockedReason: string | null } {
  if (!confirmed || !irreversibleAck) {
    return {
      remainingBatches: batches,
      purgedBytes: 0,
      blockedReason: 'Se requiere doble confirmación explícita para borrar este archivo definitivamente.',
    };
  }
  let purgedBytes = 0;
  const next = batches
    .map((b) => {
      if (b.id !== batchId) return b;
      const found = b.items.find((i) => i.id === itemId);
      if (found) purgedBytes = found.sizeBytes;
      const rest = b.items.filter((i) => i.id !== itemId);
      return {
        ...b,
        items: rest,
        totalBytes: rest.reduce((acc, i) => acc + i.sizeBytes, 0),
        restored: rest.length === 0 ? true : b.restored,
      };
    })
    .filter((b) => b.items.length > 0 || b.restored);
  return { remainingBatches: next, purgedBytes, blockedReason: null };
}

