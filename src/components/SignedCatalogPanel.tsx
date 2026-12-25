import React, { useMemo, useState } from 'react';
import {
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
import { STORE_MODULES } from '../core/defaults';
import { STORE_CATEGORIES } from '../core/signedCatalogModules';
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
import { RiskLevel, StoreModuleSpec } from '../types/atlas';
import { ConfirmModal } from './ConfirmModal';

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

export function SignedCatalogPanel() {
  const { state, setState, executePsevj, pushToast } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';

  const [verifying, setVerifying] = useState(false);
  const [onlineStatus, setOnlineStatus] = useState<SignedModuleStateKind>('AVAILABLE');
  const [onlineMsg, setOnlineMsg] = useState<string>(
    isBeginner
      ? `Catálogo oficial con ${STORE_MODULES.length} complementos listos para comprobar antes de usarlos.`
      : `${STORE_MODULES.length} módulos firmados en ${STORE_CATEGORIES.length} categorías. Pulsa «Verificar firma» para comprobar ECDSA P-256 + lista de revocados.`,
  );
  const [manifestResult, setManifestResult] = useState<ManifestVerificationResult | null>(null);
  const [perModuleStatus, setPerModuleStatus] = useState<Record<string, SignedModuleStateKind>>({});
  const [installProgress, setInstallProgress] = useState<{ id: string; pct: number } | null>(null);

  const [searchQuery, setSearchQuery] = useState('');
  const [selectedCategory, setSelectedCategory] = useState<string>('Todos');
  const [detailModule, setDetailModule] = useState<StoreModuleSpec | null>(null);
  const [detailTechOpen, setDetailTechOpen] = useState(false);
  const [pendingConfirmMod, setPendingConfirmMod] = useState<StoreModuleSpec | null>(null);

  const filteredModules = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return STORE_MODULES.filter((m) => {
      if (selectedCategory !== 'Todos' && m.category !== selectedCategory) return false;
      if (!q) return true;
      return (
        m.title.toLowerCase().includes(q) ||
        (m.beginnerSummary ?? '').toLowerCase().includes(q) ||
        m.description.toLowerCase().includes(q) ||
        m.category.toLowerCase().includes(q) ||
        m.tags.some((t) => t.toLowerCase().includes(q))
      );
    });
  }, [searchQuery, selectedCategory]);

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
            ? 'No pudimos conectar con el servidor de complementos. Nada se marcó como comprobado.'
            : online.message
          : online.message,
      );
      if (online.status === 'OFFLINE') {
        pushToast(
          isBeginner ? 'Sin conexión con el catálogo en línea.' : 'Catálogo remoto no disponible (OFFLINE).',
          'warn',
        );
      } else {
        pushToast(online.message, online.ok ? 'ok' : 'danger');
      }
    } finally {
      setVerifying(false);
    }
  };

  const performToggleModule = async (pack: StoreModuleSpec) => {
    const status = perModuleStatus[pack.id] ?? 'AVAILABLE';
    if (status === 'REVOKED_SECURITY' || status === 'REJECTED_SIGNATURE') {
      pushToast('Complemento bloqueado por seguridad o revocado.', 'danger');
      return;
    }
    if (status !== 'VERIFIED' && status !== 'INSTALLED') {
      pushToast(
        isBeginner
          ? 'Pulsa primero «Comprobar complementos» arriba para validar la seguridad antes de activar.'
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

  const handleInstallClick = (pack: StoreModuleSpec) => {
    const alreadyInstalled = (state.installedStoreModuleIds ?? []).includes(pack.id);
    if (!alreadyInstalled && pack.riskLevel !== 'Seguro') {
      const status = perModuleStatus[pack.id] ?? 'AVAILABLE';
      if (status !== 'VERIFIED' && status !== 'INSTALLED') {
        pushToast(
          isBeginner
            ? 'Pulsa primero «Comprobar complementos» para verificar su seguridad.'
            : 'Verifica el manifiesto ECDSA P-256 antes de instalar.',
          'warn',
        );
        return;
      }
      setPendingConfirmMod(pack);
      return;
    }
    void performToggleModule(pack);
  };

  const statusMeta = SIGNED_MODULE_STATE_LABELS[onlineStatus];

  return (
    <div className="ac-card-expressive p-5 space-y-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="font-display text-base font-semibold">
            {isBeginner
              ? `Tienda de complementos comprobados (${STORE_MODULES.length})`
              : `Catálogo firmado ECDSA P-256 + SHA-256 (${STORE_MODULES.length} módulos)`}
          </h2>
          <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
            {isBeginner
              ? 'Cada complemento se revisa con firma digital antes de poder activarlo. Los que requieren permisos del teléfono indican «Solo en Android».'
              : `Manifiesto v${PINNED_MANIFEST_CATALOG_VERSION} · Clave fijada ${PINNED_CATALOG_KEY_ID} · Lista de revocados verificada con WebCrypto.`}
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
          {verifying ? 'Comprobando…' : isBeginner ? `Comprobar ${STORE_MODULES.length} complementos` : 'Verificar firma (WebCrypto)'}
        </button>
        <button
          type="button"
          disabled={verifying}
          onClick={handleCheckOnline}
          className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[38px] inline-flex items-center gap-1.5 ac-focus"
        >
          <Download className="w-3.5 h-3.5" />
          {isBeginner ? 'Buscar en línea' : 'Consultar catálogo remoto'}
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

      {/* Search + 11 Category Tabs */}
      <div className="space-y-2.5 pt-1">
        <div className="relative">
          <Search className="w-4 h-4 text-[var(--ac-ink-muted)] absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="search"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder={
              isBeginner
                ? 'Buscar complemento en lenguaje claro (ej. batería, juegos, DNS, pantalla)…'
                : 'Buscar por título, etiqueta, categoría o comando…'
            }
            className="w-full pl-9 pr-3 py-2 text-xs rounded-[14px] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
          />
        </div>

        <div className="flex flex-wrap gap-1.5">
          {['Todos', ...STORE_CATEGORIES].map((cat) => {
            const count =
              cat === 'Todos' ? STORE_MODULES.length : STORE_MODULES.filter((m) => m.category === cat).length;
            const active = selectedCategory === cat;
            return (
              <button
                key={cat}
                type="button"
                onClick={() => setSelectedCategory(cat)}
                className={`px-2.5 py-1.5 text-[11px] font-medium rounded-full border transition-colors ac-focus ${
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

      {filteredModules.length === 0 ? (
        <div className="p-6 text-center text-xs text-[var(--ac-ink-muted)] rounded-[14px] border border-[var(--ac-border)]">
          No hay complementos que coincidan con «{searchQuery}».
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-3">
          {filteredModules.map((pack) => {
            const isInstalled = (state.installedStoreModuleIds ?? []).includes(pack.id);
            const effectiveStatus: SignedModuleStateKind =
              perModuleStatus[pack.id] ?? (isInstalled ? 'INSTALLED' : 'AVAILABLE');
            const meta = SIGNED_MODULE_STATE_LABELS[effectiveStatus];
            const isDownloading = installProgress?.id === pack.id;
            const blocked = effectiveStatus === 'REJECTED_SIGNATURE' || effectiveStatus === 'REVOKED_SECURITY';

            return (
              <div
                key={pack.id}
                className="p-4 rounded-[16px] border border-[var(--ac-border)] bg-[var(--ac-surface-2)] flex flex-col justify-between gap-3"
              >
                <div className="space-y-2">
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <span className="text-[10px] font-semibold uppercase tracking-wide text-[var(--ac-accent)]">
                        {pack.category}
                      </span>
                      <h3 className="text-sm font-semibold leading-snug">{pack.title}</h3>
                    </div>
                    <span
                      className={`text-[10px] font-semibold px-2 py-0.5 rounded-full shrink-0 ${
                        effectiveStatus === 'INSTALLED' || effectiveStatus === 'VERIFIED'
                          ? 'bg-[var(--ac-ok-soft)] text-[var(--ac-ok)]'
                          : blocked
                            ? 'bg-[var(--ac-danger-soft)] text-[var(--ac-danger)]'
                            : 'bg-[var(--ac-surface)] text-[var(--ac-ink-muted)]'
                      }`}
                    >
                      {isBeginner ? meta.beginner : meta.advanced}
                    </span>
                  </div>

                  <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
                    {isBeginner ? pack.beginnerSummary : pack.description}
                  </p>

                  <div className="flex flex-wrap items-center gap-1.5 text-[10px]">
                    <span
                      className={`px-2 py-0.5 rounded-full font-medium ${
                        pack.riskLevel === 'Seguro'
                          ? 'bg-[var(--ac-ok-soft)] text-[var(--ac-ok)]'
                          : pack.riskLevel === 'Normal'
                            ? 'bg-[var(--ac-accent-soft)] text-[var(--ac-accent)]'
                            : 'bg-[var(--ac-warn-soft)] text-[var(--ac-warn)]'
                      }`}
                    >
                      Riesgo {pack.riskLevel}
                    </span>
                    {pack.requiresUid2000 && (
                      <span className="px-2 py-0.5 rounded-full bg-[var(--ac-surface)] border border-[var(--ac-border)] text-[var(--ac-ink-muted)] inline-flex items-center gap-1">
                        <Smartphone className="w-3 h-3" />
                        Solo en Android
                      </span>
                    )}
                    {!isBeginner && (
                      <span className="font-mono-tabular text-[var(--ac-ink-muted)]">
                        sha256:{pack.sha256.slice(0, 8)}…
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
                      setDetailModule(pack);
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
                    onClick={() => handleInstallClick(pack)}
                    className={`flex-1 px-3 py-2 text-xs font-medium rounded-[var(--ac-radius-sm)] min-h-[36px] inline-flex items-center justify-center gap-1.5 ac-focus ${
                      blocked
                        ? 'bg-[var(--ac-danger-soft)] text-[var(--ac-danger)] opacity-80 cursor-not-allowed'
                        : isInstalled
                          ? 'bg-[var(--ac-ok-soft)] text-[var(--ac-ok)] border border-[var(--ac-ok)]/30'
                          : effectiveStatus === 'VERIFIED'
                            ? 'ac-btn-primary'
                            : 'ac-btn-secondary'
                    }`}
                  >
                    {blocked ? (
                      <>
                        <ShieldAlert className="w-3.5 h-3.5" />
                        Bloqueado
                      </>
                    ) : isInstalled ? (
                      <>
                        <CheckCircle2 className="w-3.5 h-3.5" />
                        Activo (quitar)
                      </>
                    ) : effectiveStatus === 'VERIFIED' ? (
                      pack.requiresUid2000 ? 'Activar (Android)' : 'Activar'
                    ) : isBeginner ? (
                      'Comprobar primero'
                    ) : (
                      'Requiere firma'
                    )}
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* Module detail modal (plain beginner summary + collapsible technical detail) */}
      {detailModule && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm"
          role="dialog"
          aria-modal="true"
          onClick={() => setDetailModule(null)}
        >
          <div className="ac-surface w-full max-w-lg p-6 space-y-4 shadow-2xl" onClick={(e) => e.stopPropagation()}>
            <div className="flex items-start justify-between gap-3">
              <div>
                <span className="text-[11px] font-semibold uppercase tracking-wide text-[var(--ac-accent)]">
                  {detailModule.category} · v{detailModule.version}
                </span>
                <h3 className="font-display text-lg font-bold mt-0.5">{detailModule.title}</h3>
              </div>
              <button
                type="button"
                onClick={() => setDetailModule(null)}
                aria-label="Cerrar detalle"
                className="p-1.5 rounded-lg hover:bg-[var(--ac-surface-2)]"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="p-3.5 rounded-[14px] bg-[var(--ac-surface-2)] space-y-1.5 text-xs">
              <p className="font-semibold text-[var(--ac-ink)]">Qué hace en tu teléfono</p>
              <p className="text-[var(--ac-ink-muted)] leading-relaxed">{detailModule.beginnerSummary}</p>
            </div>

            <div className="grid grid-cols-2 gap-2.5 text-xs">
              <div className="p-3 rounded-[12px] bg-[var(--ac-surface-2)]">
                <p className="text-[11px] text-[var(--ac-ink-muted)]">Nivel de riesgo</p>
                <p className="font-semibold mt-0.5">{detailModule.riskLevel}</p>
              </div>
              <div className="p-3 rounded-[12px] bg-[var(--ac-surface-2)]">
                <p className="text-[11px] text-[var(--ac-ink-muted)]">Vía requerida</p>
                <p className="font-semibold mt-0.5">{detailModule.requiredBridge}</p>
              </div>
              <div className="p-3 rounded-[12px] bg-[var(--ac-surface-2)] col-span-2">
                <p className="text-[11px] text-[var(--ac-ink-muted)]">Reversibilidad y copia previa</p>
                <p className="font-medium mt-0.5">
                  {detailModule.reversible ? `Sí reversible · ${detailModule.rollbackStrategy}` : 'Requiere revisión manual'}
                </p>
              </div>
            </div>

            <div className="border-t border-[var(--ac-border)] pt-3">
              <button
                type="button"
                onClick={() => setDetailTechOpen((v) => !v)}
                className="w-full flex items-center justify-between text-xs font-semibold text-[var(--ac-accent)]"
              >
                <span>Detalle técnico avanzado y firma SHA-256</span>
                {detailTechOpen ? <ChevronUp className="w-4 h-4" /> : <ChevronDown className="w-4 h-4" />}
              </button>
              {detailTechOpen && (
                <div className="mt-2.5 p-3 rounded-[12px] bg-[var(--ac-bg)] border border-[var(--ac-border)] space-y-2 text-[11px] font-mono-tabular break-all">
                  <p>{detailModule.advancedDetail}</p>
                  <p className="text-[var(--ac-ink-muted)]">SHA-256: {detailModule.sha256}</p>
                  <p className="text-[var(--ac-ink-muted)]">Snapshot: {detailModule.snapshotKeys.join(', ') || 'ninguno'}</p>
                  {detailModule.commands.length > 0 && (
                    <pre className="text-[10px] text-[var(--ac-ink)] whitespace-pre-wrap">
                      {detailModule.commands.join('\n')}
                    </pre>
                  )}
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      <ConfirmModal
        open={Boolean(pendingConfirmMod)}
        title={pendingConfirmMod ? `Confirmar complemento: ${pendingConfirmMod.title}` : 'Confirmar'}
        description={pendingConfirmMod?.beginnerSummary ?? ''}
        warning={
          pendingConfirmMod
            ? `Riesgo: ${pendingConfirmMod.riskLevel} · Vía: ${pendingConfirmMod.requiredBridge}. Se guarda copia previa para revertir.`
            : ''
        }
        confirmLabel="Confirmar y activar"
        onClose={() => setPendingConfirmMod(null)}
        onConfirm={() => {
          const target = pendingConfirmMod;
          setPendingConfirmMod(null);
          if (target) void performToggleModule(target);
        }}
      />
    </div>
  );
}
