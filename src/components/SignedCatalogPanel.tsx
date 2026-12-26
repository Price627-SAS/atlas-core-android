import React, { useMemo, useState } from 'react';
import {
  ArrowUpRight,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  CloudOff,
  Download,
  Info,
  Search,
  ShieldAlert,
  ShieldCheck,
  Smartphone,
  X,
} from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import {
  INTEGRATED_ANDROID_MODULES,
  IntegratedCatalogModule,
  STORE_MODULES,
} from '../core/defaults';
import {
  fetchOnlineCatalogHonest,
  ManifestVerificationResult,
  PINNED_CATALOG_KEY_ID,
  PINNED_MANIFEST_CATALOG_VERSION,
  PINNED_MANIFEST_SHA256,
  PINNED_MANIFEST_SIGNATURE_DER_B64,
  PINNED_MANIFEST_SIGNATURE_IEEE_B64,
  PINNED_REVOCATION_LIST,
  SIGNED_MODULE_STATE_LABELS,
  SignedCatalogManifest,
  SignedModuleStateKind,
  verifyModuleCanonicalHash,
  verifySignedManifest,
  verifySignedRevocationList,
} from '../core/signedCatalog';
import { AtlasModuleSpec, AtlasRoute, HerramientasCategory, NavSection, RiskLevel, StoreModuleSpec } from '../types/atlas';
import { ConfirmModal } from './ConfirmModal';

interface SignedCatalogPanelProps {
  onNavigate?: (target: NavSection | AtlasRoute) => void;
}

type UnifiedSourceFilter = 'all' | 'integrated' | 'declarative' | 'signed';
type UnifiedStatusFilter = 'all' | 'active' | 'available';

type UnifiedCatalogEntry =
  | {
      source: 'integrated';
      id: string;
      title: string;
      category: string;
      version: string;
      summary: string;
      advancedDetail: string;
      compatibility: string;
      requirement: string;
      risk: RiskLevel;
      revertHint: string;
      isActive: boolean;
      requiresAndroidBridge: boolean;
      integrated: IntegratedCatalogModule;
    }
  | {
      source: 'declarative';
      id: string;
      title: string;
      category: string;
      version: string;
      summary: string;
      advancedDetail: string;
      compatibility: string;
      requirement: string;
      risk: RiskLevel;
      revertHint: string;
      isActive: boolean;
      requiresAndroidBridge: boolean;
      declarative: AtlasModuleSpec;
    }
  | {
      source: 'signed';
      id: string;
      title: string;
      category: string;
      version: string;
      summary: string;
      advancedDetail: string;
      compatibility: string;
      requirement: string;
      risk: RiskLevel;
      revertHint: string;
      isActive: boolean;
      requiresAndroidBridge: boolean;
      signed: StoreModuleSpec;
    };

function buildLocalCatalogManifest(): SignedCatalogManifest {
  return {
    schemaVersion: 1,
    catalogVersion: PINNED_MANIFEST_CATALOG_VERSION,
    publisher: 'Price627-SAS',
    modules: STORE_MODULES.map((m) => ({
      id: m.id,
      version: m.version,
      sha256: m.sha256,
      commands: m.commands,
      snapshotKeys: m.snapshotKeys,
    })),
    signature: {
      algorithm: 'ECDSA-P256-SHA256',
      keyId: PINNED_CATALOG_KEY_ID,
      signatureIeeeB64: PINNED_MANIFEST_SIGNATURE_IEEE_B64,
      signatureDerB64: PINNED_MANIFEST_SIGNATURE_DER_B64,
      manifestSha256: PINNED_MANIFEST_SHA256,
    },
    revocationList: PINNED_REVOCATION_LIST,
  };
}

