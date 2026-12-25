import React, { useState } from 'react';
import { CheckCircle2, CloudOff, Download, ShieldAlert, ShieldCheck } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { STORE_MODULES } from '../core/defaults';
import {
  fetchOnlineCatalogHonest,
  ManifestVerificationResult,
  PINNED_CATALOG_KEY_ID,
  PINNED_MANIFEST_SHA256,
  PINNED_MANIFEST_SIGNATURE_DER_B64,
  PINNED_MANIFEST_SIGNATURE_IEEE_B64,
  SIGNED_MODULE_STATE_LABELS,
  SignedCatalogManifest,
  SignedModuleStateKind,
  verifyModuleCanonicalHash,
  verifySignedManifest,
} from '../core/signedCatalog';

function buildLocalCatalogManifest(): SignedCatalogManifest {
  return {
    schemaVersion: 1,
    catalogVersion: '4.2.2',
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
  };
}

export function SignedCatalogPanel() {
  const { state, setState, executePsevj, pushToast } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';

  const [verifying, setVerifying] = useState(false);
  const [onlineStatus, setOnlineStatus] = useState<SignedModuleStateKind>('AVAILABLE');
  const [onlineMsg, setOnlineMsg] = useState<string>(
    isBeginner
      ? 'Aún no se ha comprobado la lista de complementos en línea.'
      : 'Sin consulta en línea todavía. Pulsa «Verificar catálogo» para comprobar ECDSA P-256 con WebCrypto.',
  );
  const [manifestResult, setManifestResult] = useState<ManifestVerificationResult | null>(null);
  const [perModuleStatus, setPerModuleStatus] = useState<Record<string, SignedModuleStateKind>>({});
  const [installProgress, setInstallProgress] = useState<{ id: string; pct: number } | null>(null);

  const handleVerifyLocalReal = async (tamper: boolean = false) => {
    setVerifying(true);
    try {
      const manifest = buildLocalCatalogManifest();
      if (tamper && manifest.modules.length > 0) {
        manifest.modules[0] = { ...manifest.modules[0], sha256: '0'.repeat(64) };
      }
      const res = await verifySignedManifest(manifest);
      setManifestResult(res);
      setOnlineStatus(res.status);
      setOnlineMsg(isBeginner ? res.reasonBeginner : res.reasonAdvanced);

      const nextStatuses: Record<string, SignedModuleStateKind> = {};
      for (const m of manifest.modules) {
        if (!res.valid) {
          nextStatuses[m.id] = 'REJECTED_SIGNATURE';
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
            ? 'Comprobación real de complementos firmados (OK)'
            : 'Comprobación real de complementos firmados (rechazada)',
        moduleId: 'atlas.signed_catalog',
        command: tamper ? 'crypto.subtle.verify(tampered_manifest)' : 'crypto.subtle.verify(ecdsa_p256_manifest)',
        risk: 'Seguro',
        requiresUid2000: false,
        probeStatus: res.valid ? 'VERIFIED_WITH_PROBE' : 'PROBE_FAILED',
        apply: (s) => s,
      });

      pushToast(
        isBeginner ? res.reasonBeginner : res.reasonAdvanced,
        res.valid ? 'ok' : 'danger',
      );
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

  const handleInstallVerified = async (packId: string, title: string) => {
    const status = perModuleStatus[packId] ?? 'AVAILABLE';
    if (status !== 'VERIFIED' && status !== 'INSTALLED') {
      pushToast(
        isBeginner
          ? 'Primero comprueba la seguridad del complemento antes de instalarlo.'
          : 'Instalación bloqueada: verifica firma ECDSA P-256 y SHA-256 primero.',
        'warn',
      );
      return;
    }

    const alreadyInstalled = (state.installedStoreModuleIds ?? []).includes(packId);
    if (alreadyInstalled) {
      setState((prev) => ({
        ...prev,
        installedStoreModuleIds: (prev.installedStoreModuleIds ?? []).filter((x) => x !== packId),
      }));
      setPerModuleStatus((prev) => ({ ...prev, [packId]: 'VERIFIED' }));
      pushToast(`«${title}» desactivado.`, 'info');
      return;
    }

    setInstallProgress({ id: packId, pct: 25 });
    await new Promise((r) => setTimeout(r, 180));
    setInstallProgress({ id: packId, pct: 65 });
    await new Promise((r) => setTimeout(r, 180));
    setInstallProgress({ id: packId, pct: 100 });

    const prevList = state.installedStoreModuleIds ?? [];
    try {
      await executePsevj({
        action: `Activar complemento comprobado: ${title}`,
        moduleId: packId,
        command: `atlas catalog install --verify-ecdsa ${packId}`,
        risk: 'Normal',
        requiresUid2000: false,
        probeStatus: 'VERIFIED_WITH_PROBE',
        apply: (s) => ({
          ...s,
          installedStoreModuleIds: [...(s.installedStoreModuleIds ?? []), packId],
        }),
      });
      setPerModuleStatus((prev) => ({ ...prev, [packId]: 'INSTALLED' }));
      pushToast(
        isBeginner ? `«${title}» comprobado e instalado.` : `Pack «${title}» instalado tras verificar ECDSA P-256.`,
        'ok',
      );
    } catch {
      setState((prev) => ({ ...prev, installedStoreModuleIds: prevList }));
      pushToast('Falló la instalación y se revirtió el estado.', 'danger');
    } finally {
      setTimeout(() => setInstallProgress(null), 260);
    }
  };

  const statusMeta = SIGNED_MODULE_STATE_LABELS[onlineStatus];

  return (
    <div className="ac-surface p-5 space-y-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="font-display text-base font-semibold">
            {isBeginner ? 'Complementos comprobados antes de instalarse' : 'Catálogo en línea firmado (ECDSA P-256 + SHA-256)'}
          </h2>
          <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
            {isBeginner
              ? 'Cada complemento se revisa automáticamente con una llave de seguridad. Si algo cambió, se bloquea.'
              : `Clave pública fijada (${PINNED_CATALOG_KEY_ID}) · verificación real vía WebCrypto · rechazo automático si la firma o el hash no coinciden.`}
          </p>
        </div>
        <span
          className={`text-[11px] font-semibold px-2.5 py-1 rounded-full shrink-0 inline-flex items-center gap-1 ${
            onlineStatus === 'VERIFIED' || onlineStatus === 'INSTALLED'
              ? 'bg-[var(--ac-ok-soft)] text-[var(--ac-ok)]'
              : onlineStatus === 'REJECTED_SIGNATURE'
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
          {verifying ? 'Comprobando…' : isBeginner ? 'Comprobar complementos' : 'Verificar firma (WebCrypto)'}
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

      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-3">
        {STORE_MODULES.map((pack) => {
          const isInstalled = (state.installedStoreModuleIds ?? []).includes(pack.id);
          const effectiveStatus: SignedModuleStateKind =
            perModuleStatus[pack.id] ?? (isInstalled ? 'INSTALLED' : 'AVAILABLE');
          const meta = SIGNED_MODULE_STATE_LABELS[effectiveStatus];
          const isDownloading = installProgress?.id === pack.id;

          return (
            <div
              key={pack.id}
              className="p-4 rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-surface-2)] flex flex-col justify-between gap-3"
            >
              <div className="space-y-1.5">
                <div className="flex items-start justify-between gap-2">
                  <h3 className="text-sm font-semibold leading-snug">{pack.title}</h3>
                  <span
                    className={`text-[10px] font-semibold px-2 py-0.5 rounded-full shrink-0 ${
                      effectiveStatus === 'INSTALLED' || effectiveStatus === 'VERIFIED'
                        ? 'bg-[var(--ac-ok-soft)] text-[var(--ac-ok)]'
                        : effectiveStatus === 'REJECTED_SIGNATURE'
                          ? 'bg-[var(--ac-danger-soft)] text-[var(--ac-danger)]'
                          : 'bg-[var(--ac-surface)] text-[var(--ac-ink-muted)]'
                    }`}
                  >
                    {isBeginner ? meta.beginner : meta.advanced}
                  </span>
                </div>
                {!isBeginner && (
                  <p className="font-mono-tabular text-[10px] text-[var(--ac-ink-muted)]">
                    v{pack.version} · sha256:{pack.sha256.slice(0, 12)}…
                  </p>
                )}
                <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">{pack.description}</p>
              </div>

              {isDownloading && (
                <div className="space-y-1">
                  <div className="h-1.5 rounded-full bg-[var(--ac-surface)] overflow-hidden">
                    <div
                      className="h-full bg-[var(--ac-accent)] transition-all"
                      style={{ width: `${installProgress.pct}%` }}
                    />
                  </div>
                  <p className="text-[10px] text-[var(--ac-ink-muted)]">Comprobando e instalando… {installProgress.pct}%</p>
                </div>
              )}

              <button
                type="button"
                disabled={effectiveStatus === 'REJECTED_SIGNATURE' || isDownloading}
                onClick={() => handleInstallVerified(pack.id, pack.title)}
                className={`px-3 py-2 text-xs font-medium rounded-[var(--ac-radius-sm)] min-h-[36px] inline-flex items-center justify-center gap-1.5 ac-focus ${
                  effectiveStatus === 'REJECTED_SIGNATURE'
                    ? 'bg-[var(--ac-danger-soft)] text-[var(--ac-danger)] opacity-80 cursor-not-allowed'
                    : isInstalled
                      ? 'bg-[var(--ac-ok-soft)] text-[var(--ac-ok)] border border-[var(--ac-ok)]/30'
                      : effectiveStatus === 'VERIFIED'
                        ? 'ac-btn-primary'
                        : 'ac-btn-secondary'
                }`}
              >
                {effectiveStatus === 'REJECTED_SIGNATURE' ? (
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
                  'Instalar comprobado'
                ) : (
                  isBeginner ? 'Comprobar primero' : 'Requiere verificación'
                )}
              </button>
            </div>
          );
        })}
      </div>
    </div>
  );
}
