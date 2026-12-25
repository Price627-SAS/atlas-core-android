import React, { useMemo, useRef, useState } from 'react';
import {
  ArrowLeft,
  Blocks,
  BookLock,
  Check,
  Copy,
  Cpu,
  Download,
  Edit3,
  Eye,
  EyeOff,
  KeyRound,
  MessageSquarePlus,
  Mic,
  Paperclip,
  RefreshCw,
  Send,
  Settings,
  ShieldCheck,
  Sparkles,
  Square,
  ThumbsDown,
  ThumbsUp,
  Trash2,
  Volume2,
  Wifi,
} from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { getThermalZone } from '../core/allowlist';
import { redactDiagnosticText } from '../core/crypto';
import {
  AI_PROVIDER_PRESETS,
  clearSessionApiKey,
  generateHonestLocalReply,
  getSessionApiKey,
  hasSessionApiKey,
  maskApiKey,
  redactSecretsFromText,
  sendGeminiFunctionResponseTurn,
  sendRemoteAiChat,
  setSessionApiKey,
  testAiProviderConnection,
} from '../core/aiProviders';
import {
  buildLilithAuditEntry,
  buildPendingLilithProposal,
  canRevertAuditEntry,
  canSkipLilithConfirmation,
  computeWebUxModeFromArg,
  formatCurrentTimestampWithZone,
  LILITH_RISK_META,
  LILITH_SOURCE_LABELS,
  LILITH_TOOL_REGISTRY,
  LilithToolAuditEntry,
  LilithToolRisk,
  LilithUserDecision,
  PendingLilithToolCall,
  readPermissionsSummaryHonest,
  sectionToAtlasRoute,
  summarizeWebStateSnapshot,
  validateLilithToolCall,
} from '../core/lilithTools';
import { humanizeForBeginners } from '../core/antiJargon';
import {
  AiChatMessage,
  AiConversationThread,
  AiProviderKind,
  AtlasRoute,
  AtlasState,
  AutonomyLevel,
  IaSubSection,
  LocalModelSpec,
  NavSection,
  OnlineAiConfig,
  V4ThemePalette,
} from '../types/atlas';
import { ConfirmModal } from './ConfirmModal';
import { LilithToolModal } from './LilithToolModal';
import { ModulosView } from './ModulosView';
import { SistemaView } from './SistemaView';
import { DiarioView } from './DiarioView';
import { AuditoriaView } from './AuditoriaView';
import { LilithAvatar } from './LilithAvatar';

interface IaViewProps {
  subSection?: IaSubSection;
  onChangeSubSection?: (sub: IaSubSection) => void;
  onNavigate?: (target: NavSection | AtlasRoute) => void;
}