export function SignedCatalogPanel({ onNavigate }: SignedCatalogPanelProps = {}) {
  const { state, setState, executePsevj, pushToast } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';

  const [verifying, setVerifying] = useState(false);
  const [onlineStatus, setOnlineStatus] = useState<SignedModuleStateKind>('AVAILABLE');
  const [onlineMsg, setOnlineMsg] = useState<string>(
    isBeginner
      ? `Catálogo único con ${INTEGRATED_ANDROID_MODULES.length + state.modules.length + STORE_MODULES.length} herramientas y complementos listos sin descargas externas.`
      : `${INTEGRATED_ANDROID_MODULES.length} módulos integrados + ${state.modules.length} contratos base + ${STORE_MODULES.length} packs firmados ECDSA P-256 en un solo catálogo.`,
  );
  const [manifestResult, setManifestResult] = useState<ManifestVerificationResult | null>(null);
  const [perModuleStatus, setPerModuleStatus] = useState<Record<string, SignedModuleStateKind>>({});
  const [installProgress, setInstallProgress] = useState<{ id: string; pct: number } | null>(null);

  const [searchQuery, setSearchQuery] = useState('');
  const [sourceFilter, setSourceFilter] = useState<UnifiedSourceFilter>('all');
  const [statusFilter, setStatusFilter] = useState<UnifiedStatusFilter>('all');
  const [selectedCategory, setSelectedCategory] = useState<string>('Todos');

  const [detailEntry, setDetailEntry] = useState<UnifiedCatalogEntry | null>(null);
  const [detailTechOpen, setDetailTechOpen] = useState(false);
  const [pendingConfirmEntry, setPendingConfirmEntry] = useState<UnifiedCatalogEntry | null>(null);

  const unifiedEntries = useMemo<UnifiedCatalogEntry[]>(() => {
    const integratedList: UnifiedCatalogEntry[] = INTEGRATED_ANDROID_MODULES.map((intMod) => ({
      source: 'integrated',
      id: intMod.id,
      title: intMod.title,
      category: intMod.category,
      version: intMod.version,
      summary: intMod.plainSummary,
      advancedDetail: `Función nativa integrada en Atlas Core v${intMod.version}. Ruta: ${intMod.routeSection}${intMod.routeSubTab ? `/${intMod.routeSubTab}` : ''}.`,
      compatibility: `Android ${intMod.minApi === 29 ? '10+' : `API ${intMod.minApi}+`} (integrado sin descargas)`,
      requirement: intMod.requirement,
      risk: intMod.risk,
      revertHint: intMod.revertHint,
      isActive: true,
      requiresAndroidBridge: intMod.requirement.toLowerCase().includes('shizuku'),
      integrated: intMod,
    }));

    const declarativeList: UnifiedCatalogEntry[] = state.modules.map((m) => ({
      source: 'declarative',
      id: m.id,
      title: m.title,
      category: m.category,
      version: m.version,
      summary: m.description,
      advancedDetail: `${m.note ? `${m.note} · ` : ''}Térmico: ${m.thermalLevel} · Precondiciones: ${m.preconditions.join(', ') || 'ninguna'}.`,
      compatibility: m.experimental ? 'Experimental / Solo lectura según OEM' : 'Android 10+ (compatible)',
      requirement: m.requiresUid2000 ? 'Shizuku UID 2000 o WSS' : 'Integrado sin UID 2000',
      risk: m.risk,
      revertHint: m.rollbackStrategy,
      isActive: m.enabled,
      requiresAndroidBridge: m.requiresUid2000,
      declarative: m,
    }));

    const signedList: UnifiedCatalogEntry[] = STORE_MODULES.map((s) => ({
      source: 'signed',
      id: s.id,
      title: s.title,
      category: s.category,
      version: s.version,
      summary: isBeginner ? (s.beginnerSummary || s.description) : s.description,
      advancedDetail: s.advancedDetail ?? s.description,
      compatibility: 'Android 10+ · Firma ECDSA P-256',
      requirement: s.requiredBridge || (s.requiresUid2000 ? 'Shizuku UID 2000' : 'Sin permisos elevados'),
      risk: (s.riskLevel as RiskLevel) ?? 'Normal',
      revertHint: s.reversible ? s.rollbackStrategy : 'Requiere revisión manual',
      isActive: (state.installedStoreModuleIds ?? []).includes(s.id),
      requiresAndroidBridge: s.requiresUid2000,
      signed: s,
    }));

    return [...integratedList, ...declarativeList, ...signedList];
  }, [state.modules, state.installedStoreModuleIds, isBeginner]);

  const allCategories = useMemo(() => {
    const set = new Set<string>();
    for (const e of unifiedEntries) set.add(e.category);
    return Array.from(set).sort((a, b) => a.localeCompare(b, 'es'));
  }, [unifiedEntries]);

  const filteredEntries = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return unifiedEntries.filter((entry) => {
      if (sourceFilter !== 'all' && entry.source !== sourceFilter) return false;
      if (statusFilter === 'active' && !entry.isActive) return false;
      if (statusFilter === 'available' && entry.isActive) return false;
      if (selectedCategory !== 'Todos' && entry.category !== selectedCategory) return false;
      if (!q) return true;
      return (
        entry.title.toLowerCase().includes(q) ||
        entry.summary.toLowerCase().includes(q) ||
        entry.category.toLowerCase().includes(q) ||
        entry.requirement.toLowerCase().includes(q) ||
        entry.id.toLowerCase().includes(q)
      );
    });
  }, [unifiedEntries, sourceFilter, statusFilter, selectedCategory, searchQuery]);

  const handleVerifyLocalReal = async (tamper: boolean = false) => {
    setVerifying(true);
    try {
      const manifest = buildLocalCatalogManifest();
      if (tamper && manifest.modules.length > 0) {
        manifest.modules[0] = { ...manifest.modules[0], sha256: '0'.repeat(64) };
      }
      const res = await verifySignedManifest(manifest);
      const revCheck = await verifySignedRevocationList(manifest.revocationList ?? PINNED_REVOCATION_LIST);
      const revokedSet = new Set(revCheck.valid ? (manifest.revocationList?.revokedIds ?? []) : []);
      setManifestResult(res);
      setOnlineStatus(res.valid && revCheck.valid ? res.status : 'REJECTED_SIGNATURE');
      setOnlineMsg(
        !revCheck.valid
          ? 'La lista de complementos revocados no superó la comprobación criptográfica.'
          : isBeginner
            ? res.reasonBeginner
            : `${res.reasonAdvanced} · Revocados comprobados: ${revokedSet.size}.`,
      );

      const nextStatuses: Record<string, SignedModuleStateKind> = {};
      for (const m of manifest.modules) {
        if (!res.valid || !revCheck.valid) {
          nextStatuses[m.id] = 'REJECTED_SIGNATURE';
        } else if (revokedSet.has(m.id)) {
          nextStatuses[m.id] = 'REVOKED_SECURITY';
        } else {
          const hashOk = await verifyModuleCanonicalHash({
            id: m.id,
            version: m.version,
            commands: m.commands ?? [],
            snapshotKeys: m.snapshotKeys ?? [],
            sha256: m.sha256,
          });
          if (!hashOk.valid) {
            nextStatuses[m.id] = 'REJECTED_SIGNATURE';
          } else if ((state.installedStoreModuleIds ?? []).includes(m.id)) {
            nextStatuses[m.id] = 'INSTALLED';
          } else {
            nextStatuses[m.id] = 'VERIFIED';
          }
        }
      }
      setPerModuleStatus(nextStatuses);

      await executePsevj({
        action: tamper
          ? 'Prueba de seguridad: complemento alterado bloqueado'
          : res.valid
            ? `Comprobación real de ${manifest.modules.length} complementos firmados (OK)`
            : 'Comprobación real de complementos firmados (rechazada)',
        moduleId: 'atlas.signed_catalog',
        command: tamper ? 'crypto.subtle.verify(tampered_manifest)' : 'crypto.subtle.verify(ecdsa_p256_manifest)',
        risk: 'Seguro',
        requiresUid2000: false,
        probeStatus: res.valid && revCheck.valid ? 'VERIFIED_WITH_PROBE' : 'PROBE_FAILED',
        apply: (s) => s,
      });

      pushToast(isBeginner ? res.reasonBeginner : res.reasonAdvanced, res.valid && revCheck.valid ? 'ok' : 'danger');
    } finally {
      setVerifying(false);
    }
  };

  const handleCheckOnline = async () => {
    setVerifying(true);
    try {
      const online = await fetchOnlineCatalogHonest();
      setOnlineStatus(online.status);
      setOnlineMsg(
        online.status === 'OFFLINE'
          ? isBeginner
            ? 'No pudimos conectar con el servidor de complementos. Todo sigue disponible localmente.'
            : online.message
          : online.message,
      );
      pushToast(
        online.status === 'OFFLINE' ? 'Sin conexión con el catálogo remoto.' : online.message,
        online.status === 'OFFLINE' ? 'warn' : online.ok ? 'ok' : 'danger',
      );
    } finally {
      setVerifying(false);
    }
  };

  const performToggleSignedModule = async (pack: StoreModuleSpec, riskConfirmed: boolean) => {
    const status = perModuleStatus[pack.id] ?? 'AVAILABLE';
    if (status === 'REVOKED_SECURITY' || status === 'REJECTED_SIGNATURE') {
      pushToast('Complemento bloqueado por seguridad o revocado.', 'danger');
      return;
    }
    if (status !== 'VERIFIED' && status !== 'INSTALLED') {
      pushToast(
        isBeginner
          ? 'Pulsa primero «Comprobar complementos» para validar la firma antes de activarlo.'
          : 'Activación bloqueada: ejecuta primero la verificación ECDSA P-256 + SHA-256.',
        'warn',
      );
      return;
    }

    const alreadyInstalled = (state.installedStoreModuleIds ?? []).includes(pack.id);
    if (alreadyInstalled) {
      await executePsevj({
        action: `Desactivar complemento: ${pack.title}`,
        moduleId: pack.id,
        command: `atlas catalog disable ${pack.id}`,
        risk: 'Seguro',
        requiresUid2000: false,
        keyPath: `store:${pack.id}`,
        beforeValue: true,
        afterValue: false,
        probeStatus: 'APPLIED_NO_PROBE',
        apply: (s) => ({
          ...s,
          installedStoreModuleIds: (s.installedStoreModuleIds ?? []).filter((x) => x !== pack.id),
        }),
      });
      setPerModuleStatus((prev) => ({ ...prev, [pack.id]: 'VERIFIED' }));
      pushToast(`«${pack.title}» desactivado.`, 'info');
      return;
    }

    setInstallProgress({ id: pack.id, pct: 35 });
    await new Promise((r) => setTimeout(r, 120));
    setInstallProgress({ id: pack.id, pct: 100 });

    const prevList = state.installedStoreModuleIds ?? [];
    try {
      await executePsevj({
        action: `Activar complemento comprobado: ${pack.title}`,
        moduleId: pack.id,
        command: pack.commands[0] ?? `atlas catalog install ${pack.id}`,
        risk: ((pack.riskLevel as RiskLevel | undefined) ?? 'Normal'),
        requiresUid2000: pack.requiresUid2000,
        riskOverrideConfirmed: riskConfirmed,
        keyPath: `store:${pack.id}`,
        beforeValue: false,
        afterValue: true,
        probeStatus: pack.requiresUid2000 ? 'APPLIED_NO_PROBE' : 'VERIFIED_WITH_PROBE',
        apply: (s) => ({
          ...s,
          installedStoreModuleIds: [...(s.installedStoreModuleIds ?? []), pack.id],
        }),
      });
      setPerModuleStatus((prev) => ({ ...prev, [pack.id]: 'INSTALLED' }));
      pushToast(
        pack.requiresUid2000
          ? `«${pack.title}» guardado (requiere Android + ${pack.requiredBridge} para aplicarse al teléfono).`
          : `«${pack.title}» comprobado y activado.`,
        'ok',
      );
    } catch {
      setState((prev) => ({ ...prev, installedStoreModuleIds: prevList }));
      pushToast('Falló la activación y se revirtió el estado.', 'danger');
    } finally {
      setTimeout(() => setInstallProgress(null), 200);
    }
  };

  const performToggleDeclarative = async (mod: AtlasModuleSpec, next: boolean, riskConfirmed: boolean) => {
    await executePsevj({
      action: `${next ? 'Activar' : 'Desactivar'} módulo ${mod.title}`,
      moduleId: mod.id,
      command: `atlas module toggle ${mod.id} ${next ? 'on' : 'off'}`,
      risk: mod.risk,
      requiresUid2000: mod.requiresUid2000,
      riskOverrideConfirmed: riskConfirmed,
      keyPath: `module:${mod.id}`,
      beforeValue: mod.enabled,
      afterValue: next,
      apply: (s) => ({
        ...s,
        modules: s.modules.map((m) => (m.id === mod.id ? { ...m, enabled: next } : m)),
      }),
    });
  };

  const handleEntryPrimaryAction = (entry: UnifiedCatalogEntry) => {
    if (entry.source === 'integrated') {
      const target = entry.integrated;
      if (!onNavigate) {
        pushToast(`Abre la sección «${target.routeSection}» para usar ${target.title}.`, 'info');
        return;
      }
      if (target.routeSection === 'herramientas' && target.routeSubTab === 'limpiar') {
        onNavigate({ section: 'limpiar', limpiarTab: 'archivos' });
      } else if (target.routeSection === 'herramientas' && target.routeSubTab) {
        onNavigate({ section: 'herramientas', category: target.routeSubTab as HerramientasCategory });
      } else {
        onNavigate(target.routeSection);
      }
      return;
    }

    if (entry.source === 'declarative') {
      const next = !entry.declarative.enabled;
      const risky = next && (entry.risk === 'Avanzado' || entry.risk === 'Experto' || entry.risk === 'Riesgo');
      if (risky) {
        setPendingConfirmEntry(entry);
        return;
      }
      void performToggleDeclarative(entry.declarative, next, false);
      return;
    }

    const pack = entry.signed;
    const alreadyInstalled = (state.installedStoreModuleIds ?? []).includes(pack.id);
    if (!alreadyInstalled && pack.riskLevel !== 'Seguro') {
      const status = perModuleStatus[pack.id] ?? 'AVAILABLE';
      if (status !== 'VERIFIED' && status !== 'INSTALLED') {
        pushToast(
          isBeginner
            ? 'Pulsa primero «Comprobar complementos» para verificar su seguridad.'
            : 'Verifica el manifiesto ECDSA P-256 antes de activar.',
          'warn',
        );
        return;
      }
      setPendingConfirmEntry(entry);
      return;
    }
    void performToggleSignedModule(pack, false);
  };

  const statusMeta = SIGNED_MODULE_STATE_LABELS[onlineStatus];
  const integratedCount = INTEGRATED_ANDROID_MODULES.length;
  const declarativeCount = state.modules.length;
  const signedCount = STORE_MODULES.length;
  const totalCount = unifiedEntries.length;

  const isEntryRisky = (e: UnifiedCatalogEntry | null) =>
    e ? e.risk === 'Avanzado' || e.risk === 'Experto' || e.risk === 'Riesgo' : false;

  return (
    <div className="ac-card-expressive p-5 space-y-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="font-display text-base font-semibold">
            {isBeginner
              ? `Catálogo único de funciones y complementos (${totalCount})`
              : `Catálogo único integrado (${totalCount}: ${integratedCount} integrados · ${declarativeCount} base · ${signedCount} firmados)`}
          </h2>
          <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
            Todos los módulos viven incluidos en la app, sin descargas externas obligatorias. Cada ficha muestra requisitos, riesgo real y cómo revertir.
          </p>
        </div>
        <span
          className={`text-[11px] font-semibold px-2.5 py-1 rounded-full shrink-0 inline-flex items-center gap-1 ${
            onlineStatus === 'VERIFIED' || onlineStatus === 'INSTALLED'
              ? 'bg-[var(--ac-ok-soft)] text-[var(--ac-ok)]'
              : onlineStatus === 'REJECTED_SIGNATURE' || onlineStatus === 'REVOKED_SECURITY'
                ? 'bg-[var(--ac-danger-soft)] text-[var(--ac-danger)]'
                : onlineStatus === 'OFFLINE'
                  ? 'bg-[var(--ac-warn-soft)] text-[var(--ac-warn)]'
                  : 'bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)]'
          }`}
        >
          {onlineStatus === 'VERIFIED' && <ShieldCheck className="w-3.5 h-3.5" />}
          {onlineStatus === 'REJECTED_SIGNATURE' && <ShieldAlert className="w-3.5 h-3.5" />}
          {onlineStatus === 'OFFLINE' && <CloudOff className="w-3.5 h-3.5" />}
          {isBeginner ? statusMeta.beginner : statusMeta.advanced}
        </span>
      </div>

      <p className="text-xs p-3 rounded-[var(--ac-radius-sm)] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] text-[var(--ac-ink)]">
        {onlineMsg}
      </p>

      {!isBeginner && manifestResult && (
        <div className="text-[11px] font-mono-tabular text-[var(--ac-ink-muted)] break-all px-3 py-2 rounded-[var(--ac-radius-sm)] bg-[var(--ac-surface-2)] border border-[var(--ac-border)]">
          keyId: {PINNED_CATALOG_KEY_ID} · sha256: {manifestResult.computedManifestSha256 || 'N/D'}
        </div>
      )}

      <div className="flex flex-wrap gap-2">
        <button
          type="button"
          disabled={verifying}
          onClick={() => handleVerifyLocalReal(false)}
          className="ac-btn-primary px-3.5 py-2 text-xs font-semibold min-h-[38px] inline-flex items-center gap-1.5 ac-focus"
        >
          <ShieldCheck className="w-3.5 h-3.5" />
          {verifying ? 'Comprobando…' : isBeginner ? `Comprobar ${signedCount} complementos` : 'Verificar firma (WebCrypto)'}
        </button>
        <button
          type="button"
          disabled={verifying}
          onClick={handleCheckOnline}
          className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[38px] inline-flex items-center gap-1.5 ac-focus"
        >
          <Download className="w-3.5 h-3.5" />
          {isBeginner ? 'Comprobar catálogo remoto' : 'Consultar catálogo remoto'}
        </button>
        <button
          type="button"
          disabled={verifying}
          onClick={() => handleVerifyLocalReal(true)}
          className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[38px] text-[var(--ac-warn)] inline-flex items-center gap-1.5 ac-focus"
        >
          <ShieldAlert className="w-3.5 h-3.5" />
          {isBeginner ? 'Probar bloqueo de seguridad' : 'Probar rechazo (firma alterada)'}
        </button>
      </div>

      {/* Unified Source + Status + Category + Search Filters */}
      <div className="space-y-3 pt-1">
        <div className="flex flex-col sm:flex-row gap-2">
          <div className="relative flex-1">
            <Search className="w-4 h-4 text-[var(--ac-ink-muted)] absolute left-3 top-1/2 -translate-y-1/2" />
            <input
              type="search"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder={
                isBeginner
                  ? 'Buscar en todo el catálogo (ej. batería, ancho mínimo, GPU, DNS, cachés)…'
                  : 'Buscar en los 68 módulos por nombre, ID, categoría o requisito…'
              }
              className="w-full pl-9 pr-3 py-2 text-xs rounded-[14px] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
            />
          </div>
          <div className="flex flex-wrap gap-1 p-1 ac-surface-muted w-fit">
            {([
              { id: 'all', label: 'Todos' },
              { id: 'active', label: 'Activos' },
              { id: 'available', label: 'Disponibles' },
            ] as const).map((st) => (
              <button
                key={st.id}
                type="button"
                onClick={() => setStatusFilter(st.id)}
                className={`px-2.5 py-1.5 text-[11px] font-medium rounded-[10px] ac-focus ${
                  statusFilter === st.id ? 'bg-[var(--ac-surface)] shadow-sm text-[var(--ac-ink)]' : 'text-[var(--ac-ink-muted)]'
                }`}
              >
                {st.label}
              </button>
            ))}
          </div>
        </div>

        <div className="flex flex-wrap gap-1.5">
          {([
            { id: 'all', label: `Todos (${totalCount})` },
            { id: 'integrated', label: `Integrados (${integratedCount})` },
            { id: 'declarative', label: `Base (${declarativeCount})` },
            { id: 'signed', label: `Firmados (${signedCount})` },
          ] as const).map((sf) => (
            <button
              key={sf.id}
              type="button"
              onClick={() => setSourceFilter(sf.id)}
              className={`px-3 py-1.5 text-[11px] font-semibold rounded-[10px] border transition-colors ac-focus ${
                sourceFilter === sf.id
                  ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] text-[var(--ac-accent)]'
                  : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)]'
              }`}
            >
              {sf.label}
            </button>
          ))}
        </div>

        <div className="flex flex-wrap gap-1.5">
          {['Todos', ...allCategories].map((cat) => {
            const count =
              cat === 'Todos' ? unifiedEntries.length : unifiedEntries.filter((e) => e.category === cat).length;
            const active = selectedCategory === cat;
            return (
              <button
                key={cat}
                type="button"
                onClick={() => setSelectedCategory(cat)}
                className={`px-2.5 py-1 text-[11px] font-medium rounded-lg border transition-colors ac-focus ${
                  active
                    ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] text-[var(--ac-accent)] font-semibold'
                    : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
                }`}
              >
                {cat} ({count})
              </button>
            );
          })}
        </div>
      </div>

      {filteredEntries.length === 0 ? (
        <div className="p-6 text-center text-xs text-[var(--ac-ink-muted)] rounded-[14px] border border-[var(--ac-border)]">
          No hay módulos que coincidan con tus filtros actuales.
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-3">
          {filteredEntries.map((entry) => {
            const signedState: SignedModuleStateKind =
              entry.source === 'signed'
                ? perModuleStatus[entry.id] ?? (entry.isActive ? 'INSTALLED' : 'AVAILABLE')
                : entry.isActive
                  ? 'INSTALLED'
                  : 'AVAILABLE';
            const blocked = signedState === 'REJECTED_SIGNATURE' || signedState === 'REVOKED_SECURITY';
            const isDownloading = installProgress?.id === entry.id;

            const statusBadge =
              entry.source === 'integrated'
                ? 'Integrado'
                : entry.source === 'declarative'
                  ? entry.isActive
                    ? 'Activo'
                    : entry.declarative.experimental
                      ? 'Solo lectura / Desactivado'
                      : 'Disponible'
                  : isBeginner
                    ? SIGNED_MODULE_STATE_LABELS[signedState].beginner
                    : SIGNED_MODULE_STATE_LABELS[signedState].advanced;

            const sourceLabel =
              entry.source === 'integrated'
                ? 'Integrado'
                : entry.source === 'declarative'
                  ? 'Contrato base'
                  : 'Pack firmado';

            return (
              <div
                key={`${entry.source}:${entry.id}`}
                className="p-4 rounded-[16px] border border-[var(--ac-border)] bg-[var(--ac-surface-2)] flex flex-col justify-between gap-3"
              >
                <div className="space-y-2">
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <span className="text-[10px] font-semibold uppercase tracking-wide text-[var(--ac-accent)]">
                        {entry.category} · {sourceLabel}
                      </span>
                      <h3 className="text-sm font-semibold leading-snug">{entry.title}</h3>
                    </div>
                    <span
                      className={`text-[10px] font-semibold px-2 py-0.5 rounded-lg shrink-0 ${
                        entry.isActive || signedState === 'VERIFIED'
                          ? 'bg-[var(--ac-ok-soft)] text-[var(--ac-ok)]'
                          : blocked
                            ? 'bg-[var(--ac-danger-soft)] text-[var(--ac-danger)]'
                            : 'bg-[var(--ac-surface)] text-[var(--ac-ink-muted)]'
                      }`}
                    >
                      {statusBadge}
                    </span>
                  </div>

                  <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">{entry.summary}</p>

                  <div className="space-y-1 text-[11px] text-[var(--ac-ink-muted)] pt-1">
                    <p>
                      <strong className="text-[var(--ac-ink)]">Compatibilidad:</strong> {entry.compatibility}
                    </p>
                    <p>
                      <strong className="text-[var(--ac-ink)]">Requisito:</strong> {entry.requirement}
                    </p>
                  </div>

                  <div className="flex flex-wrap items-center gap-1.5 text-[10px] pt-0.5">
                    <span
                      className={`px-2 py-0.5 rounded-lg font-medium ${
                        entry.risk === 'Seguro'
                          ? 'bg-[var(--ac-ok-soft)] text-[var(--ac-ok)]'
                          : entry.risk === 'Normal'
                            ? 'bg-[var(--ac-accent-soft)] text-[var(--ac-accent)]'
                            : 'bg-[var(--ac-warn-soft)] text-[var(--ac-warn)]'
                      }`}
                    >
                      Riesgo {entry.risk}
                    </span>
                    {entry.requiresAndroidBridge && (
                      <span className="px-2 py-0.5 rounded-lg bg-[var(--ac-surface)] border border-[var(--ac-border)] text-[var(--ac-ink-muted)] inline-flex items-center gap-1">
                        <Smartphone className="w-3 h-3" />
                        Solo en Android
                      </span>
                    )}
                  </div>
                </div>

                {isDownloading && (
                  <div className="space-y-1">
                    <div className="h-1.5 rounded-full bg-[var(--ac-surface)] overflow-hidden">
                      <div className="h-full bg-[var(--ac-accent)] transition-all" style={{ width: `${installProgress.pct}%` }} />
                    </div>
                    <p className="text-[10px] text-[var(--ac-ink-muted)]">Comprobando e instalando… {installProgress.pct}%</p>
                  </div>
                )}

                <div className="flex items-center gap-2 pt-1">
                  <button
                    type="button"
                    onClick={() => {
                      setDetailEntry(entry);
                      setDetailTechOpen(false);
                    }}
                    className="ac-btn-secondary px-2.5 py-2 text-xs font-medium min-h-[36px] inline-flex items-center gap-1 ac-focus"
                  >
                    <Info className="w-3.5 h-3.5" />
                    Detalle
                  </button>
                  <button
                    type="button"
                    disabled={blocked || isDownloading}
                    onClick={() => handleEntryPrimaryAction(entry)}
                    className={`flex-1 px-3 py-2 text-xs font-medium rounded-[var(--ac-radius-sm)] min-h-[36px] inline-flex items-center justify-center gap-1.5 ac-focus ${
                      blocked
                        ? 'bg-[var(--ac-danger-soft)] text-[var(--ac-danger)] opacity-80 cursor-not-allowed'
                        : entry.source === 'integrated'
                          ? 'ac-btn-primary'
                          : entry.isActive
                            ? 'bg-[var(--ac-ok-soft)] text-[var(--ac-ok)] border border-[var(--ac-ok)]/30'
                            : entry.source === 'signed' && signedState !== 'VERIFIED'
                              ? 'ac-btn-secondary'
                              : 'ac-btn-primary'
                    }`}
                  >
                    {entry.source === 'integrated' ? (
                      <>
                        Abrir función
                        <ArrowUpRight className="w-3.5 h-3.5" />
                      </>
                    ) : blocked ? (
                      <>
                        <ShieldAlert className="w-3.5 h-3.5" />
                        Bloqueado
                      </>
                    ) : entry.isActive ? (
                      <>
                        <CheckCircle2 className="w-3.5 h-3.5" />
                        Activo (desactivar)
                      </>
                    ) : entry.source === 'signed' && signedState !== 'VERIFIED' ? (
                      isBeginner ? 'Comprobar primero' : 'Requiere firma'
                    ) : entry.requiresAndroidBridge ? (
                      'Activar (Android)'
                    ) : (
                      'Activar'
                    )}
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* Detail modal */}
      {detailEntry && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm"
          role="dialog"
          aria-modal="true"
          onClick={() => setDetailEntry(null)}
        >
          <div className="ac-surface w-full max-w-lg p-6 space-y-4 shadow-2xl" onClick={(e) => e.stopPropagation()}>
            <div className="flex items-start justify-between gap-3">
              <div>
                <span className="text-[11px] font-semibold uppercase tracking-wide text-[var(--ac-accent)]">
                  {detailEntry.category} · v{detailEntry.version}
                </span>
                <h3 className="font-display text-lg font-bold mt-0.5">{detailEntry.title}</h3>
              </div>
              <button
                type="button"
                onClick={() => setDetailEntry(null)}
                aria-label="Cerrar detalle"
                className="p-1.5 rounded-lg hover:bg-[var(--ac-surface-2)]"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="p-3.5 rounded-[14px] bg-[var(--ac-surface-2)] space-y-1.5 text-xs">
              <p className="font-semibold text-[var(--ac-ink)]">Qué hace en tu teléfono</p>
              <p className="text-[var(--ac-ink-muted)] leading-relaxed">{detailEntry.summary}</p>
            </div>

            <div className="grid grid-cols-2 gap-2.5 text-xs">
              <div className="p-3 rounded-[12px] bg-[var(--ac-surface-2)]">
                <p className="text-[11px] text-[var(--ac-ink-muted)]">Compatibilidad</p>
                <p className="font-semibold mt-0.5">{detailEntry.compatibility}</p>
              </div>
              <div className="p-3 rounded-[12px] bg-[var(--ac-surface-2)]">
                <p className="text-[11px] text-[var(--ac-ink-muted)]">Permiso / Requisito</p>
                <p className="font-semibold mt-0.5">{detailEntry.requirement}</p>
              </div>
              <div className="p-3 rounded-[12px] bg-[var(--ac-surface-2)] col-span-2">
                <p className="text-[11px] text-[var(--ac-ink-muted)]">Riesgo y cómo revertir</p>
                <p className="font-medium mt-0.5">
                  Riesgo {detailEntry.risk} · {detailEntry.revertHint}
                </p>
              </div>
            </div>

            <div className="border-t border-[var(--ac-border)] pt-3">
              <button
                type="button"
                onClick={() => setDetailTechOpen((v) => !v)}
                className="w-full flex items-center justify-between text-xs font-semibold text-[var(--ac-accent)]"
              >
                <span>Detalle técnico y trazabilidad</span>
                {detailTechOpen ? <ChevronUp className="w-4 h-4" /> : <ChevronDown className="w-4 h-4" />}
              </button>
              {detailTechOpen && (
                <div className="mt-2.5 p-3 rounded-[12px] bg-[var(--ac-bg)] border border-[var(--ac-border)] space-y-2 text-[11px] font-mono-tabular break-all">
                  <p>ID: {detailEntry.id}</p>
                  <p>{detailEntry.advancedDetail}</p>
                  {detailEntry.source === 'signed' && (
                    <>
                      <p className="text-[var(--ac-ink-muted)]">SHA-256: {detailEntry.signed.sha256}</p>
                      <p className="text-[var(--ac-ink-muted)]">
                        Snapshot: {detailEntry.signed.snapshotKeys.join(', ') || 'ninguno'}
                      </p>
                    </>
                  )}
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      <ConfirmModal
        open={Boolean(pendingConfirmEntry)}
        title={pendingConfirmEntry ? `Confirmar módulo: ${pendingConfirmEntry.title}` : 'Confirmar'}
        description={pendingConfirmEntry?.summary ?? ''}
        warning={
          pendingConfirmEntry
            ? `Riesgo: ${pendingConfirmEntry.risk} · Requisito: ${pendingConfirmEntry.requirement}. Cómo revertir: ${pendingConfirmEntry.revertHint}`
            : ''
        }
        requireSecondCheck={isEntryRisky(pendingConfirmEntry)}
        danger={pendingConfirmEntry?.risk === 'Experto' || pendingConfirmEntry?.risk === 'Riesgo'}
        secondCheckLabel="Entiendo el riesgo de este módulo, sus requisitos y cómo revertirlo."
        confirmLabel="Confirmar y activar"
        onClose={() => setPendingConfirmEntry(null)}
        onConfirm={() => {
          const target = pendingConfirmEntry;
          setPendingConfirmEntry(null);
          if (!target) return;
          const risky = isEntryRisky(target);
          if (target.source === 'signed') {
            void performToggleSignedModule(target.signed, risky);
          } else if (target.source === 'declarative') {
            void performToggleDeclarative(target.declarative, !target.declarative.enabled, risky);
          }
        }}
      />
    </div>
  );
}
