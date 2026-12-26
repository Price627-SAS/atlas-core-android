import React, { useState } from 'react';
import { ExternalLink, Shield, Smartphone, Wrench } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { getOemGuide, OEM_GUIDES, OemId } from '../core/oemGuides';
import {
  DHIZUKU_GUIDE_STEPS,
  explainActivePrivilegeBridge,
  getWebDhizukuStatus,
} from '../core/dhizukuStatus';

export function OemAndDhizukuPanel() {
  const { state, pushToast } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';
  const [selectedOem, setSelectedOem] = useState<OemId>('honor');
  const oemGuide = getOemGuide(selectedOem);
  const dhizuku = getWebDhizukuStatus();

  return (
    <div className="space-y-6">
      {/* Módulo H — Dhizuku vs Shizuku (honesto: web nunca finge conectado) */}
      <div className="ac-card-expressive p-6 space-y-4">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-[14px] bg-[var(--ac-accent-soft)] flex items-center justify-center shrink-0">
              <Shield className="w-5 h-5 text-[var(--ac-accent)]" />
            </div>
            <div>
              <h2 className="font-display text-lg font-semibold">
                {isBeginner ? 'Asistentes de permisos (Shizuku y Dhizuku)' : 'Vías privilegiadas: Shizuku vs Dhizuku'}
              </h2>
              <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5 leading-snug">
                {explainActivePrivilegeBridge(false, false, isBeginner)}
              </p>
            </div>
          </div>

          <span className="px-3 py-1 rounded-full text-[11px] font-semibold border border-[var(--ac-border-strong)] text-[var(--ac-ink-muted)] bg-[var(--ac-surface-2)] shrink-0">
            {isBeginner ? dhizuku.labelBeginner : dhizuku.labelAdvanced}
          </span>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div className="p-4 rounded-[16px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] flex flex-col justify-between gap-3">
            <div className="space-y-2">
              <div className="flex items-center justify-between gap-2">
                <p className="font-display text-sm font-semibold">Shizuku (Necesario UID 2000)</p>
                <span className="text-[11px] text-[var(--ac-ink-muted)]">Solo en Android</span>
              </div>
              <p className="text-xs text-[var(--ac-ink-muted)] leading-snug">
                {isBeginner
                  ? 'Necesario para cambiar animaciones, frecuencia Hz, DNS, Game Intervention, fstrim y ancho mínimo sin root.'
                  : 'Requerido para ejecutar Allowlist UID 2000 vía Binder API 13.x + UserService AIDL.'}
              </p>
              <ol className="list-decimal list-inside space-y-0.5 text-[11px] text-[var(--ac-ink-muted)]">
                <li>Instálalo desde Google Play o GitHub Releases oficial.</li>
                <li>Actívalo con «Depuración inalámbrica» (Android 11+) o ADB por USB.</li>
                <li>Abre Shizuku → Aplicaciones autorizadas → Activa Atlas Core.</li>
              </ol>
            </div>
            <div className="flex flex-wrap gap-3 pt-1">
              <a
                href="https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api"
                target="_blank"
                rel="noreferrer"
                className="inline-flex items-center gap-1.5 text-xs font-semibold text-[var(--ac-accent)] hover:underline"
              >
                Google Play oficial
                <ExternalLink className="w-3.5 h-3.5" />
              </a>
              <a
                href="https://github.com/RikkaApps/Shizuku/releases"
                target="_blank"
                rel="noreferrer"
                className="inline-flex items-center gap-1.5 text-xs font-semibold text-[var(--ac-accent)] hover:underline"
              >
                GitHub Releases oficial
                <ExternalLink className="w-3.5 h-3.5" />
              </a>
            </div>
          </div>

          <div className="p-4 rounded-[16px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] flex flex-col justify-between gap-3">
            <div className="space-y-2">
              <div className="flex items-center justify-between gap-2">
                <p className="font-display text-sm font-semibold">Dhizuku (Opcional DeviceOwner)</p>
                <span className="text-[11px] font-semibold text-[var(--ac-warn)]">Solo en Android</span>
              </div>
              <p className="text-xs text-[var(--ac-ink-muted)] leading-snug">{dhizuku.detail}</p>
            </div>
            <a
              href="https://github.com/iamr0s/Dhizuku/releases"
              target="_blank"
              rel="noreferrer"
              className="inline-flex items-center gap-1.5 text-xs font-semibold text-[var(--ac-accent)] hover:underline"
            >
              GitHub Releases oficial de Dhizuku
              <ExternalLink className="w-3.5 h-3.5" />
            </a>
          </div>
        </div>

        <div className="p-4 rounded-[16px] bg-[var(--ac-surface-2)]/70 border border-[var(--ac-border)] space-y-2">
          <p className="text-xs font-semibold text-[var(--ac-ink)]">Guía de instalación y activación de Dhizuku (Android)</p>
          <ol className="list-decimal list-inside space-y-1 text-xs text-[var(--ac-ink-muted)] leading-relaxed">
            {DHIZUKU_GUIDE_STEPS.map((step, idx) => (
              <li key={idx}>{step}</li>
            ))}
          </ol>
        </div>
      </div>

      {/* Módulo G — Guías OEM accionables */}
      <div className="ac-card-expressive p-6 space-y-4">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-[14px] bg-[var(--ac-ok-soft)] flex items-center justify-center shrink-0">
              <Smartphone className="w-5 h-5 text-[var(--ac-ok)]" />
            </div>
            <div>
              <h2 className="font-display text-lg font-semibold">Permisos según tu marca de teléfono</h2>
              <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5 leading-snug">
                En el navegador no podemos leer tu marca real ni abrir ajustes del teléfono. Elige una guía para ver los pasos exactos:
              </p>
            </div>
          </div>
        </div>

        <div className="flex flex-wrap gap-1.5 p-1 ac-surface-muted w-fit">
          {OEM_GUIDES.map((g) => (
            <button
              key={g.id}
              type="button"
              onClick={() => setSelectedOem(g.id)}
              className={`px-3 py-1.5 text-xs font-semibold rounded-[10px] min-h-[36px] ac-focus ${
                selectedOem === g.id
                  ? 'bg-[var(--ac-accent)] text-[var(--ac-accent-ink)]'
                  : 'text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
              }`}
            >
              {g.vendor}
            </button>
          ))}
        </div>

        <p className="text-xs text-[var(--ac-ink-muted)] leading-snug">{oemGuide.beginnerSummary}</p>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-3.5">
          {oemGuide.guides.map((perm) => (
            <div
              key={perm.id}
              className="p-4 rounded-[16px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] flex flex-col justify-between gap-3"
            >
              <div className="space-y-1.5">
                <div className="flex items-start justify-between gap-2">
                  <h3 className="font-display text-sm font-semibold text-[var(--ac-ink)]">
                    {isBeginner ? perm.titleBeginner : perm.titleAdvanced}
                  </h3>
                  <span className="text-[10px] font-medium px-2 py-0.5 rounded-full border border-[var(--ac-border)] text-[var(--ac-ink-muted)] shrink-0">
                    {perm.id === 'autostart'
                      ? isBeginner
                        ? 'No verificable'
                        : 'UNKNOWN (API OEM)'
                      : 'Solo APK'}
                  </span>
                </div>
                <p className="text-xs text-[var(--ac-ink-muted)] leading-snug">{perm.plainReason}</p>
                <ol className="list-decimal list-inside space-y-0.5 text-[11px] text-[var(--ac-ink)] pt-1">
                  {perm.steps.map((st, idx) => (
                    <li key={idx}>{st}</li>
                  ))}
                </ol>
                <p className="text-[11px] text-[var(--ac-ink-muted)] pt-1">
                  Alternativa manual: {perm.manualFallback}
                </p>
                {!isBeginner && (
                  <p className="text-[10px] font-mono-tabular text-[var(--ac-accent)] pt-1 break-all">
                    {perm.techHint}
                  </p>
                )}
              </div>

              <button
                type="button"
                onClick={() =>
                  pushToast(
                    'En el navegador no es posible abrir los ajustes de Android. Usa este botón en la app APK.',
                    'info',
                  )
                }
                className="ac-btn-secondary px-3 py-2 text-xs font-semibold min-h-[38px] inline-flex items-center justify-center gap-1.5 ac-focus"
              >
                <Wrench className="w-3.5 h-3.5" />
                <span>Abrir ajuste en Android</span>
              </button>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
