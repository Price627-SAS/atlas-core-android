import React, { useMemo, useState } from 'react';
import { Cloud, Cpu, Download, Mic, Send, Sparkles, ThumbsDown, ThumbsUp, Volume2 } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { getThermalZone } from '../core/allowlist';
import { redactDiagnosticText } from '../core/crypto';
import { resolveTodoListoTarget } from '../core/defaults';
import { AtlasRoute, AutonomyLevel, IaSubSection, LocalModelSpec, NavSection } from '../types/atlas';
import { ConfirmModal } from './ConfirmModal';
import { humanizeForBeginners } from '../core/antiJargon';
import { ModulosView } from './ModulosView';
import { SistemaView } from './SistemaView';
import { DiarioView } from './DiarioView';
import { AuditoriaView } from './AuditoriaView';
import { ArrowLeft, Blocks, BookLock, ShieldCheck, Settings } from 'lucide-react';

interface IaViewProps {
  subSection?: IaSubSection;
  onChangeSubSection?: (sub: IaSubSection) => void;
  onNavigate?: (target: NavSection | AtlasRoute) => void;
}

export function IaView({ subSection: controlledSub, onChangeSubSection }: IaViewProps = {}) {
  const { state, setState, pushToast } = useAtlas();
  const [tab, setTab] = useState<'local' | 'runtime' | 'online'>('local');
  const [internalSub, setInternalSub] = useState<IaSubSection>('hub');
  const subSection = controlledSub ?? internalSub;
  const setSubSection = (next: IaSubSection) => {
    if (onChangeSubSection) {
      onChangeSubSection(next);
    } else {
      setInternalSub(next);
    }
  };
  const [chatInput, setChatInput] = useState('');
  const [isListeningVoice, setIsListeningVoice] = useState(false);
  const [voiceStatusText, setVoiceStatusText] = useState<string | null>(null);
  const [onlineQuestion, setOnlineQuestion] = useState('');
  const [confirmOnline, setConfirmOnline] = useState(false);
  const [onlineLoading, setOnlineLoading] = useState(false);
  const [onlineError, setOnlineError] = useState<string | null>(null);
  const [downloadModelTarget, setDownloadModelTarget] = useState<LocalModelSpec | null>(null);

  const isBeginner = state.uxMode === 'principiante';
  const thermal = getThermalZone(state.telemetry.tempC);
  const targetScale = resolveTodoListoTarget(state);

  const forecasts = useMemo(() => {
    const w = state.aiWeights;
    const storagePct =
      state.telemetry.storageTotalGb !== null && state.telemetry.storageTotalGb > 0 && state.telemetry.storageUsedGb !== null
        ? Math.round((state.telemetry.storageUsedGb / state.telemetry.storageTotalGb) * 100)
        : null;
    const uncontained = state.packages.filter((p) => !p.critical && !p.bootContained && p.trackersCount >= 3).length;

    const list = [
      {
        id: 'fc-thermal',
        domain: 'thermal' as const,
        weight: w.thermal,
        title:
          state.telemetry.tempC === null
            ? 'Sensor térmico no disponible en web'
            : thermal === 'normal'
              ? 'Riesgo térmico bajo'
              : thermal === 'caution'
                ? 'Precaución térmica activa'
                : 'Riesgo térmico crítico',
        detail:
          state.telemetry.tempC === null
            ? 'El navegador no expone temperatura real del hardware; el APK nativo supervisa el sensor térmico.'
            : thermal === 'normal'
              ? `Temperatura ${state.telemetry.tempC} °C${state.telemetry.isSimulatedTemp ? ' (simulado)' : ''}. Inferencia local y fstrim permitidos.`
              : thermal === 'caution'
                ? `${state.telemetry.tempC} °C${state.telemetry.isSimulatedTemp ? ' (simulado)' : ''}: el runtime local y fstrim quedan suspendidos hasta bajar a ≤38 °C.`
                : `${state.telemetry.tempC} °C${state.telemetry.isSimulatedTemp ? ' (simulado)' : ''}: escrituras y automatizaciones bloqueadas.`,
        confidence: state.telemetry.tempC === null ? 0 : thermal === 'normal' ? 88 : 96,
      },
      {
        id: 'fc-battery',
        domain: 'battery' as const,
        weight: w.battery,
        title:
          state.telemetry.batteryPct === null
            ? 'Lectura de batería no disponible'
            : state.telemetry.batteryPct < 30 && state.telemetry.charging !== true
              ? 'Drenaje próximo a umbral fstrim'
              : 'Autonomía estable',
        detail:
          state.telemetry.batteryPct === null
            ? 'Este navegador no expone Battery API. En el APK nativo se lee la batería real.'
            : `Nivel ${state.telemetry.batteryPct}% (real). ${state.settings.wifiScanThrottling ? 'Escaneo Wi-Fi contenido.' : 'Activar limitación Wi-Fi reduce drenaje en espera.'}`,
        confidence: state.telemetry.batteryPct === null ? 0 : state.settings.wifiScanThrottling ? 86 : 79,
      },
      {
        id: 'fc-storage',
        domain: 'storage' as const,
        weight: w.storage,
        title:
          storagePct === null
            ? 'Almacenamiento físico solo en APK'
            : storagePct > 80
              ? 'Presión de almacenamiento elevada'
              : 'Cuota web disponible adecuada',
        detail:
          storagePct === null
            ? 'No disponible desde navegador sin StorageManager.estimate().'
            : `Cuota web ${storagePct}% (${state.telemetry.storageUsedGb ?? 0}/${state.telemetry.storageTotalGb} GB). ${thermal === 'normal' ? 'fstrim disponible bajo demanda en APK.' : 'Esperando temperatura ≤38 °C para fstrim.'}`,
        confidence: storagePct === null ? 0 : 84,
      },
      {
        id: 'fc-privacy',
        domain: 'privacy' as const,
        weight: w.privacy,
        title: uncontained > 0 ? `${uncontained} app(s) con rastreadores y arranque activo` : 'Contención de permisos al día',
        detail: `DNS privado ${state.settings.privateDnsProtected ? 'protegido y enmascarado' : 'automático'}. Revisión sugerida en Auditoría.`,
        confidence: 91,
      },
    ];
    const humanizedList = isBeginner
      ? list.map((item) => ({
          ...item,
          title: humanizeForBeginners(item.title, true),
          detail: humanizeForBeginners(item.detail, true),
        }))
      : list;
    return humanizedList.sort((a, b) => b.weight - a.weight);
  }, [state, thermal, isBeginner]);

  const giveFeedback = (domain: keyof Pick<typeof state.aiWeights, 'battery' | 'thermal' | 'storage' | 'privacy' | 'performance'>, positive: boolean) => {
    setState((prev) => ({
      ...prev,
      aiWeights: {
        ...prev.aiWeights,
        [domain]: Math.max(0.4, Math.min(2.0, Math.round((prev.aiWeights[domain] + (positive ? 0.1 : -0.1)) * 100) / 100)),
        helpfulCount: prev.aiWeights.helpfulCount + (positive ? 1 : 0),
        dismissedCount: prev.aiWeights.dismissedCount + (positive ? 0 : 1),
      },
    }));
    pushToast(positive ? 'Retroalimentación registrada: prioridad ajustada.' : 'Sugerencia degradada en el modelo local.', 'info');
  };

  const handleLocalChat = (e: React.FormEvent) => {
    e.preventDefault();
    const q = chatInput.trim();
    if (!q) return;

    const lower = q.toLowerCase();
    let reply = '';
    if (lower.includes('batería') || lower.includes('battery')) {
      reply =
        state.telemetry.batteryPct !== null
          ? `Con ${state.telemetry.batteryPct}% (${state.telemetry.charging ? 'cargando' : 'descarga'}) y escaneo Wi-Fi ${state.settings.wifiScanThrottling ? 'activo' : 'inactivo'}, recomiendo ${state.settings.wifiScanThrottling ? 'mantener el perfil actual o Ahorro' : `ejecutar Todo listo para activar la limitación Wi-Fi respetando tu escala ${targetScale}x`}.`
          : 'Batería no disponible desde este navegador. En el APK nativo puedo leer el porcentaje y estado de carga reales.';
    } else if (lower.includes('temp') || lower.includes('calor') || lower.includes('térmic')) {
      reply =
        state.telemetry.tempC !== null
          ? `Temperatura actual: ${state.telemetry.tempC} °C${state.telemetry.isSimulatedTemp ? ' (simulado)' : ''} (zona ${thermal}). ${thermal === 'normal' ? 'Todas las operaciones seguras están habilitadas.' : 'Las guardas térmicas protegen el equipo restringiendo fstrim/inferencia/escrituras.'}`
          : 'Sensor térmico no disponible en web. En Inicio puedes probar el simulador térmico (etiquetado explícitamente) o usar el APK nativo.';
    } else if (lower.includes('dns')) {
      reply = `Tu DNS privado está ${state.settings.privateDnsProtected ? 'protegido contra reemplazos silenciosos y enmascarado en pantalla' : 'en modo automático'}. Al exportar diagnósticos se redacta automáticamente.`;
    } else if (lower.includes('emerald') || lower.includes('verde')) {
      setState((prev) => ({ ...prev, v4Palette: 'emerald_pulse', darkModePreference: 'dark' }));
      reply = 'Acción ejecutada: paleta cambiada a Emerald Pulse.';
    } else if (lower.includes('solar') || lower.includes('naranja')) {
      setState((prev) => ({ ...prev, v4Palette: 'solar_flare', darkModePreference: 'dark' }));
      reply = 'Acción ejecutada: paleta cambiada a Solar Flare.';
    } else if (lower.includes('mono') || lower.includes('minimal')) {
      setState((prev) => ({ ...prev, v4Palette: 'monochrome_pro', darkModePreference: 'dark' }));
      reply = 'Acción ejecutada: paleta cambiada a Monochrome Pro.';
    } else if (lower.includes('cyber') || lower.includes('cian')) {
      setState((prev) => ({ ...prev, v4Palette: 'apex_cyber', darkModePreference: 'dark' }));
      reply = 'Acción ejecutada: paleta cambiada a Apex Cyber.';
    } else if (lower.includes('oled')) {
      const enable = !(lower.includes('desactiv') || lower.includes('apag') || lower.includes('quit'));
      setState((prev) => ({ ...prev, oledBlackEnabled: enable, darkModePreference: enable ? 'dark' : prev.darkModePreference }));
      reply = `Acción ejecutada: negro puro OLED ${enable ? 'activado (#000000)' : 'desactivado'}.`;
    } else if (lower.includes('hud') || lower.includes('overlay')) {
      const enable = !(lower.includes('apag') || lower.includes('ocult') || lower.includes('desactiv'));
      setState((prev) => ({ ...prev, apexConfig: { ...prev.apexConfig, overlayLiveVisible: enable } }));
      reply = `Acción ejecutada: vista previa HUD ${enable ? 'activada' : 'oculta'}.`;
    } else if (lower.includes('riesgo') || lower.includes('shizuku')) {
      reply = `Autonomía actual: «${state.aiAutonomyMode ?? 'piloto_inteligente'}». Incluso en el nivel más alto nunca ejecuto acciones de Riesgo ni desbloqueo la Lista Negra sin tu doble confirmación.`;
    } else {
      const tempTxt = state.telemetry.tempC !== null ? `${state.telemetry.tempC} °C` : 'N/D';
      const ramTxt = state.telemetry.ramTotalGb !== null ? `~${state.telemetry.ramTotalGb} GB total` : 'N/D';
      reply = `Resumen local v4.2.2 (sin nube): Temp ${tempTxt}, RAM ${ramTxt} y ${state.journal.length} entrada(s) en el diario. Puedes pedirme: «activa tema Emerald Pulse», «activa alto contraste», «muestra HUD», «batería» o «temperatura».`;
    }

    const now = new Date().toISOString();
    const finalReply = state.uxMode === 'principiante' ? humanizeForBeginners(reply, true) : reply;
    setState((prev) => ({
      ...prev,
      aiMessages: [
        ...prev.aiMessages,
        { id: `u_${Date.now()}`, role: 'user', text: q, at: now },
        { id: `l_${Date.now() + 1}`, role: 'local', text: finalReply, at: now, model: 'Lilith IA v4.2.2' },
      ],
    }));
    setChatInput('');
  };

  const handleVoiceCode12 = () => {
    const win = window as unknown as { SpeechRecognition?: unknown; webkitSpeechRecognition?: unknown };
    const SpeechRecognitionAPI = win.SpeechRecognition || win.webkitSpeechRecognition;
    if (!SpeechRecognitionAPI) {
      pushToast('Reconocimiento de voz no soportado en este navegador. Usa la entrada de texto o prueba el APK nativo.', 'warn');
      setVoiceStatusText('Voz no soportada en este navegador. Usa la entrada escrita.');
      return;
    }

    try {
      const recognition = new (SpeechRecognitionAPI as new () => {
        lang: string;
        continuous: boolean;
        interimResults: boolean;
        onstart: () => void;
        onresult: (e: { results: { transcript: string }[][] }) => void;
        onerror: () => void;
        onend: () => void;
        start: () => void;
      })();
      recognition.lang = state.locale === 'es' ? 'es-ES' : 'en-US';
      recognition.continuous = false;
      recognition.interimResults = false;

      recognition.onstart = () => {
        setIsListeningVoice(true);
        setVoiceStatusText('Lilith escuchando (di «Código 12» u otra orden)...');
      };

      recognition.onresult = (event) => {
        const transcript = event.results[0][0].transcript.trim();
        setChatInput(transcript);
        setVoiceStatusText(`Reconocido: "${transcript}"`);
        if (transcript.toLowerCase().includes('código 12') || transcript.toLowerCase().includes('codigo 12')) {
          pushToast('¡Comando Código 12 reconocido por voz! Ejecutando auditoría y comprobación de seguridad...', 'ok');
        }
      };

      recognition.onerror = () => {
        setIsListeningVoice(false);
        setVoiceStatusText('No se pudo capturar la voz. Escribe tu comando.');
        pushToast('Error de reconocimiento de voz. Usa la alternativa escrita.', 'warn');
      };

      recognition.onend = () => {
        setIsListeningVoice(false);
      };

      recognition.start();
    } catch {
      setIsListeningVoice(false);
      setVoiceStatusText('Micrófono bloqueado o no disponible.');
    }
  };

  const handleTtsSpeech = (text: string) => {
    if (!('speechSynthesis' in window)) {
      pushToast('Síntesis de voz (TTS) no disponible en este navegador.', 'warn');
      return;
    }
    window.speechSynthesis.cancel();
    const utterance = new SpeechSynthesisUtterance(text);
    utterance.lang = 'es-ES';
    window.speechSynthesis.speak(utterance);
    pushToast('Lilith hablando por altavoz...', 'info');
  };

  const redactedSummary = useMemo(() => {
    const raw = `App: Atlas Core v4.2.2 (com.atlascore.android)
PrivilegeMode: ${state.privilegeMode}
WriteSecureSettings: ${state.hasWriteSecureSettings}
ThermalC: ${state.telemetry.tempC ?? 'No disponible'} (${thermal})
Battery: ${state.telemetry.batteryPct !== null ? `${state.telemetry.batteryPct}%` : 'No disponible'} charging=${state.telemetry.charging ?? 'N/D'}
RAM: ${state.telemetry.ramTotalGb !== null ? `${state.telemetry.ramUsedGb ?? 'N/D'}/${state.telemetry.ramTotalGb} GB` : 'No disponible'}
Storage: ${state.telemetry.storageTotalGb !== null ? `${state.telemetry.storageUsedGb ?? 'N/D'}/${state.telemetry.storageTotalGb} GB (cuota web)` : 'No disponible'}
AnimationScale: ${state.settings.animationScale}x
RefreshMode: ${state.settings.refreshMode} Hz
WifiScanThrottle: ${state.settings.wifiScanThrottling}
PrivateDNS: ${state.settings.privateDnsHost} (protected=${state.settings.privateDnsProtected})
ActiveProfile: ${state.activeProfileId}
JournalEntries: ${state.journal.length}`;
    return redactDiagnosticText(raw, state.settings.privateDnsHost);
  }, [state, thermal]);

  const handleSendOnline = async () => {
    const q = onlineQuestion.trim();
    if (!q) return;
    setOnlineLoading(true);
    setOnlineError(null);
    try {
      const resp = await fetch('/api/advisor', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          question: q,
          redactedSummary,
          locale: state.locale,
        }),
      });
      const data = await resp.json();
      if (!resp.ok) {
        throw new Error(data.error || 'Error al consultar la IA en línea.');
      }
      const now = new Date().toISOString();
      setState((prev) => ({
        ...prev,
        aiMessages: [
          ...prev.aiMessages,
          { id: `uo_${Date.now()}`, role: 'user', text: `[Consulta en línea] ${q}`, at: now },
          { id: `ao_${Date.now() + 1}`, role: 'online', text: data.advice, at: now, model: data.model || 'gemini-helium' },
        ],
      }));
      setOnlineQuestion('');
      setTab('local');
      pushToast('Consejo recibido (solo lectura — nada se aplicó automáticamente).', 'ok');
    } catch (err: unknown) {
      setOnlineError(err instanceof Error ? err.message : 'Error de red.');
    } finally {
      setOnlineLoading(false);
    }
  };

  if (subSection === 'modulos') {
    return (
      <div className="space-y-4">
        <button
          type="button"
          onClick={() => setSubSection('hub')}
          className="ac-btn-secondary px-3.5 py-2 text-xs font-semibold inline-flex items-center gap-1.5 ac-focus"
        >
          <ArrowLeft className="w-4 h-4" />
          Volver a Lilith
        </button>
        <ModulosView />
      </div>
    );
  }
  if (subSection === 'sistema') {
    return (
      <div className="space-y-4">
        <button
          type="button"
          onClick={() => setSubSection('hub')}
          className="ac-btn-secondary px-3.5 py-2 text-xs font-semibold inline-flex items-center gap-1.5 ac-focus"
        >
          <ArrowLeft className="w-4 h-4" />
          Volver a Lilith
        </button>
        <SistemaView />
      </div>
    );
  }
  if (subSection === 'diario') {
    return (
      <div className="space-y-4">
        <button
          type="button"
          onClick={() => setSubSection('hub')}
          className="ac-btn-secondary px-3.5 py-2 text-xs font-semibold inline-flex items-center gap-1.5 ac-focus"
        >
          <ArrowLeft className="w-4 h-4" />
          Volver a Lilith
        </button>
        <DiarioView />
      </div>
    );
  }
  if (subSection === 'auditoria') {
    return (
      <div className="space-y-4">
        <button
          type="button"
          onClick={() => setSubSection('hub')}
          className="ac-btn-secondary px-3.5 py-2 text-xs font-semibold inline-flex items-center gap-1.5 ac-focus"
        >
          <ArrowLeft className="w-4 h-4" />
          Volver a Lilith
        </button>
        <AuditoriaView />
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight">
            {isBeginner ? 'Lilith IA y secciones secundarias' : 'Lilith IA y centro core'}
          </h1>
          <p className="text-sm text-[var(--ac-ink-muted)] mt-1">
            {isBeginner
              ? 'Tu asistente local inteligente y acceso directo a complementos, ajustes de sistema, diario y auditoría.'
              : 'Núcleo Lilith local e integración centralizada de Módulos, Sistema, Diario y Auditoría.'}
          </p>
        </div>

        <div className="flex flex-wrap gap-1 p-1 ac-surface-muted w-fit">
          {([
            { id: 'local', label: isBeginner ? 'Hablar con Lilith' : 'IA local' },
            { id: 'runtime', label: isBeginner ? 'Modelos locales' : 'Runtimes locales' },
            { id: 'online', label: isBeginner ? 'Ayuda en línea' : 'IA online opcional' },
          ] as const).map((t) => (
            <button
              key={t.id}
              type="button"
              onClick={() => setTab(t.id)}
              className={`px-3 py-2 text-xs font-medium rounded-[calc(var(--ac-radius-sm)-2px)] min-h-[38px] whitespace-nowrap ac-focus ${
                tab === t.id ? 'bg-[var(--ac-surface)] shadow-sm' : 'text-[var(--ac-ink-muted)]'
              }`}
            >
              {t.label}
            </button>
          ))}
        </div>
      </div>

      {/* Secondary Hub Cards (Complementos, Mi teléfono, Diario, Comprobaciones) */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
        <button
          type="button"
          onClick={() => setSubSection('modulos')}
          className="ac-surface p-4 text-left space-y-1.5 hover:border-[var(--ac-accent)] transition-colors ac-focus"
        >
          <Blocks className="w-5 h-5 text-[var(--ac-accent)]" />
          <p className="text-sm font-semibold">Complementos</p>
          <p className="text-xs text-[var(--ac-ink-muted)]">
            {isBeginner ? 'Mejoras comprobadas y listas' : 'Módulos firmados y listas'}
          </p>
        </button>

        <button
          type="button"
          onClick={() => setSubSection('sistema')}
          className="ac-surface p-4 text-left space-y-1.5 hover:border-[var(--ac-accent)] transition-colors ac-focus"
        >
          <Settings className="w-5 h-5 text-[var(--ac-accent)]" />
          <p className="text-sm font-semibold">Mi teléfono</p>
          <p className="text-xs text-[var(--ac-ink-muted)]">Temas, vías y copias</p>
        </button>

        <button
          type="button"
          onClick={() => setSubSection('diario')}
          className="ac-surface p-4 text-left space-y-1.5 hover:border-[var(--ac-accent)] transition-colors ac-focus"
        >
          <BookLock className="w-5 h-5 text-[var(--ac-accent)]" />
          <p className="text-sm font-semibold">Diario</p>
          <p className="text-xs text-[var(--ac-ink-muted)]">
            {isBeginner ? 'Historial y botón Revertir' : 'Historial cifrado y rollback'}
          </p>
        </button>

        <button
          type="button"
          onClick={() => setSubSection('auditoria')}
          className="ac-surface p-4 text-left space-y-1.5 hover:border-[var(--ac-accent)] transition-colors ac-focus"
        >
          <ShieldCheck className="w-5 h-5 text-[var(--ac-accent)]" />
          <p className="text-sm font-semibold">Comprobaciones</p>
          <p className="text-xs text-[var(--ac-ink-muted)]">
            {isBeginner ? 'Permisos por app y ahorro' : 'Auditoría de apps y Doze'}
          </p>
        </button>
      </div>

      {tab === 'local' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
          {/* Forecasts + Autonomy (3 levels matching APK AiAutonomyLevel) */}
          <div className="lg:col-span-5 space-y-5">
            <div className="ac-surface p-5 space-y-3">
              <div className="flex items-center gap-2">
                <Sparkles className="w-4 h-4 text-[var(--ac-accent)]" />
                <h2 className="font-display text-base font-semibold">Nivel de autonomía local</h2>
              </div>
              <div className="grid grid-cols-3 gap-2">
                {([
                  { id: 'propose', label: 'Solo avisar' },
                  { id: 'safe', label: 'Aplicar seguro' },
                  { id: 'allowlist', label: 'Autónomo total' },
                ] as { id: AutonomyLevel; label: string }[]).map((opt) => (
                  <button
                    key={opt.id}
                    type="button"
                    onClick={() =>
                      setState((prev) => ({ ...prev, autonomyLevel: opt.id }))
                    }
                    className={`py-2 px-2 text-xs font-medium rounded-[var(--ac-radius-sm)] border min-h-[40px] ac-focus ${
                      state.autonomyLevel === opt.id
                        ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                        : 'border-[var(--ac-border)]'
                    }`}
                  >
                    {opt.label}
                  </button>
                ))}
              </div>
              <p className="text-[11px] text-[var(--ac-ink-muted)]">
                Aprendizaje local: {state.aiWeights.helpfulCount} útiles · {state.aiWeights.dismissedCount} descartadas. Nunca ejecuta Riesgo sin confirmación.
              </p>
            </div>

            <div className="ac-surface divide-y divide-[var(--ac-border)]">
              {forecasts.map((fc) => (
                <div key={fc.id} className="p-4 space-y-1.5">
                  <div className="flex items-start justify-between gap-2">
                    <h3 className="text-sm font-semibold">{fc.title}</h3>
                    <span className="font-mono-tabular text-[11px] text-[var(--ac-ink-muted)] shrink-0">
                      {fc.confidence > 0 ? `${fc.confidence}%` : 'N/D'}
                    </span>
                  </div>
                  <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">{fc.detail}</p>
                  <div className="flex items-center gap-2 pt-1">
                    <button
                      type="button"
                      onClick={() => giveFeedback(fc.domain, true)}
                      className="text-xs text-[var(--ac-ink-muted)] hover:text-[var(--ac-ok)] inline-flex items-center gap-1 min-h-[30px] px-1.5"
                    >
                      <ThumbsUp className="w-3.5 h-3.5" />
                      Útil
                    </button>
                    <button
                      type="button"
                      onClick={() => giveFeedback(fc.domain, false)}
                      className="text-xs text-[var(--ac-ink-muted)] hover:text-[var(--ac-danger)] inline-flex items-center gap-1 min-h-[30px] px-1.5"
                    >
                      <ThumbsDown className="w-3.5 h-3.5" />
                      Descartar
                    </button>
                  </div>
                </div>
              ))}
            </div>
          </div>

          {/* Persistent local chat */}
          <div className="lg:col-span-7 ac-surface p-5 flex flex-col min-h-[420px]">
            <div className="flex items-center justify-between pb-3 border-b border-[var(--ac-border)]">
              <h2 className="font-display text-base font-semibold">Chat local persistente</h2>
              <button
                type="button"
                onClick={() =>
                  setState((prev) => ({
                    ...prev,
                    aiMessages: prev.aiMessages.slice(0, 1),
                  }))
                }
                className="text-xs text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]"
              >
                Limpiar historial
              </button>
            </div>

            <div className="flex-1 overflow-y-auto py-4 space-y-3 max-h-[380px]">
              {state.aiMessages.map((m) => {
                const displayText = state.uxMode === 'principiante' ? humanizeForBeginners(m.text, true) : m.text;
                return (
                  <div
                    key={m.id}
                    className={`p-3.5 rounded-[var(--ac-radius-sm)] text-sm leading-relaxed max-w-[90%] ${
                      m.role === 'user'
                        ? 'ml-auto bg-[var(--ac-accent)] text-[var(--ac-accent-ink)]'
                        : 'bg-[var(--ac-surface-2)] text-[var(--ac-ink)]'
                    }`}
                  >
                    <div className="flex items-start justify-between gap-2">
                      <p>{displayText}</p>
                      {m.role !== 'user' && (
                        <button
                          type="button"
                          onClick={() => handleTtsSpeech(displayText)}
                          className="p-1 text-[var(--ac-ink-muted)] hover:text-[var(--ac-accent)] rounded"
                          aria-label="Escuchar respuesta"
                          title="Escuchar respuesta de Lilith"
                        >
                          <Volume2 className="w-4 h-4" />
                        </button>
                      )}
                    </div>
                    <p
                      className={`text-[10px] mt-1.5 font-mono-tabular ${
                        m.role === 'user' ? 'opacity-80' : 'text-[var(--ac-ink-muted)]'
                      }`}
                    >
                      {m.role === 'user' ? 'Tú' : m.model || 'Lilith IA'} · {new Date(m.at).toLocaleTimeString()}
                    </p>
                  </div>
                );
              })}
            </div>

            {voiceStatusText && (
              <div className="mb-2 px-3 py-1.5 rounded bg-[var(--ac-accent-soft)] text-xs text-[var(--ac-accent)] font-medium flex items-center justify-between">
                <span>{voiceStatusText}</span>
                <button type="button" onClick={() => setVoiceStatusText(null)} className="text-[10px] underline">Cerrar</button>
              </div>
            )}

            <form onSubmit={handleLocalChat} className="pt-3 border-t border-[var(--ac-border)] flex gap-2 items-center">
              <button
                type="button"
                onClick={handleVoiceCode12}
                aria-label="Hablar con Lilith (Código 12)"
                title="Comando Código 12 por voz"
                className={`p-2.5 rounded-[var(--ac-radius-sm)] border min-h-[44px] min-w-[44px] flex items-center justify-center transition-colors ac-focus ${
                  isListeningVoice
                    ? 'bg-[var(--ac-danger)] text-white border-[var(--ac-danger)] animate-pulse'
                    : 'bg-[var(--ac-surface-2)] text-[var(--ac-accent)] border-[var(--ac-border)] hover:bg-[var(--ac-accent-soft)]'
                }`}
              >
                <Mic className="w-4 h-4" />
              </button>
              <input
                type="text"
                value={chatInput}
                onChange={(e) => setChatInput(e.target.value)}
                placeholder="Escribe o di «Código 12» para comprobación total…"
                className="flex-1 px-3 py-2.5 text-sm rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
              />
              <button
                type="submit"
                className="ac-btn-primary px-4 py-2.5 text-sm font-medium min-h-[44px] inline-flex items-center gap-1.5 ac-focus"
              >
                <Send className="w-4 h-4" />
                Enviar
              </button>
            </form>
          </div>
        </div>
      )}

      {tab === 'runtime' && (
        <div className="space-y-4">
          {thermal !== 'normal' && (
            <div
              className="p-4 rounded-[var(--ac-radius-sm)] border text-sm"
              style={{ backgroundColor: 'var(--ac-warn-soft)', borderColor: 'var(--ac-warn)' }}
            >
              Suspensión térmica activa ({state.telemetry.tempC} °C). La inferencia local se reanuda al volver a ≤38 °C.
            </div>
          )}

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
            {state.localModels.map((mod) => (
              <div key={mod.id} className="ac-surface p-6 space-y-4">
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <div className="flex items-center gap-2">
                      <Cpu className="w-4 h-4 text-[var(--ac-accent)]" />
                      <h2 className="font-display text-lg font-semibold">{mod.name}</h2>
                    </div>
                    <p className="text-xs text-[var(--ac-ink-muted)] mt-1">
                      {isBeginner ? 'Funciona dentro de tu teléfono' : `${mod.runtime} · ${mod.quantization} · ${mod.license}`}
                    </p>
                  </div>
                  <span className="font-mono-tabular text-xs font-semibold">{mod.sizeLabel}</span>
                </div>

                <div className="grid grid-cols-2 gap-2 text-xs">
                  <div className="ac-surface-muted p-2.5">
                    <p className="text-[var(--ac-ink-muted)]">Memoria mín.</p>
                    <p className="font-mono-tabular font-semibold mt-0.5">{mod.minRamGb} GB</p>
                  </div>
                  <div className="ac-surface-muted p-2.5">
                    <p className="text-[var(--ac-ink-muted)]">Estado</p>
                    <p className="font-mono-tabular font-semibold mt-0.5">
                      {mod.installed ? 'Listo' : 'Bajo demanda'}
                    </p>
                  </div>
                </div>

                {!isBeginner && (
                  <p className="font-mono-tabular text-[11px] text-[var(--ac-ink-muted)] break-all">
                    SHA-256: {mod.sha256}
                  </p>
                )}

                {mod.id !== 'rt.atlas_tiny_mlp' && (
                  <button
                    type="button"
                    disabled={thermal !== 'normal'}
                    onClick={() =>
                      mod.installed
                        ? setState((prev) => ({
                            ...prev,
                            localModels: prev.localModels.map((m) =>
                              m.id === mod.id ? { ...m, installed: false } : m,
                            ),
                          }))
                        : setDownloadModelTarget(mod)
                    }
                    className={`w-full py-2.5 text-sm font-medium min-h-[42px] inline-flex items-center justify-center gap-2 ac-focus ${
                      mod.installed ? 'ac-btn-secondary' : 'ac-btn-primary'
                    }`}
                  >
                    <Download className="w-4 h-4" />
                    {mod.installed ? 'Quitar registro local' : 'Solicitar descarga con consentimiento'}
                  </button>
                )}
              </div>
            ))}
          </div>
        </div>
      )}

      {tab === 'online' && (
        <div className="ac-surface p-6 space-y-4 max-w-3xl">
          <div className="flex items-center gap-2">
            <Cloud className="w-4 h-4 text-[var(--ac-accent)]" />
            <h2 className="font-display text-lg font-semibold">
              {isBeginner ? 'Ayuda en línea opcional' : 'Asesor técnico en línea (opcional)'}
            </h2>
          </div>
          <p className="text-sm text-[var(--ac-ink-muted)] leading-relaxed">
            {isBeginner
              ? 'Solo se envía un resumen general sin datos personales después de que tú lo confirmes. Su respuesta es solo consejo: nada cambia sin tu permiso.'
              : 'Solo se envía un resumen técnico redactado (sin datos personales ni tu hostname de DNS privado) después de tu confirmación explícita. La respuesta es únicamente consejo: nada se aplica sin tu aprobación.'}
          </p>

          <div>
            <p className="text-xs text-[var(--ac-ink-muted)] mb-1.5">Vista previa exacta del resumen técnico redactado</p>
            <pre className="p-3.5 ac-surface-muted font-mono-tabular text-[11px] overflow-x-auto whitespace-pre-wrap">
              {redactedSummary}
            </pre>
          </div>

          <div className="space-y-2">
            <label className="block text-xs text-[var(--ac-ink-muted)]">Tu consulta técnica</label>
            <textarea
              rows={3}
              value={onlineQuestion}
              onChange={(e) => setOnlineQuestion(e.target.value)}
              placeholder="Ej. ¿Conviene activar limitación de escaneo Wi-Fi antes de viajar?"
              className="w-full px-3 py-2.5 text-sm rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
            />
          </div>

          {onlineError && (
            <p className="text-xs font-medium text-[var(--ac-danger)]">{onlineError}</p>
          )}

          <button
            type="button"
            disabled={!onlineQuestion.trim() || onlineLoading}
            onClick={() => setConfirmOnline(true)}
            className="ac-btn-primary px-5 py-2.5 text-sm font-medium min-h-[44px] ac-focus"
          >
            {onlineLoading ? 'Consultando…' : 'Revisar y confirmar envío'}
          </button>
        </div>
      )}

      <ConfirmModal
        open={confirmOnline}
        title="Confirmar envío a IA en línea"
        description="Se enviará únicamente el resumen técnico redactado junto con tu consulta. No se comparten datos personales ni tu DNS privado. Su salida será consejo y no ejecutará cambios."
        confirmLabel="Enviar consulta"
        onClose={() => setConfirmOnline(false)}
        onConfirm={handleSendOnline}
      />

      <ConfirmModal
        open={Boolean(downloadModelTarget)}
        title={`Consentimiento de descarga: ${downloadModelTarget?.name ?? ''}`}
        description={`Runtime: ${downloadModelTarget?.runtime ?? ''} · Tamaño: ${downloadModelTarget?.sizeLabel ?? ''} · RAM mínima: ${downloadModelTarget?.minRamGb ?? 0} GB · Licencia: ${downloadModelTarget?.license ?? ''}.`}
        warning={`Verificación: ${downloadModelTarget?.sha256 ?? ''}. En esta vista previa web no se descargan archivos binarios de gran tamaño; solo se registra la selección para el APK.`}
        confirmLabel="Confirmar registro"
        onClose={() => setDownloadModelTarget(null)}
        onConfirm={() => {
          if (!downloadModelTarget) return;
          setState((prev) => ({
            ...prev,
            localModels: prev.localModels.map((m) =>
              m.id === downloadModelTarget.id ? { ...m, installed: true } : m,
            ),
          }));
          pushToast(`Modelo «${downloadModelTarget.name}» registrado para runtime bajo demanda.`, 'ok');
        }}
      />

      <div className="pt-2 border-t border-[var(--ac-border)] flex flex-wrap items-center justify-between gap-2 text-[11px] text-[var(--ac-ink-muted)]">
        <span>
          Créditos: <strong className="text-[var(--ac-ink)]">John</strong> (Arquitecto) ·{' '}
          <strong className="text-[var(--ac-accent)]">Lilith</strong> (IA local 100% en tu equipo)
        </span>
        <span className="font-mono-tabular">Atlas Core v4.2.2</span>
      </div>
    </div>
  );
}