export function IaView({ subSection: controlledSub, onChangeSubSection, onNavigate }: IaViewProps = {}) {
  const { state, setState, pushToast } = useAtlas();
  const [tab, setTab] = useState<'local' | 'actions' | 'runtime' | 'settings'>('local');
  const [internalSub, setInternalSub] = useState<IaSubSection>('hub');
  const subSection = controlledSub ?? internalSub;
  const setSubSection = (next: IaSubSection) => {
    if (onChangeSubSection) {
      onChangeSubSection(next);
    } else {
      setInternalSub(next);
    }
  };

  const isBeginner = state.uxMode === 'principiante';
  const thermal = getThermalZone(state.telemetry.tempC);

  // Conversations & Active Thread
  const conversations: AiConversationThread[] = useMemo(() => {
    if (state.aiConversations && state.aiConversations.length > 0) {
      return state.aiConversations;
    }
    return [
      {
        id: 'conv_default',
        title: 'Conversación principal',
        createdAt: new Date().toISOString(),
        updatedAt: new Date().toISOString(),
        messages: state.aiMessages,
      },
    ];
  }, [state.aiConversations, state.aiMessages]);

  const activeThread =
    conversations.find((c) => c.id === state.activeAiConversationId) ?? conversations[0];

  const [renamingId, setRenamingId] = useState<string | null>(null);
  const [renameDraft, setRenameDraft] = useState('');
  const [deleteThreadTarget, setDeleteThreadTarget] = useState<AiConversationThread | null>(null);

  // Chat input, attachment, voice, streaming
  const [chatInput, setChatInput] = useState(() => {
    try {
      const pending = window.sessionStorage.getItem('atlas.pendingLilithPrompt');
      if (pending) {
        window.sessionStorage.removeItem('atlas.pendingLilithPrompt');
        return pending;
      }
    } catch {
      // ignore
    }
    return '';
  });
  const [attachedFile, setAttachedFile] = useState<{ name: string; content: string } | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [isListeningVoice, setIsListeningVoice] = useState(false);
  const [voiceStatusText, setVoiceStatusText] = useState<string | null>(null);
  const [copiedId, setCopiedId] = useState<string | null>(null);
  const [streamingMsgId, setStreamingMsgId] = useState<string | null>(null);
  const abortRef = useRef<AbortController | null>(null);

  // Remote AI config & session-RAM API key modal/tab
  const aiConfig: OnlineAiConfig = state.onlineAiConfig ?? {
    provider: 'local',
    model: 'atlas-neural-local',
    baseUrl: '',
  };
  const [keyDraft, setKeyDraft] = useState('');
  const [showKeyText, setShowKeyText] = useState(false);
  const [keyVersionTick, setKeyVersionTick] = useState(0); // trigger UI update after RAM map writes
  const [testingConn, setTestingConn] = useState(false);
  const [testResult, setTestResult] = useState<{ ok: boolean; message: string } | null>(null);
  const [includeSummaryInSend, setIncludeSummaryInSend] = useState(true);
  const [pendingRemoteSend, setPendingRemoteSend] = useState<{ text: string; attachedName?: string } | null>(null);
  const [downloadModelTarget, setDownloadModelTarget] = useState<LocalModelSpec | null>(null);
  const [pendingToolCall, setPendingToolCall] = useState<PendingLilithToolCall | null>(null);
  const [auditRiskFilter, setAuditRiskFilter] = useState<'ALL' | LilithToolRisk>('ALL');
  const lilithLog = state.lilithActionLog ?? [];
  const lowRiskOptIns = state.lilithLowRiskAutoApproveToolIds ?? [];

  const sessionKeyPresent = useMemo(
    () => (keyVersionTick >= 0 ? hasSessionApiKey(aiConfig.provider) : false),
    [aiConfig.provider, keyVersionTick],
  );
  const maskedCurrentKey = useMemo(
    () => (keyVersionTick >= 0 ? maskApiKey(getSessionApiKey(aiConfig.provider)) : 'Sin clave'),
    [aiConfig.provider, keyVersionTick],
  );

  const telemetrySummary = useMemo(() => {
    const tempTxt = state.telemetry.tempC !== null ? `${state.telemetry.tempC} °C` : 'Temperatura no disponible';
    const batTxt = state.telemetry.batteryPct !== null ? `${state.telemetry.batteryPct}% batería` : 'Batería N/D';
    const ramTxt = state.telemetry.ramTotalGb !== null ? `~${state.telemetry.ramTotalGb} GB RAM` : 'RAM N/D';
    return `${batTxt}, ${tempTxt}, ${ramTxt}, ${state.journal.length} registro(s) en diario`;
  }, [state.telemetry, state.journal.length]);

  const redactedSummary = useMemo(() => {
    const raw = `App: Atlas Core v4.2.8 (com.atlascore.android)
PrivilegeMode: ${state.privilegeMode}
ThermalC: ${state.telemetry.tempC ?? 'No disponible'} (${thermal})
Battery: ${state.telemetry.batteryPct !== null ? `${state.telemetry.batteryPct}%` : 'No disponible'} charging=${state.telemetry.charging ?? 'N/D'}
RAM: ${state.telemetry.ramTotalGb !== null ? `${state.telemetry.ramUsedGb ?? 'N/D'}/${state.telemetry.ramTotalGb} GB` : 'No disponible'}
Storage: ${state.telemetry.storageTotalGb !== null ? `${state.telemetry.storageUsedGb ?? 'N/D'}/${state.telemetry.storageTotalGb} GB` : 'No disponible'}
PrivateDNS: ${state.settings.privateDnsHost} (protected=${state.settings.privateDnsProtected})
ActiveProfile: ${state.activeProfileId}
FrozenApps: ${(state.frozenAppRecords ?? []).length}`;
    return redactSecretsFromText(redactDiagnosticText(raw, state.settings.privateDnsHost));
  }, [state, thermal]);

  const updateThreadMessages = (threadId: string, updater: (msgs: AiChatMessage[]) => AiChatMessage[]) => {
    setState((prev) => {
      const existing =
        prev.aiConversations && prev.aiConversations.length > 0
          ? prev.aiConversations
          : [
              {
                id: 'conv_default',
                title: 'Conversación principal',
                createdAt: new Date().toISOString(),
                updatedAt: new Date().toISOString(),
                messages: prev.aiMessages,
              },
            ];
      const nextConvs = existing.map((c) => {
        if (c.id !== threadId) return c;
        const nextMsgs = updater(c.messages);
        return { ...c, updatedAt: new Date().toISOString(), messages: nextMsgs };
      });
      const active = nextConvs.find((c) => c.id === threadId) ?? nextConvs[0];
      return {
        ...prev,
        aiConversations: nextConvs,
        aiMessages: active.messages,
      };
    });
  };

  const handleNewConversation = () => {
    const id = `conv_${Date.now()}`;
    const now = new Date().toISOString();
    const newThread: AiConversationThread = {
      id,
      title: `Nueva charla (${conversations.length + 1})`,
      createdAt: now,
      updatedAt: now,
      messages: [
        {
          id: `welcome_${Date.now()}`,
          role: 'local',
          text: 'Nueva conversación lista. Pregúntame lo que necesites o pídeme «Clima de hoy».',
          at: now,
          model: 'Lilith IA v4.2.8',
          provider: 'local',
        },
      ],
    };
    setState((prev) => ({
      ...prev,
      aiConversations: [newThread, ...(prev.aiConversations ?? conversations)],
      activeAiConversationId: id,
      aiMessages: newThread.messages,
    }));
  };

  const handleSelectThread = (threadId: string) => {
    const found = conversations.find((c) => c.id === threadId);
    if (!found) return;
    setState((prev) => ({
      ...prev,
      activeAiConversationId: threadId,
      aiMessages: found.messages,
    }));
  };

  const handleSaveRename = (threadId: string) => {
    const clean = renameDraft.trim();
    if (!clean) {
      setRenamingId(null);
      return;
    }
    setState((prev) => ({
      ...prev,
      aiConversations: (prev.aiConversations ?? conversations).map((c) =>
        c.id === threadId ? { ...c, title: clean } : c,
      ),
    }));
    setRenamingId(null);
  };

  const handleConfirmDeleteThread = () => {
    if (!deleteThreadTarget) return;
    const remaining = conversations.filter((c) => c.id !== deleteThreadTarget.id);
    if (remaining.length === 0) {
      handleNewConversation();
      setDeleteThreadTarget(null);
      return;
    }
    const nextActive =
      activeThread.id === deleteThreadTarget.id ? remaining[0] : activeThread;
    setState((prev) => ({
      ...prev,
      aiConversations: remaining,
      activeAiConversationId: nextActive.id,
      aiMessages: nextActive.messages,
    }));
    setDeleteThreadTarget(null);
    pushToast('Conversación eliminada.', 'info');
  };

  const handleAttachFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (file.size > 128 * 1024) {
      pushToast('El archivo adjunto supera 128 KB. Elige un texto o registro más corto.', 'warn');
      e.target.value = '';
      return;
    }
    try {
      const content = redactSecretsFromText(await file.text());
      setAttachedFile({ name: file.name, content: content.slice(0, 6000) });
      pushToast(`Archivo adjunto listo: ${file.name}`, 'ok');
    } catch {
      pushToast('No se pudo leer el archivo seleccionado.', 'danger');
    }
    e.target.value = '';
  };

  const handleProviderChange = (provider: AiProviderKind) => {
    const preset = AI_PROVIDER_PRESETS[provider];
    setTestResult(null);
    setState((prev) => ({
      ...prev,
      onlineAiConfig: {
        provider,
        model: preset.models[0],
        baseUrl: preset.defaultBaseUrl,
        modelCustomized: false,
        enableWebSearchGrounding: aiConfig.enableWebSearchGrounding !== false,
      },
    }));
  };

  const appendAuditEntry = (entry: LilithToolAuditEntry) => {
    setState((prev) => ({
      ...prev,
      lilithActionLog: [entry, ...(prev.lilithActionLog ?? [])].slice(0, 120),
    }));
  };

  const executeValidatedTool = async (
    pending: PendingLilithToolCall,
    decision: LilithUserDecision,
    allowLowRiskFuture: boolean,
  ) => {
    const { tool, validatedArgs } = pending;
    let beforeJson: string | undefined;
    let afterJson: string | undefined;
    let resultObj: Record<string, unknown> = { ok: true };
    let resultSummary = '';

    try {
      if (allowLowRiskFuture && tool.risk === 'LOW' && !tool.readOnly) {
        setState((prev) => ({
          ...prev,
          lilithLowRiskAutoApproveToolIds: Array.from(
            new Set([...(prev.lilithLowRiskAutoApproveToolIds ?? []), tool.id]),
          ),
        }));
      }

      switch (tool.id) {
        case 'navigate_section': {
          const target = sectionToAtlasRoute(validatedArgs.section);
          onNavigate?.(target);
          resultSummary = `Navegación solicitada a «${validatedArgs.section}».`;
          resultObj = { ok: true, navigatedTo: validatedArgs.section };
          break;
        }
        case 'get_device_status': {
          const snap = summarizeWebStateSnapshot(state);
          resultSummary = `Estado consultado (${formatCurrentTimestampWithZone()}).`;
          resultObj = { ok: true, snapshot: snap, timestamp: formatCurrentTimestampWithZone() };
          break;
        }
        case 'get_permissions_status': {
          const perms = readPermissionsSummaryHonest();
          resultSummary = perms.headline;
          resultObj = { ok: true, ...perms };
          break;
        }
        case 'open_permission_settings': {
          onNavigate?.({ section: 'sistema' });
          resultSummary = `Guía abierta para el permiso «${validatedArgs.permission}».`;
          resultObj = { ok: true, permission: validatedArgs.permission, note: 'Ajustes nativos solo disponibles en Android.' };
          break;
        }
        case 'run_full_check': {
          onNavigate?.({ section: 'inicio' });
          resultSummary = 'Revisión completa de 12 puntos iniciada desde el Panel.';
          resultObj = { ok: true, routedTo: 'panel_full_check' };
          break;
        }
        case 'set_theme_preset': {
          beforeJson = JSON.stringify({
            v4Palette: state.v4Palette ?? 'apex_cyber',
            darkModePreference: state.darkModePreference,
          });
          const nextPalette = (validatedArgs.palette as V4ThemePalette | undefined) ?? state.v4Palette ?? 'apex_cyber';
          const nextDark =
            validatedArgs.darkMode === 'light'
              ? 'light'
              : validatedArgs.darkMode === 'dark'
                ? 'dark'
                : validatedArgs.darkMode === 'system'
                  ? 'auto'
                  : state.darkModePreference;
          setState((prev) => ({
            ...prev,
            v4Palette: nextPalette,
            darkModePreference: nextDark,
          }));
          afterJson = JSON.stringify({ v4Palette: nextPalette, darkModePreference: nextDark });
          resultSummary = `Tema actualizado (${nextPalette} / ${nextDark}).`;
          resultObj = { ok: true, palette: nextPalette, darkMode: nextDark };
          break;
        }
        case 'set_ux_mode': {
          beforeJson = JSON.stringify({ uxMode: state.uxMode });
          const nextUx = computeWebUxModeFromArg(validatedArgs.uxMode);
          setState((prev) => ({ ...prev, uxMode: nextUx }));
          afterJson = JSON.stringify({ uxMode: nextUx });
          resultSummary = `Modo cambiado a ${nextUx}.`;
          resultObj = { ok: true, uxMode: nextUx };
          break;
        }
        case 'apply_profile': {
          beforeJson = JSON.stringify({ activeProfileId: state.activeProfileId });
          setState((prev) => ({ ...prev, activeProfileId: validatedArgs.profileId }));
          afterJson = JSON.stringify({ activeProfileId: validatedArgs.profileId });
          resultSummary = `Perfil cambiado a «${validatedArgs.profileId}».`;
          resultObj = { ok: true, profileId: validatedArgs.profileId };
          break;
        }
        case 'unfreeze_app': {
          const pkg = validatedArgs.packageName;
          const prevFrozen = (state.frozenAppRecords ?? []).find((r) => r.packageName === pkg);
          beforeJson = JSON.stringify({ packageName: pkg, wasFrozen: Boolean(prevFrozen) });
          setState((prev) => ({
            ...prev,
            frozenAppRecords: (prev.frozenAppRecords ?? []).filter((r) => r.packageName !== pkg),
          }));
          afterJson = JSON.stringify({ packageName: pkg, wasFrozen: false });
          resultSummary = `«${pkg}» marcada como descongelada en el espejo web (ejecución real en Android).`;
          resultObj = { ok: true, packageName: pkg, unfrozen: true };
          break;
        }
        case 'freeze_app': {
          const pkg = validatedArgs.packageName;
          beforeJson = JSON.stringify({ packageName: pkg, wasFrozen: false });
          setState((prev) => ({
            ...prev,
            frozenAppRecords: [
              ...(prev.frozenAppRecords ?? []).filter((r) => r.packageName !== pkg),
              {
                packageName: pkg,
                label: pkg,
                frozenAtIso: new Date().toISOString(),
                bridgeUsed: 'Espejo web (solo registro)',
                method: 'lilith_tool_confirmed',
                verified: false,
              },
            ],
          }));
          afterJson = JSON.stringify({ packageName: pkg, wasFrozen: true });
          resultSummary = `«${pkg}» registrada como congelada en el espejo web (en Android usa PackageManager/Shizuku real).`;
          resultObj = { ok: true, packageName: pkg, frozen: true };
          break;
        }
        case 'reset_lilith_preferences': {
          setState((prev) => ({ ...prev, lilithLowRiskAutoApproveToolIds: [] }));
          resultSummary = 'Aprobaciones individuales de riesgo bajo restablecidas (irreversible).';
          resultObj = { ok: true, cleared: true };
          break;
        }
      }

      const auditEntry = buildLilithAuditEntry({
        tool,
        args: validatedArgs,
        decision,
        outcome: 'OK',
        resultSummary,
        beforeStateJson: beforeJson,
        afterStateJson: afterJson,
      });
      appendAuditEntry(auditEntry);
      pushToast(`${tool.displayTitle}: ${resultSummary}`, 'ok');

      // Send exact functionResponse back to Gemini if key is present
      const key = getSessionApiKey('gemini');
      if (aiConfig.provider === 'gemini' && key) {
        try {
          const followUp = await sendGeminiFunctionResponseTurn({
            config: aiConfig,
            apiKey: key,
            history: activeThread.messages,
            latestUserText: pending.originalUserPrompt,
            systemInstruction: 'Resume claramente el resultado real devuelto por functionResponse en español llano.',
            functionName: tool.id,
            functionArgs: validatedArgs,
            functionResult: resultObj,
          });
          updateThreadMessages(activeThread.id, (msgs) => [
            ...msgs,
            {
              id: `tr_${Date.now()}`,
              role: 'online',
              text: followUp,
              at: new Date().toISOString(),
              model: aiConfig.model,
              provider: 'gemini',
              sourceKind: 'INTERNAL_TOOL',
            },
          ]);
        } catch (err) {
          updateThreadMessages(activeThread.id, (msgs) => [
            ...msgs,
            {
              id: `tr_local_${Date.now()}`,
              role: 'local',
              text: `${resultSummary} (No se pudo enviar resumen adicional a Gemini: ${redactSecretsFromText(err instanceof Error ? err.message : 'error de red')})`,
              at: new Date().toISOString(),
              model: 'Herramienta interna',
              sourceKind: 'INTERNAL_TOOL',
            },
          ]);
        }
      } else {
        updateThreadMessages(activeThread.id, (msgs) => [
          ...msgs,
          {
            id: `tr_local_${Date.now()}`,
            role: 'local',
            text: resultSummary,
            at: new Date().toISOString(),
            model: 'Herramienta interna',
            sourceKind: 'INTERNAL_TOOL',
          },
        ]);
      }
    } catch (err) {
      const msg = redactSecretsFromText(err instanceof Error ? err.message : 'Error al ejecutar la herramienta.');
      appendAuditEntry(
        buildLilithAuditEntry({
          tool,
          args: validatedArgs,
          decision,
          outcome: 'ERROR',
          resultSummary: 'La ejecución falló.',
          errorMessage: msg,
        }),
      );
      pushToast(msg, 'danger');
    }
  };

  const handleRejectToolCall = (reason: 'rejected' | 'timeout') => {
    if (!pendingToolCall) return;
    const target = pendingToolCall;
    setPendingToolCall(null);
    appendAuditEntry(
      buildLilithAuditEntry({
        tool: target.tool,
        args: target.validatedArgs,
        decision: reason === 'timeout' ? 'TIMED_OUT' : 'REJECTED',
        outcome: 'CANCELLED',
        resultSummary:
          reason === 'timeout'
            ? 'Acción denegada automáticamente por tiempo agotado.'
            : 'Acción denegada por el usuario.',
      }),
    );
    pushToast(
      reason === 'timeout' ? 'Acción cancelada por tiempo agotado (no se ejecutó).' : 'Acción denegada (no se ejecutó).',
      'info',
    );
  };

  const handleRevertAuditEntry = (entry: LilithToolAuditEntry) => {
    if (!canRevertAuditEntry(entry) || !entry.beforeStateJson) return;
    try {
      const before = JSON.parse(entry.beforeStateJson) as Record<string, unknown>;
      const def = LILITH_TOOL_REGISTRY[entry.toolId as keyof typeof LILITH_TOOL_REGISTRY];
      if (!def) return;
      switch (entry.toolId) {
        case 'set_theme_preset':
          setState((prev) => ({
            ...prev,
            v4Palette: (before.v4Palette as V4ThemePalette) ?? prev.v4Palette,
            darkModePreference: (before.darkModePreference as AtlasState['darkModePreference']) ?? prev.darkModePreference,
          }));
          break;
        case 'set_ux_mode':
          setState((prev) => ({
            ...prev,
            uxMode: computeWebUxModeFromArg(String(before.uxMode ?? 'principiante')),
          }));
          break;
        case 'apply_profile':
          setState((prev) => ({
            ...prev,
            activeProfileId: String(before.activeProfileId ?? prev.activeProfileId),
          }));
          break;
        case 'freeze_app': {
          const pkg = String(before.packageName ?? '');
          setState((prev) => ({
            ...prev,
            frozenAppRecords: (prev.frozenAppRecords ?? []).filter((r) => r.packageName !== pkg),
          }));
          break;
        }
        case 'unfreeze_app': {
          const pkg = String(before.packageName ?? '');
          if (before.wasFrozen && pkg) {
            setState((prev) => ({
              ...prev,
              frozenAppRecords: [
                ...(prev.frozenAppRecords ?? []).filter((r) => r.packageName !== pkg),
                {
                  packageName: pkg,
                  label: pkg,
                  frozenAtIso: new Date().toISOString(),
                  bridgeUsed: 'Reversión desde Diario de Lilith',
                  method: 'lilith_revert',
                  verified: false,
                },
              ],
            }));
          }
          break;
        }
        default:
          pushToast('Esta entrada no tiene reversión automática segura.', 'warn');
          return;
      }

      const revertLog = buildLilithAuditEntry({
        tool: def,
        args: { revertedEntry: entry.id },
        decision: 'APPROVED',
        outcome: 'REVERTED',
        resultSummary: `Revertida acción previa «${entry.toolLabel}» (${entry.id}).`,
        beforeStateJson: entry.afterStateJson,
        afterStateJson: entry.beforeStateJson,
        revertedFromEntryId: entry.id,
      });

      setState((prev) => ({
        ...prev,
        lilithActionLog: [
          revertLog,
          ...(prev.lilithActionLog ?? []).map((item) =>
            item.id === entry.id ? { ...item, reverted: true } : item,
          ),
        ].slice(0, 120),
      }));
      pushToast(`Revertida: ${entry.toolLabel}`, 'ok');
    } catch {
      pushToast('No se pudo leer el estado anterior para revertir.', 'danger');
    }
  };

  const handleRevokeLowRiskTool = (toolId: string) => {
    setState((prev) => ({
      ...prev,
      lilithLowRiskAutoApproveToolIds: (prev.lilithLowRiskAutoApproveToolIds ?? []).filter((id) => id !== toolId),
    }));
    pushToast('Aprobación individual revocada.', 'info');
  };

  const handleSaveSessionKey = () => {
    if (aiConfig.provider === 'local') return;
    if (!keyDraft.trim()) {
      pushToast('Escribe o pega una clave antes de guardar.', 'warn');
      return;
    }
    setSessionApiKey(aiConfig.provider, keyDraft);
    setKeyDraft('');
    setKeyVersionTick((t) => t + 1);
    setTestResult(null);
    pushToast(
      isBeginner
        ? 'Clave guardada solo en esta sesión (se borra al cerrar).'
        : `Clave guardada en RAM de sesión para ${AI_PROVIDER_PRESETS[aiConfig.provider].shortLabel} (nunca en localStorage).`,
      'ok',
    );
  };

  const handleClearSessionKey = () => {
    clearSessionApiKey(aiConfig.provider);
    setKeyDraft('');
    setKeyVersionTick((t) => t + 1);
    setTestResult(null);
    pushToast('Clave eliminada de la memoria de esta sesión.', 'info');
  };

  const handleTestProvider = async () => {
    setTestingConn(true);
    setTestResult(null);
    const activeKey = keyDraft.trim() || getSessionApiKey(aiConfig.provider);
    const res = await testAiProviderConnection(aiConfig, activeKey);
    setTestResult({ ok: res.ok, message: res.message });
    setTestingConn(false);
  };

  const executeChatTurn = async (userText: string, attachedName?: string, attachedContent?: string) => {
    const threadId = activeThread.id;
    const now = new Date().toISOString();
    const combinedPrompt = attachedContent
      ? `${userText}\n\n[Archivo adjunto: ${attachedName}]\n${attachedContent}`
      : userText;

    const userMsg: AiChatMessage = {
      id: `u_${Date.now()}`,
      role: 'user',
      text: userText,
      at: now,
      attachedFileName: attachedName,
    };

    const keyForProvider = getSessionApiKey(aiConfig.provider);
    const canUseRemote = aiConfig.provider !== 'local' && keyForProvider.length > 0;

    if (!canUseRemote) {
      const localReply = generateHonestLocalReply({
        question: combinedPrompt,
        isBeginner,
        redactedSummary,
        telemetrySummary,
        requestedRemoteProvider: aiConfig.provider !== 'local' ? aiConfig.provider : undefined,
      });
      const botMsg: AiChatMessage = {
        id: `l_${Date.now() + 1}`,
        role: 'local',
        text: localReply,
        at: new Date().toISOString(),
        model: 'Lilith Local v4.2.8',
        provider: 'local',
        sourceKind: 'LOCAL_HONEST',
      };
      updateThreadMessages(threadId, (msgs) => [...msgs, userMsg, botMsg]);
      return;
    }

    const assistantMsgId = `o_${Date.now() + 1}`;
    const placeholderMsg: AiChatMessage = {
      id: assistantMsgId,
      role: 'online',
      text: '',
      at: new Date().toISOString(),
      model: aiConfig.model,
      provider: aiConfig.provider,
      streaming: true,
    };
    updateThreadMessages(threadId, (msgs) => [...msgs, userMsg, placeholderMsg]);

    const controller = new AbortController();
    abortRef.current = controller;
    setStreamingMsgId(assistantMsgId);

    try {
      const result = await sendRemoteAiChat({
        config: aiConfig,
        apiKey: keyForProvider,
        history: activeThread.messages,
        userText: combinedPrompt,
        redactedSummary,
        includeTelemetrySummary: includeSummaryInSend,
        isBeginner,
        enableFunctionTools: aiConfig.provider === 'gemini',
        enableGoogleSearch: aiConfig.enableWebSearchGrounding !== false,
        signal: controller.signal,
        onDelta: (partial) => {
          updateThreadMessages(threadId, (msgs) =>
            msgs.map((m) => (m.id === assistantMsgId ? { ...m, text: partial, streaming: true } : m)),
          );
        },
      });
      const fallbackText =
        result.text ||
        (result.functionCalls.length > 0
          ? `Lilith propone usar «${result.functionCalls[0].name}». Revisa el diálogo de confirmación antes de ejecutar.`
          : '');
      updateThreadMessages(threadId, (msgs) =>
        msgs.map((m) =>
          m.id === assistantMsgId
            ? {
                ...m,
                text: fallbackText,
                model: result.model,
                streaming: false,
                error: undefined,
                sourceKind: result.sourceKind,
                citations: result.citations,
                dataTimestampLabel: result.dataTimestampLabel,
              }
            : m,
        ),
      );

      // Process validated functionCall proposal (strict allowlist + risk confirmation!)
      if (result.functionCalls.length > 0) {
        const firstCall = result.functionCalls[0];
        const validation = validateLilithToolCall(firstCall.name, firstCall.args);
        if (!validation.valid) {
          pushToast(validation.reason, 'danger');
          const fallbackDef = LILITH_TOOL_REGISTRY.reset_lilith_preferences;
          appendAuditEntry(
            buildLilithAuditEntry({
              tool: { ...fallbackDef, id: 'reset_lilith_preferences', displayTitle: firstCall.name },
              args: {},
              decision: 'BLOCKED',
              outcome: 'ERROR',
              resultSummary: 'Propuesta rechazada por validación estricta.',
              errorMessage: validation.reason,
            }),
          );
        } else {
          const proposal = buildPendingLilithProposal(validation.tool, validation.args, combinedPrompt);
          if (canSkipLilithConfirmation(validation.tool, lowRiskOptIns)) {
            await executeValidatedTool(
              proposal,
              validation.tool.readOnly ? 'READ_ONLY' : 'AUTO_LOW_OPT_IN',
              false,
            );
          } else {
            setPendingToolCall(proposal);
          }
        }
      }
    } catch (err) {
      const aborted = err instanceof DOMException && err.name === 'AbortError';
      const errMsg = aborted
        ? 'Respuesta detenida por el usuario.'
        : redactSecretsFromText(err instanceof Error ? err.message : 'Error de conexión con el proveedor.');
      updateThreadMessages(threadId, (msgs) =>
        msgs.map((m) =>
          m.id === assistantMsgId
            ? {
                ...m,
                text: m.text || (aborted ? 'Detenido.' : ''),
                streaming: false,
                error: aborted ? undefined : errMsg,
              }
            : m,
        ),
      );
    } finally {
      abortRef.current = null;
      setStreamingMsgId(null);
    }
  };

  const handleSubmitChat = (e: React.FormEvent) => {
    e.preventDefault();
    const q = chatInput.trim();
    if (!q && !attachedFile) return;
    const finalText = q || `Analiza el archivo adjunto: ${attachedFile?.name}`;

    if (aiConfig.provider !== 'local' && sessionKeyPresent) {
      setPendingRemoteSend({ text: finalText, attachedName: attachedFile?.name });
      return;
    }

    const att = attachedFile;
    setChatInput('');
    setAttachedFile(null);
    void executeChatTurn(finalText, att?.name, att?.content);
  };

  const handleRetryMessage = (failedMsgIndex: number) => {
    const msgs = activeThread.messages;
    const prevUser = [...msgs.slice(0, failedMsgIndex)].reverse().find((m) => m.role === 'user');
    if (!prevUser) return;
    if (aiConfig.provider !== 'local' && sessionKeyPresent) {
      setPendingRemoteSend({ text: prevUser.text, attachedName: prevUser.attachedFileName });
    } else {
      void executeChatTurn(prevUser.text, prevUser.attachedFileName);
    }
  };

  const handleStopStreaming = () => {
    abortRef.current?.abort();
  };

  const handleCopyMessage = async (msg: AiChatMessage) => {
    try {
      await navigator.clipboard.writeText(msg.text);
      setCopiedId(msg.id);
      window.setTimeout(() => setCopiedId((prev) => (prev === msg.id ? null : prev)), 1500);
    } catch {
      pushToast('No se pudo copiar al portapapeles.', 'warn');
    }
  };

  const handleVoiceInput = () => {
    const win = window as unknown as { SpeechRecognition?: unknown; webkitSpeechRecognition?: unknown };
    const SpeechRecognitionAPI = win.SpeechRecognition || win.webkitSpeechRecognition;
    if (!SpeechRecognitionAPI) {
      pushToast('Reconocimiento de voz no soportado en este navegador. Usa la entrada escrita.', 'warn');
      setVoiceStatusText('Voz no soportada aquí. Puedes escribir directamente.');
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
        setVoiceStatusText('Lilith escuchando (pregunta lo que necesites, por ejemplo «Clima de hoy»)...');
      };

      recognition.onresult = (event) => {
        const transcript = event.results[0][0].transcript.trim();
        setChatInput(transcript);
        setVoiceStatusText(`Reconocido: «${transcript}»`);
      };

      recognition.onerror = () => {
        setIsListeningVoice(false);
        setVoiceStatusText('No se pudo capturar la voz. Escribe tu mensaje.');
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
      pushToast('Lectura en voz alta no disponible en este navegador.', 'warn');
      return;
    }
    window.speechSynthesis.cancel();
    const utterance = new SpeechSynthesisUtterance(text);
    utterance.lang = 'es-ES';
    window.speechSynthesis.speak(utterance);
  };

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
              ? 'Temperatura segura'
              : thermal === 'caution'
                ? 'Precaución térmica activa'
                : 'Temperatura crítica',
        detail:
          state.telemetry.tempC === null
            ? 'El navegador no expone temperatura real; la app Android la supervisa continuamente.'
            : `${state.telemetry.tempC} °C — ${thermal === 'normal' ? 'en rango seguro' : 'tareas exigentes limitadas por protección'}.`,
        confidence: state.telemetry.tempC === null ? 0 : thermal === 'normal' ? 88 : 96,
      },
      {
        id: 'fc-battery',
        domain: 'battery' as const,
        weight: w.battery,
        title:
          state.telemetry.batteryPct === null
            ? 'Lectura de batería solo en Android o navegador compatible'
            : state.telemetry.batteryPct < 30 && state.telemetry.charging !== true
              ? 'Batería baja sin cargador'
              : 'Autonomía estable',
        detail:
          state.telemetry.batteryPct === null
            ? 'No expuesta por este navegador.'
            : `Nivel ${state.telemetry.batteryPct}% (${state.telemetry.charging ? 'cargando' : 'en uso'}).`,
        confidence: state.telemetry.batteryPct === null ? 0 : 84,
      },
      {
        id: 'fc-storage',
        domain: 'storage' as const,
        weight: w.storage,
        title: storagePct === null ? 'Almacenamiento físico en Android' : storagePct > 80 ? 'Poco espacio libre' : 'Espacio correcto',
        detail: storagePct === null ? 'Analiza carpetas manualmente desde Limpiar.' : `Uso estimado ${storagePct}%.`,
        confidence: storagePct === null ? 0 : 82,
      },
      {
        id: 'fc-privacy',
        domain: 'privacy' as const,
        weight: w.privacy,
        title: uncontained > 0 ? `${uncontained} app(s) con arranque activo` : 'Permisos al día',
        detail: `Filtro de internet ${state.settings.privateDnsProtected ? 'protegido' : 'automático'}.`,
        confidence: 90,
      },
    ];
    return list
      .map((item) => ({
        ...item,
        title: isBeginner ? humanizeForBeginners(item.title, true) : item.title,
        detail: isBeginner ? humanizeForBeginners(item.detail, true) : item.detail,
      }))
      .sort((a, b) => b.weight - a.weight);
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

  const preset = AI_PROVIDER_PRESETS[aiConfig.provider];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div className="flex items-center gap-3.5">
          <LilithAvatar size="md" listening={isListeningVoice} />
          <div>
            <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight">Lilith IA</h1>
            <p className="text-sm text-[var(--ac-ink-muted)] mt-0.5">
              {aiConfig.provider === 'local'
                ? 'Modo local honesto (sin envío de datos)'
                : sessionKeyPresent
                  ? `Conectada a ${preset.shortLabel} (${aiConfig.model}) · clave solo en esta sesión`
                  : `${preset.shortLabel} seleccionado sin clave: usando modo local honesto`}
            </p>
          </div>
        </div>

        <div className="flex flex-wrap gap-1 p-1 ac-surface-muted w-fit">
          {([
            { id: 'local', label: 'Chat' },
            { id: 'actions', label: `Acciones (${lilithLog.length})` },
            { id: 'settings', label: 'Ajustes y clave' },
            { id: 'runtime', label: isBeginner ? 'Motor local' : 'Runtimes locales' },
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

      {/* Secondary Hub Cards */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
        <button
          type="button"
          onClick={() => setSubSection('modulos')}
          className="ac-surface p-4 text-left space-y-1.5 hover:border-[var(--ac-accent)] transition-colors ac-focus"
        >
          <Blocks className="w-5 h-5 text-[var(--ac-accent)]" />
          <p className="text-sm font-semibold">Complementos</p>
          <p className="text-xs text-[var(--ac-ink-muted)]">48 mejoras firmadas</p>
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
          <p className="text-xs text-[var(--ac-ink-muted)]">Historial y Revertir</p>
        </button>

        <button
          type="button"
          onClick={() => setSubSection('auditoria')}
          className="ac-surface p-4 text-left space-y-1.5 hover:border-[var(--ac-accent)] transition-colors ac-focus"
        >
          <ShieldCheck className="w-5 h-5 text-[var(--ac-accent)]" />
          <p className="text-sm font-semibold">Comprobaciones</p>
          <p className="text-xs text-[var(--ac-ink-muted)]">Congelar / Descongelar apps</p>
        </button>
      </div>

      {tab === 'local' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
          {/* Left column: Conversations + Forecasts */}
          <div className="lg:col-span-4 space-y-4">
            <div className="ac-surface p-4 space-y-3">
              <div className="flex items-center justify-between gap-2">
                <h2 className="font-display text-sm font-semibold">Conversaciones ({conversations.length})</h2>
                <button
                  type="button"
                  onClick={handleNewConversation}
                  className="ac-btn-primary px-2.5 py-1.5 text-xs font-semibold inline-flex items-center gap-1 min-h-[32px] ac-focus"
                >
                  <MessageSquarePlus className="w-3.5 h-3.5" />
                  Nueva
                </button>
              </div>

              <ul className="space-y-1.5 max-h-56 overflow-y-auto pr-1">
                {conversations.map((conv) => {
                  const isActive = conv.id === activeThread.id;
                  const isRenaming = renamingId === conv.id;
                  return (
                    <li
                      key={conv.id}
                      className={`p-2 rounded-[12px] border text-xs transition-colors ${
                        isActive
                          ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                          : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)]'
                      }`}
                    >
                      {isRenaming ? (
                        <div className="flex items-center gap-1.5">
                          <input
                            type="text"
                            value={renameDraft}
                            onChange={(e) => setRenameDraft(e.target.value)}
                            onKeyDown={(e) => {
                              if (e.key === 'Enter') handleSaveRename(conv.id);
                              if (e.key === 'Escape') setRenamingId(null);
                            }}
                            autoFocus
                            className="flex-1 px-2 py-1 text-xs rounded border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
                          />
                          <button
                            type="button"
                            onClick={() => handleSaveRename(conv.id)}
                            className="p-1 text-[var(--ac-ok)]"
                            aria-label="Guardar nombre"
                          >
                            <Check className="w-3.5 h-3.5" />
                          </button>
                        </div>
                      ) : (
                        <div className="flex items-center justify-between gap-2">
                          <button
                            type="button"
                            onClick={() => handleSelectThread(conv.id)}
                            className="flex-1 text-left min-w-0"
                          >
                            <p className="font-semibold truncate text-[var(--ac-ink)]">{conv.title}</p>
                            <p className="text-[10px] text-[var(--ac-ink-muted)]">
                              {conv.messages.length} mensaje(s)
                            </p>
                          </button>
                          <div className="flex items-center gap-1 shrink-0">
                            <button
                              type="button"
                              onClick={() => {
                                setRenamingId(conv.id);
                                setRenameDraft(conv.title);
                              }}
                              aria-label={`Renombrar ${conv.title}`}
                              className="p-1 rounded text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]"
                            >
                              <Edit3 className="w-3.5 h-3.5" />
                            </button>
                            <button
                              type="button"
                              onClick={() => setDeleteThreadTarget(conv)}
                              aria-label={`Borrar ${conv.title}`}
                              className="p-1 rounded text-[var(--ac-ink-muted)] hover:text-[var(--ac-danger)]"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                            </button>
                          </div>
                        </div>
                      )}
                    </li>
                  );
                })}
              </ul>
            </div>

            <div className="ac-surface p-4 space-y-3">
              <div className="flex items-center gap-2">
                <Sparkles className="w-4 h-4 text-[var(--ac-accent)]" />
                <h2 className="font-display text-sm font-semibold">Nivel de autonomía</h2>
              </div>
              <div className="grid grid-cols-3 gap-1.5">
                {([
                  { id: 'propose', label: 'Solo avisar' },
                  { id: 'safe', label: 'Aplicar seguro' },
                  { id: 'allowlist', label: 'Autónomo' },
                ] as { id: AutonomyLevel; label: string }[]).map((opt) => (
                  <button
                    key={opt.id}
                    type="button"
                    onClick={() => setState((prev) => ({ ...prev, autonomyLevel: opt.id }))}
                    className={`py-2 px-1.5 text-[11px] font-medium rounded-[10px] border min-h-[36px] ac-focus ${
                      state.autonomyLevel === opt.id
                        ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                        : 'border-[var(--ac-border)]'
                    }`}
                  >
                    {opt.label}
                  </button>
                ))}
              </div>
              <div className="divide-y divide-[var(--ac-border)]">
                {forecasts.slice(0, 3).map((fc) => (
                  <div key={fc.id} className="py-2.5 space-y-1">
                    <div className="flex items-center justify-between gap-2 text-xs">
                      <span className="font-semibold">{fc.title}</span>
                      <span className="font-mono-tabular text-[10px] text-[var(--ac-ink-muted)]">
                        {fc.confidence > 0 ? `${fc.confidence}%` : 'N/D'}
                      </span>
                    </div>
                    <p className="text-[11px] text-[var(--ac-ink-muted)]">{fc.detail}</p>
                    <div className="flex items-center gap-3 pt-0.5 text-[11px]">
                      <button
                        type="button"
                        onClick={() => giveFeedback(fc.domain, true)}
                        className="text-[var(--ac-ink-muted)] hover:text-[var(--ac-ok)] inline-flex items-center gap-1"
                      >
                        <ThumbsUp className="w-3 h-3" /> Útil
                      </button>
                      <button
                        type="button"
                        onClick={() => giveFeedback(fc.domain, false)}
                        className="text-[var(--ac-ink-muted)] hover:text-[var(--ac-danger)] inline-flex items-center gap-1"
                      >
                        <ThumbsDown className="w-3 h-3" /> Descartar
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          </div>

          {/* Right column: Full interactive chat */}
          <div className="lg:col-span-8 ac-surface p-4 sm:p-5 flex flex-col min-h-[520px]">
            <div className="flex flex-wrap items-center justify-between gap-2 pb-3 border-b border-[var(--ac-border)]">
              <div className="min-w-0">
                <h2 className="font-display text-base font-semibold truncate">{activeThread.title}</h2>
                <p className="text-[11px] text-[var(--ac-ink-muted)]">
                  Proveedor: <strong>{preset.shortLabel}</strong> ·{' '}
                  {aiConfig.provider === 'local'
                    ? '100% sin red'
                    : sessionKeyPresent
                      ? 'Clave lista en sesión'
                      : 'Sin clave (responde en modo local honesto)'}
                </p>
              </div>
              <button
                type="button"
                onClick={() => setTab('settings')}
                className="ac-btn-secondary px-3 py-1.5 text-xs font-semibold inline-flex items-center gap-1.5 min-h-[34px] ac-focus"
              >
                <KeyRound className="w-3.5 h-3.5 text-[var(--ac-accent)]" />
                Ajustes de clave
              </button>
            </div>

            <div className="flex-1 overflow-y-auto py-4 space-y-3 max-h-[440px] pr-1">
              {activeThread.messages.map((m, idx) => {
                const displayText =
                  isBeginner && !m.streaming ? humanizeForBeginners(m.text, true) : m.text;
                return (
                  <div
                    key={m.id}
                    className={`p-3.5 rounded-[16px] text-sm leading-relaxed max-w-[92%] ${
                      m.role === 'user'
                        ? 'ml-auto bg-[var(--ac-accent)] text-[var(--ac-accent-ink)]'
                        : 'bg-[var(--ac-surface-2)] text-[var(--ac-ink)] border border-[var(--ac-border)]'
                    }`}
                  >
                    {m.attachedFileName && (
                      <p className="text-[11px] font-semibold opacity-85 mb-1 inline-flex items-center gap-1">
                        <Paperclip className="w-3 h-3" /> Adjunto: {m.attachedFileName}
                      </p>
                    )}

                    {m.streaming && !displayText ? (
                      <p className="text-xs text-[var(--ac-ink-muted)] animate-pulse">Escribiendo respuesta real…</p>
                    ) : (
                      <p className="whitespace-pre-wrap break-words">{displayText}</p>
                    )}

                    {m.error && (
                      <div className="mt-2 p-2.5 rounded-[10px] bg-[var(--ac-danger-soft)] text-[var(--ac-danger)] text-xs flex flex-wrap items-center justify-between gap-2">
                        <span>{m.error}</span>
                        <button
                          type="button"
                          onClick={() => handleRetryMessage(idx)}
                          className="px-2.5 py-1 rounded bg-[var(--ac-surface)] font-semibold inline-flex items-center gap-1"
                        >
                          <RefreshCw className="w-3 h-3" />
                          Reintentar
                        </button>
                      </div>
                    )}

                    {m.citations && m.citations.length > 0 && (
                      <div className="mt-2 pt-2 border-t border-[var(--ac-border)] space-y-1">
                        <p className="text-[10px] font-semibold text-[var(--ac-accent)]">
                          Fuentes web {m.dataTimestampLabel ? `· ${m.dataTimestampLabel}` : ''}
                        </p>
                        <div className="flex flex-wrap gap-1.5">
                          {m.citations.map((cit) => (
                            <a
                              key={cit.url}
                              href={cit.url}
                              target="_blank"
                              rel="noopener noreferrer"
                              className="text-[10px] px-2 py-0.5 rounded-full bg-[var(--ac-surface)] border border-[var(--ac-border)] text-[var(--ac-accent)] hover:underline truncate max-w-[240px]"
                            >
                              {cit.title}
                            </a>
                          ))}
                        </div>
                      </div>
                    )}

                    <div className="mt-2 flex flex-wrap items-center justify-between gap-2">
                      <span
                        className={`text-[10px] font-mono-tabular ${
                          m.role === 'user' ? 'opacity-80' : 'text-[var(--ac-ink-muted)]'
                        }`}
                      >
                        {m.role === 'user' ? 'Tú' : m.model || 'Lilith IA'}
                        {m.sourceKind && m.role !== 'user' ? ` · ${LILITH_SOURCE_LABELS[m.sourceKind]}` : ''}
                        {' · '}
                        {new Date(m.at).toLocaleTimeString()}
                      </span>

                      {m.role !== 'user' && m.text.trim().length > 0 && (
                        <div className="flex items-center gap-1.5">
                          <button
                            type="button"
                            onClick={() => handleCopyMessage(m)}
                            className="p-1 text-[var(--ac-ink-muted)] hover:text-[var(--ac-accent)] rounded"
                            aria-label="Copiar respuesta"
                            title="Copiar"
                          >
                            {copiedId === m.id ? <Check className="w-3.5 h-3.5 text-[var(--ac-ok)]" /> : <Copy className="w-3.5 h-3.5" />}
                          </button>
                          <button
                            type="button"
                            onClick={() => handleTtsSpeech(displayText)}
                            className="p-1 text-[var(--ac-ink-muted)] hover:text-[var(--ac-accent)] rounded"
                            aria-label="Escuchar respuesta"
                            title="Escuchar"
                          >
                            <Volume2 className="w-3.5 h-3.5" />
                          </button>
                          {m.role === 'online' && !m.streaming && (
                            <button
                              type="button"
                              onClick={() => handleRetryMessage(idx)}
                              className="p-1 text-[var(--ac-ink-muted)] hover:text-[var(--ac-accent)] rounded"
                              aria-label="Volver a intentar"
                              title="Reintentar"
                            >
                              <RefreshCw className="w-3.5 h-3.5" />
                            </button>
                          )}
                        </div>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>

            {voiceStatusText && (
              <div className="mb-2 px-3 py-1.5 rounded-[10px] bg-[var(--ac-accent-soft)] text-xs text-[var(--ac-accent)] font-medium flex items-center justify-between">
                <span>{voiceStatusText}</span>
                <button type="button" onClick={() => setVoiceStatusText(null)} className="text-[11px] underline">
                  Cerrar
                </button>
              </div>
            )}

            {attachedFile && (
              <div className="mb-2 px-3 py-1.5 rounded-[10px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] text-xs flex items-center justify-between gap-2">
                <span className="truncate inline-flex items-center gap-1.5">
                  <Paperclip className="w-3.5 h-3.5 text-[var(--ac-accent)]" />
                  Adjunto: <strong>{attachedFile.name}</strong>
                </span>
                <button
                  type="button"
                  onClick={() => setAttachedFile(null)}
                  className="text-[11px] text-[var(--ac-danger)] hover:underline shrink-0"
                >
                  Quitar
                </button>
              </div>
            )}

            <form onSubmit={handleSubmitChat} className="pt-3 border-t border-[var(--ac-border)] space-y-2">
              <textarea
                rows={2}
                value={chatInput}
                onChange={(e) => setChatInput(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' && !e.shiftKey) {
                    e.preventDefault();
                    handleSubmitChat(e);
                  }
                }}
                placeholder="Escribe tu pregunta (Shift+Enter para salto de línea), p. ej. «Clima de hoy en Madrid»…"
                className="w-full px-3.5 py-2.5 text-sm rounded-[14px] border border-[var(--ac-border)] bg-[var(--ac-bg)] resize-y ac-focus"
              />
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={handleVoiceInput}
                    aria-label="Hablar con Lilith"
                    className={`px-3 py-2 rounded-[12px] border min-h-[40px] inline-flex items-center gap-1.5 text-xs font-medium ac-focus ${
                      isListeningVoice
                        ? 'bg-[var(--ac-danger)] text-white border-[var(--ac-danger)] animate-pulse'
                        : 'bg-[var(--ac-surface-2)] text-[var(--ac-accent)] border-[var(--ac-border)] hover:bg-[var(--ac-accent-soft)]'
                    }`}
                  >
                    <Mic className="w-4 h-4" />
                    <span>Voz</span>
                  </button>

                  <input
                    ref={fileInputRef}
                    type="file"
                    accept=".txt,.log,.md,.csv,.json"
                    onChange={handleAttachFile}
                    className="hidden"
                  />
                  <button
                    type="button"
                    onClick={() => fileInputRef.current?.click()}
                    className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 ac-focus"
                  >
                    <Paperclip className="w-4 h-4" />
                    <span>Adjuntar texto</span>
                  </button>
                </div>

                {streamingMsgId ? (
                  <button
                    type="button"
                    onClick={handleStopStreaming}
                    className="px-4 py-2 rounded-[12px] bg-[var(--ac-danger)] text-white text-xs font-bold min-h-[40px] inline-flex items-center gap-1.5 ac-focus"
                  >
                    <Square className="w-3.5 h-3.5" />
                    Detener
                  </button>
                ) : (
                  <button
                    type="submit"
                    disabled={!chatInput.trim() && !attachedFile}
                    className="ac-btn-gradient px-5 py-2 text-xs font-bold min-h-[40px] inline-flex items-center gap-1.5 disabled:opacity-50 ac-focus"
                  >
                    <Send className="w-4 h-4" />
                    Enviar
                  </button>
                )}
              </div>
            </form>
          </div>
        </div>
      )}

      {tab === 'settings' && (
        <div className="ac-surface p-6 space-y-5 max-w-3xl">
          <div className="flex items-start justify-between gap-3">
            <div>
              <h2 className="font-display text-lg font-semibold">Ajustes de proveedor y clave segura</h2>
              <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
                {isBeginner
                  ? 'Por seguridad, en el navegador tu clave personal solo vive mientras esta página está abierta y se borra al recargar. En la app Android se guarda cifrada dentro del chip seguro del teléfono.'
                  : 'Web: clave exclusivamente en RAM de sesión (jamás en localStorage, logs ni URLs). Android APK: cifrada con Android Keystore AES-256-GCM.'}
              </p>
            </div>
            <span className="text-xs font-mono-tabular px-2.5 py-1 rounded-full bg-[var(--ac-surface-2)] border border-[var(--ac-border)] shrink-0">
              {aiConfig.provider === 'local' ? 'Sin clave' : maskedCurrentKey}
            </span>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-2.5">
            {(['local', 'gemini', 'groq', 'openai_compatible'] as AiProviderKind[]).map((pid) => {
              const p = AI_PROVIDER_PRESETS[pid];
              const active = aiConfig.provider === pid;
              return (
                <button
                  key={pid}
                  type="button"
                  onClick={() => handleProviderChange(pid)}
                  className={`p-3 rounded-[14px] border text-left transition-all ac-focus ${
                    active
                      ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                      : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)]'
                  }`}
                >
                  <p className="text-xs font-semibold">{p.shortLabel}</p>
                  <p className="text-[11px] text-[var(--ac-ink-muted)] mt-0.5">
                    {isBeginner ? p.noteBeginner : p.noteAdvanced}
                  </p>
                </button>
              );
            })}
          </div>

          {aiConfig.provider !== 'local' && (
            <div className="space-y-4 pt-2 border-t border-[var(--ac-border)]">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs text-[var(--ac-ink-muted)] mb-1">Modelo</label>
                  <select
                    value={aiConfig.model}
                    onChange={(e) =>
                      setState((prev) => ({
                        ...prev,
                        onlineAiConfig: {
                          ...aiConfig,
                          model: e.target.value,
                          modelCustomized: true,
                        },
                      }))
                    }
                    className="w-full px-3 py-2 text-xs rounded-[12px] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
                  >
                    {preset.models.map((m) => (
                      <option key={m} value={m}>
                        {m}
                      </option>
                    ))}
                  </select>
                </div>

                {aiConfig.provider === 'openai_compatible' && (
                  <div>
                    <label className="block text-xs text-[var(--ac-ink-muted)] mb-1">Dirección del servidor</label>
                    <input
                      type="url"
                      value={aiConfig.baseUrl}
                      onChange={(e) =>
                        setState((prev) => ({
                          ...prev,
                          onlineAiConfig: { ...aiConfig, baseUrl: e.target.value },
                        }))
                      }
                      placeholder="https://api.openai.com/v1"
                      className="w-full px-3 py-2 text-xs font-mono-tabular rounded-[12px] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
                    />
                  </div>
                )}
              </div>

              <div className="space-y-2">
                <label className="block text-xs text-[var(--ac-ink-muted)]">
                  {isBeginner ? 'Clave personal (se mantiene oculta)' : 'API Key (solo en memoria RAM de esta sesión)'}
                </label>
                <div className="flex gap-2">
                  <div className="relative flex-1">
                    <input
                      type={showKeyText ? 'text' : 'password'}
                      autoComplete="off"
                      value={keyDraft}
                      onChange={(e) => setKeyDraft(e.target.value)}
                      placeholder={sessionKeyPresent ? `Guardada en sesión: ${maskedCurrentKey}` : 'Pega aquí tu clave…'}
                      className="w-full pr-10 pl-3 py-2.5 text-xs font-mono-tabular rounded-[12px] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
                    />
                    <button
                      type="button"
                      onClick={() => setShowKeyText((v) => !v)}
                      aria-label={showKeyText ? 'Ocultar clave' : 'Mostrar clave'}
                      className="absolute right-2.5 top-1/2 -translate-y-1/2 text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]"
                    >
                      {showKeyText ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                    </button>
                  </div>
                </div>

                <div className="flex flex-wrap gap-2 pt-1">
                  <button
                    type="button"
                    onClick={handleSaveSessionKey}
                    className="ac-btn-primary px-4 py-2 text-xs font-semibold min-h-[38px] ac-focus"
                  >
                    Guardar en sesión
                  </button>
                  <button
                    type="button"
                    disabled={testingConn}
                    onClick={handleTestProvider}
                    className="ac-btn-secondary px-4 py-2 text-xs font-semibold min-h-[38px] inline-flex items-center gap-1.5 ac-focus"
                  >
                    <Wifi className="w-3.5 h-3.5 text-[var(--ac-accent)]" />
                    {testingConn ? 'Probando…' : 'Probar conexión'}
                  </button>
                  {sessionKeyPresent && (
                    <button
                      type="button"
                      onClick={handleClearSessionKey}
                      className="px-4 py-2 text-xs font-semibold rounded-[12px] border border-[var(--ac-danger)]/50 text-[var(--ac-danger)] min-h-[38px] ac-focus"
                    >
                      Borrar clave
                    </button>
                  )}
                </div>

                {testResult && (
                  <p
                    className={`text-xs p-3 rounded-[12px] border ${
                      testResult.ok
                        ? 'bg-[var(--ac-ok-soft)] text-[var(--ac-ok)] border-[var(--ac-ok)]/40'
                        : 'bg-[var(--ac-danger-soft)] text-[var(--ac-danger)] border-[var(--ac-danger)]/40'
                    }`}
                  >
                    {testResult.message}
                  </p>
                )}
              </div>

              {aiConfig.provider === 'gemini' && (
                <label className="flex items-start gap-2.5 text-xs text-[var(--ac-ink)] cursor-pointer pt-2 border-t border-[var(--ac-border)]">
                  <input
                    type="checkbox"
                    checked={aiConfig.enableWebSearchGrounding !== false}
                    onChange={(e) =>
                      setState((prev) => ({
                        ...prev,
                        onlineAiConfig: {
                          ...aiConfig,
                          enableWebSearchGrounding: e.target.checked,
                        },
                      }))
                    }
                    className="mt-0.5 accent-[var(--ac-accent)]"
                  />
                  <span>
                    Permitir búsqueda web con fuentes citadas para clima, noticias y datos actuales (cuando Gemini lo soporte).
                  </span>
                </label>
              )}
            </div>
          )}
        </div>
      )}

      {tab === 'actions' && (
        <div className="ac-surface p-5 sm:p-6 space-y-5">
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div>
              <h2 className="font-display text-lg font-semibold">Diario de acciones de Lilith</h2>
              <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
                Registro auditable de cada herramienta propuesta, decisión tuya, argumentos redactados y botón Revertir cuando sea seguro.
              </p>
            </div>
            <div className="flex flex-wrap gap-1.5">
              {(['ALL', 'LOW', 'MEDIUM', 'HIGH', 'CRITICAL'] as const).map((rk) => (
                <button
                  key={rk}
                  type="button"
                  onClick={() => setAuditRiskFilter(rk)}
                  className={`px-2.5 py-1 rounded-full text-[11px] font-semibold border ac-focus ${
                    auditRiskFilter === rk
                      ? 'bg-[var(--ac-accent-soft)] text-[var(--ac-accent)] border-[var(--ac-border-strong)]'
                      : 'text-[var(--ac-ink-muted)] border-[var(--ac-border)]'
                  }`}
                >
                  {rk === 'ALL' ? 'Todos' : LILITH_RISK_META[rk].label}
                </button>
              ))}
            </div>
          </div>

          {lowRiskOptIns.length > 0 && (
            <div className="p-3.5 rounded-[14px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] space-y-2">
              <p className="text-xs font-semibold text-[var(--ac-ink)]">
                Preferencias individuales activas (solo riesgo bajo, revocables)
              </p>
              <div className="flex flex-wrap gap-2">
                {lowRiskOptIns.map((tid) => (
                  <button
                    key={tid}
                    type="button"
                    onClick={() => handleRevokeLowRiskTool(tid)}
                    className="text-[11px] px-2.5 py-1 rounded-full border border-[var(--ac-danger)]/40 text-[var(--ac-danger)] hover:bg-[var(--ac-danger-soft)]"
                  >
                    Revocar: {tid}
                  </button>
                ))}
              </div>
            </div>
          )}

          {lilithLog.filter((e) => auditRiskFilter === 'ALL' || e.risk === auditRiskFilter).length === 0 ? (
            <p className="text-xs text-[var(--ac-ink-muted)] py-6 text-center">
              Aún no hay acciones de herramientas registradas por Lilith en este filtro.
            </p>
          ) : (
            <div className="space-y-2.5">
              {lilithLog
                .filter((e) => auditRiskFilter === 'ALL' || e.risk === auditRiskFilter)
                .map((entry) => {
                  const rm = LILITH_RISK_META[entry.risk];
                  const revertible = canRevertAuditEntry(entry);
                  return (
                    <div
                      key={entry.id}
                      className="p-3.5 rounded-[14px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] space-y-1.5 text-xs"
                    >
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <span className="font-semibold text-[var(--ac-ink)]">{entry.toolLabel}</span>
                        <div className="flex flex-wrap items-center gap-1.5">
                          <span className="text-[10px] px-2 py-0.5 rounded-full border border-[var(--ac-border)] text-[var(--ac-ink-muted)]">
                            Riesgo {rm.label}
                          </span>
                          <span className="text-[10px] font-mono-tabular text-[var(--ac-ink-muted)]">
                            {new Date(entry.timestampIso).toLocaleString()}
                          </span>
                        </div>
                      </div>
                      <p className="text-[var(--ac-ink-muted)]">
                        Decisión: <strong>{entry.userDecision}</strong> · Resultado: <strong>{entry.outcome}</strong>
                      </p>
                      <p className="text-[var(--ac-ink)]">{entry.resultSummary}</p>
                      {entry.errorMessage && (
                        <p className="text-[var(--ac-danger)]">{entry.errorMessage}</p>
                      )}
                      <p className="font-mono-tabular text-[10px] text-[var(--ac-ink-muted)] break-all">
                        Args: {entry.argumentsRedactedJson}
                      </p>
                      <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
                        <span className="text-[10px] text-[var(--ac-ink-muted)]">
                          {entry.reverted
                            ? 'Ya fue revertida.'
                            : revertible
                              ? 'Reversible con restauración exacta.'
                              : 'Irreversible o sin cambios que revertir.'}
                        </span>
                        {revertible && (
                          <button
                            type="button"
                            onClick={() => handleRevertAuditEntry(entry)}
                            className="ac-btn-secondary px-3 py-1 text-[11px] font-semibold min-h-[30px]"
                          >
                            Revertir
                          </button>
                        )}
                      </div>
                    </div>
                  );
                })}
            </div>
          )}
        </div>
      )}

      {tab === 'runtime' && (
        <div className="space-y-4">
          {thermal !== 'normal' && (
            <div
              className="p-4 rounded-[var(--ac-radius-sm)] border text-sm"
              style={{ backgroundColor: 'var(--ac-warn-soft)', borderColor: 'var(--ac-warn)' }}
            >
              Suspensión térmica activa ({state.telemetry.tempC} °C). El motor local se reanuda al volver a ≤38 °C.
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

      {/* Pre-send confirmation for remote AI providers */}
      <ConfirmModal
        open={Boolean(pendingRemoteSend)}
        title={`Confirmar envío a ${preset.shortLabel}`}
        description={`Se enviará tu mensaje${pendingRemoteSend?.attachedName ? ` y el adjunto «${pendingRemoteSend.attachedName}»` : ''} a ${preset.shortLabel} (${aiConfig.model}). Nunca cambia ajustes de tu equipo sin tu permiso.`}
        confirmLabel="Enviar mensaje"
        onClose={() => setPendingRemoteSend(null)}
        onConfirm={() => {
          if (!pendingRemoteSend) return;
          const payload = pendingRemoteSend;
          const att = attachedFile;
          setPendingRemoteSend(null);
          setChatInput('');
          setAttachedFile(null);
          void executeChatTurn(payload.text, payload.attachedName, att?.content);
        }}
      >
        <div className="space-y-2 text-xs">
          <label className="flex items-center gap-2 cursor-pointer">
            <input
              type="checkbox"
              checked={includeSummaryInSend}
              onChange={(e) => setIncludeSummaryInSend(e.target.checked)}
              className="h-4 w-4 accent-[var(--ac-accent)]"
            />
            <span>Adjuntar resumen de estado redactado (sin datos privados)</span>
          </label>
          {includeSummaryInSend && (
            <pre className="p-2.5 rounded-[10px] bg-[var(--ac-surface-2)] font-mono-tabular text-[10px] max-h-28 overflow-y-auto whitespace-pre-wrap">
              {redactedSummary}
            </pre>
          )}
        </div>
      </ConfirmModal>

      <ConfirmModal
        open={Boolean(deleteThreadTarget)}
        title="Eliminar conversación"
        description={`¿Seguro que quieres borrar «${deleteThreadTarget?.title ?? ''}» y sus mensajes?`}
        confirmLabel="Eliminar"
        danger
        onClose={() => setDeleteThreadTarget(null)}
        onConfirm={handleConfirmDeleteThread}
      />

      <ConfirmModal
        open={Boolean(downloadModelTarget)}
        title={`Consentimiento de descarga: ${downloadModelTarget?.name ?? ''}`}
        description={`RAM mínima: ${downloadModelTarget?.minRamGb ?? 0} GB · Tamaño: ${downloadModelTarget?.sizeLabel ?? ''}.`}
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

      <LilithToolModal
        pending={pendingToolCall}
        isBeginner={isBeginner}
        onApprove={(allowLowRiskFuture) => {
          if (!pendingToolCall) return;
          const target = pendingToolCall;
          setPendingToolCall(null);
          void executeValidatedTool(target, 'APPROVED', allowLowRiskFuture);
        }}
        onReject={handleRejectToolCall}
      />

      <div className="pt-2 border-t border-[var(--ac-border)] flex flex-wrap items-center justify-between gap-2 text-[11px] text-[var(--ac-ink-muted)]">
        <span>
          Créditos: <strong className="text-[var(--ac-ink)]">John</strong> (Arquitecto) ·{' '}
          <strong className="text-[var(--ac-accent)]">Lilith</strong> (IA local y asistente)
        </span>
        <span className="font-mono-tabular">Atlas Core v4.2.8</span>
      </div>
    </div>
  );
}
