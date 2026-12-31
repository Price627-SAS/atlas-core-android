export type NavSection =
  | 'inicio'
  | 'juegos'
  | 'limpiar'
  | 'herramientas'
  | 'modulos'
  | 'desarrollador'
  | 'auditoria'
  | 'diario'
  | 'sistema';

export type HerramientasCategory = 'pantalla' | 'rendimiento' | 'apps' | 'avanzado';
export type LimpiarSubTab = 'memoria' | 'archivos' | 'restos';
export type SistemaSubTab = 'indice' | 'temas' | 'permisos' | 'idioma' | 'respaldo' | 'creditos';
export type LauncherIconId = 'default' | 'obsidian' | 'cyber' | 'mono' | 'solar' | 'classic';

export interface AtlasRoute {
  section: NavSection;
  category?: HerramientasCategory;
  limpiarTab?: LimpiarSubTab;
  sistemaTab?: SistemaSubTab;
  devCategory?: string;
  searchQuery?: string;
}

export type Locale = 'es' | 'en';

export type RiskLevel = 'Seguro' | 'Normal' | 'Avanzado' | 'Experto' | 'Riesgo';

export type PrivilegeMode = 'shizuku' | 'wss' | 'none';
export type UiDensity = 'compact' | 'comfortable' | 'spacious';

export type ThermalZone = 'normal' | 'caution' | 'critical';

export type UxMode = 'principiante' | 'avanzado';

export type DarkModePreference = 'auto' | 'light' | 'dark';

export type ThemePresetId =
  | 'carbon'
  | 'amoled'
  | 'bosque'
  | 'grafito'
  | 'sinfonia'
  | 'claro'
  | 'lab'
  | 'candy'
  | 'material-you'
  | 'custom';

export type RadiusPreset = 'compact' | 'medium' | 'expressive';

export interface ThemeConfig {
  id: ThemePresetId;
  customId?: string;
  name: string;
  seedColor: string;
  isDark: boolean;
  blurPx: number;
  radius: RadiusPreset;
  fontScale: number;
}

export interface CustomTheme extends ThemeConfig {
  customId: string;
  createdAt: string;
}

export type AnimationScale = '0.0' | '0.1' | '0.2' | '0.5' | '1.0';
export type RefreshMode = '60' | '90' | '120';
export type GameMode = 'standard' | 'performance' | 'battery';
export type StandbyBucket = 'active' | 'working_set' | 'frequent' | 'rare' | 'restricted';
export type AutonomyLevel = 'propose' | 'safe' | 'allowlist';
export type UpdateChannel = 'Canary' | 'Alfa' | 'Beta' | 'Estable';

export interface DnsProfileSpec {
  id: string;
  name: string;
  hostname: string;
  mode: 'automatic' | 'hostname';
  situation: string;
  plainDescription: string;
}

export interface ToolSettings {
  animationScale: AnimationScale;
  privateDnsHost: string;
  privateDnsProtected: boolean;
  selectedDnsProfileId: string;
  alwaysOnDisplay: boolean;
  windowBlur: boolean;
  wifiScanThrottling: boolean;
  warmLight: boolean;
  showTouches: boolean;
  refreshMode: RefreshMode;
  fstrimRetryWhenCool: boolean;
  lastFstrim: string | null;
  cachedFreezer: 'device_default' | 'enabled' | 'disabled';
  fixedPerformance: boolean;
  lowPower: boolean;
  adaptiveBattery: boolean;
  wmSizeOverride: string | null;
  dpiOverride?: number | null;
  smallestWidthOverrideDp?: number | null;
  hwuiRendererOverride?: string | null;
  sensitiveSettingsHidden?: boolean;
  dndActive: boolean;
}

export interface ProfileSnapshot {
  animationScale: AnimationScale;
  refreshMode: RefreshMode;
  wifiScanThrottling: boolean;
  warmLight: boolean;
}

export interface AtlasProfile {
  id: string;
  name: string;
  description: string;
  isBuiltIn: boolean;
  target: ProfileSnapshot;
}

export interface AllowlistRule {
  id: string;
  prefix: string;
  subcommand: string;
  allowedValues: string;
  risk: RiskLevel;
  enabled: boolean;
  description: string;
  isFactory: boolean;
}

export interface BlacklistEntry {
  id: string;
  target: string;
  kind: 'package' | 'action';
  reason: string;
  protected: boolean;
  unlockedAt: string | null;
  irreversibleNote?: string;
}

export interface JournalStepTrace {
  phase: 'Pre-check' | 'Snapshot' | 'Execute' | 'Verify' | 'Journal';
  status: 'ok' | 'fail' | 'blocked';
  detail: string;
  at: string;
}

export type JournalStatus =
  | 'OK'
  | 'ROLLED_BACK'
  | 'FAILED_VERIFICATION'
  | 'BLOCKED_THERMAL'
  | 'BLOCKED_PRIVILEGE'
  | 'BLOCKED_ALLOWLIST'
  | 'RISK_OVERRIDE';

export interface EncryptedPayload {
  ivB64: string;
  ciphertextB64: string;
  aad: string;
}

export type ProbeStatus =
  | 'NOT_APPLICABLE'
  | 'APPLIED_NO_PROBE'
  | 'VERIFIED_WITH_PROBE'
  | 'PROBE_FAILED';

export interface JournalEntry {
  id: StringOrEmpty;
  seq: number;
  timestamp: string;
  action: string;
  moduleId: string;
  command: string;
  risk: RiskLevel;
  status: JournalStatus;
  probeStatus?: ProbeStatus;
  exitCode?: number;
  reversible: boolean;
  rolledBack: boolean;
  keyPath?: string;
  beforeValue?: unknown;
  afterValue?: unknown;
  diagnosticDetail?: string;
  snapshotLabel: string;
  steps: JournalStepTrace[];
  prevHash: string;
  hash: string;
  encrypted: EncryptedPayload;
}

type StringOrEmpty = string;

export interface AtlasModuleSpec {
  id: string;
  version: string;
  title: string;
  category: string;
  description: string;
  requiresUid2000: boolean;
  readOnlyFallback: boolean;
  reversible: boolean;
  thermalLevel: ThermalZone;
  preconditions: string[];
  snapshotKeys: string[];
  rollbackStrategy: string;
  experimental: boolean;
  risk: RiskLevel;
  enabled: boolean;
  revoked?: boolean;
  installed?: boolean;
  updateAvailable?: boolean;
  note?: string;
}

export type ResolutionScalePercent = 100 | 85 | 75;
export type CrosshairStyle = 'dot' | 'cross' | 'circle';

export interface CrosshairConfig {
  enabled: boolean;
  style: CrosshairStyle;
  colorHex: string;
  sizeDp: number;
}

export interface DisplayScalePlan {
  widthPx: number;
  heightPx: number;
  dpi: number;
  percent: ResolutionScalePercent;
  wmSizeCommand: string;
  wmDensityCommand: string;
}

export interface ApexEngineConfig {
  zeroTouchEnabled: boolean;
  userServiceBound: boolean;
  overlayEnabled: boolean;
  overlayLiveVisible: boolean;
  firewallActive: boolean;
  oledPixelShiftEnabled: boolean;
  wifiLowLatencyEnabled: boolean;
  dndPolicyInGameEnabled: boolean;
  preferNativeGameOverlay: boolean;
  crosshair: CrosshairConfig;
  firewallPackages: string[];
  hibernationPackages: string[];
  overlayAnchorX?: number;
  overlayAnchorY?: number;
  overlayOpacity?: number;
  overlayScale?: number;
  overlayCollapsed?: boolean;
  overlayDisplayMode?: 'minimal' | 'compact' | 'expanded';
  overlaySnapEdges?: boolean;
}

export interface GameEntry {
  id: string;
  name: string;
  packageName: string;
  region: string;
  category: string;
  isCustom?: boolean;
  installed: boolean;
  mode: GameMode;
  targetFps: number;
  downscaleFactor?: number;
  targetHz: RefreshMode;
  resolutionPercent?: ResolutionScalePercent;
  autoOverlay?: boolean;
  autoFirewall?: boolean;
  useGameOverlay?: boolean;
  aotCompiledMode?: 'speed-profile' | 'everything';
  artCompiled: boolean;
  lastGfxReport?: string;
}

export interface GameSessionSnapshot {
  active: boolean;
  packageName: string;
  gameName: string;
  prevAnimationScale: AnimationScale;
  prevDndActive: boolean;
  prevFixedPerformance: boolean;
  prevWmSizeOverride?: string | null;
  prevWmDensity?: number | null;
  prevMasterSync?: boolean;
  prevRefreshMode?: RefreshMode;
  overlayActive?: boolean;
  firewallActive?: boolean;
  thermalDegraded?: boolean;
  usedGameOverlay?: boolean;
  wifiLockHeld?: boolean;
  startedAtIso: string;
}

export interface AuditedPackage {
  id: string;
  label: string;
  packageName: string;
  category: 'social' | 'system' | 'comms' | 'browser' | 'utility' | 'tracker';
  critical: boolean;
  permissions: string[];
  sensorsUsed: string[];
  trackersCount: number;
  hasBootCompleted: boolean;
  bootContained: boolean;
  standbyBucket: StandbyBucket;
  bgRestricted: boolean;
  frozen: boolean;
  dozeWhitelisted: boolean;
  wakeLocksPerHour: number;
}

export interface TriggerRule {
  id: string;
  name: string;
  enabled: boolean;
  metric: 'battery' | 'charging' | 'temp' | 'night';
  operator: '<=' | '>=' | '==';
  threshold: string;
  actionLabel: string;
  command: string;
  hysteresisSec: number;
  cooldownMin: number;
  lastTriggeredAt: string | null;
}

export interface LocalModelSpec {
  id: string;
  name: string;
  runtime: 'Reglas deterministas + histéresis' | 'LiteRT / GGUF opcional';
  quantization: string;
  sizeLabel: string;
  minRamGb: number;
  license: string;
  sha256: string;
  installed: boolean;
}

export type AiProviderKind = 'local' | 'gemini' | 'groq' | 'openai_compatible';

export interface AiChatMessage {
  id: string;
  role: 'user' | 'local' | 'online';
  text: string;
  at: string;
  model?: string;
  provider?: AiProviderKind;
  attachedFileName?: string;
  error?: string;
  streaming?: boolean;
  sourceKind?: 'INTERNAL_TOOL' | 'WEB_SEARCH' | 'MODEL_KNOWLEDGE' | 'LOCAL_HONEST';
  citations?: { title: string; url: string }[];
  dataTimestampLabel?: string;
}

export interface AiConversationThread {
  id: string;
  title: string;
  createdAt: string;
  updatedAt: string;
  messages: AiChatMessage[];
}

export interface OnlineAiConfig {
  provider: AiProviderKind;
  model: string;
  baseUrl: string;
  modelCustomized?: boolean;
  enableWebSearchGrounding?: boolean;
}

export interface FrozenAppRecord {
  packageName: string;
  label: string;
  frozenAtIso: string;
  bridgeUsed: string;
  method: string;
  verified: boolean;
}

export type StorageSafetyClass = 'SAFE_CLEAN' | 'MANUAL_REVIEW' | 'PERSONAL_PROTECTED';

export interface AiFeedbackWeights {
  battery: number;
  thermal: number;
  storage: number;
  privacy: number;
  performance: number;
  helpfulCount: number;
  dismissedCount: number;
}

export interface DeviceTelemetry {
  tempC: number | null;
  batteryPct: number | null;
  charging: boolean | null;
  ramUsedGb: number | null;
  ramTotalGb: number | null;
  storageUsedGb: number | null;
  storageTotalGb: number | null;
  networkLabel: string;
  isBrowserBatteryReal: boolean;
  isBrowserRamReal?: boolean;
  isBrowserStorageReal?: boolean;
  isSimulatedTemp?: boolean;
}

export interface AtlasState {
  version: number;
  locale: Locale;
  uxMode: UxMode;
  darkModePreference: DarkModePreference;
  theme: ThemeConfig;
  customThemes: CustomTheme[];
  privilegeMode: PrivilegeMode;
  hasWriteSecureSettings: boolean;
  activeProfileId: string;
  preferredAnimationScale: AnimationScale | null;
  exitProfileSnapshot: ProfileSnapshot | null;
  profiles: AtlasProfile[];
  settings: ToolSettings;
  telemetry: DeviceTelemetry;
  modules: AtlasModuleSpec[];
  communitySources: string[];
  allowlist: AllowlistRule[];
  blacklist: BlacklistEntry[];
  games: GameEntry[];
  packages: AuditedPackage[];
  triggers: TriggerRule[];
  automationsPaused: boolean;
  journal: JournalEntry[];
  simulateVerifyFailure: boolean;
  autonomyLevel: AutonomyLevel;
  localModels: LocalModelSpec[];
  aiMessages: AiChatMessage[];
  aiConversations?: AiConversationThread[];
  activeAiConversationId?: string;
  onlineAiConfig?: OnlineAiConfig;
  aiWeights: AiFeedbackWeights;
  updateChannel: UpdateChannel;
  lastBackupAt: string | null;
  autoBackupEnabled: boolean;
  safeModeActive: boolean;
  favoriteFeatureIds: string[];
  activeGameSession: GameSessionSnapshot | null;
  apexConfig: ApexEngineConfig;
  v4Palette?: V4ThemePalette;
  useV4ExpressiveTheme?: boolean;
  activeCustomThemeId?: string | null;
  oledBlackEnabled?: boolean;
  highContrastEnabled?: boolean;
  uiDensity?: UiDensity;
  uiScale?: number;
  dailyPhrasesEnabled?: boolean;
  launcherIconId?: LauncherIconId;
  adaptiveAccentEnabled?: boolean;
  aiAutonomyMode?: AgentAutonomyMode;
  installedStoreModuleIds?: string[];
  frozenAppRecords?: FrozenAppRecord[];
  sessionBenchmarks?: SessionBenchmark[];
  contextualRules?: ContextualRule[];
  heavyTasksPausedByThermal?: boolean;
  lilithActionLog?: import('../core/lilithTools').LilithToolAuditEntry[];
  lilithLowRiskAutoApproveToolIds?: string[];
  lilithAdaptiveProfile?: import('../core/lilithAdaptiveProfile').LilithAdaptiveProfileState;
}

export type V4ThemePalette = 'apex_cyber' | 'emerald_pulse' | 'solar_flare' | 'monochrome_pro';
export type AgentAutonomyMode = 'copiloto_seguro' | 'piloto_inteligente' | 'guardian_ai';

export interface StoreModuleSpec {
  id: string;
  version: string;
  title: string;
  category: string;
  description: string;
  author?: string;
  requiresUid2000: boolean;
  readOnlyFallback: boolean;
  reversible: boolean;
  thermalLevel: string;
  experimental: boolean;
  preconditions: string[];
  snapshotKeys: string[];
  rollbackStrategy: string;
  commands: string[];
  tags: string[];
  sha256: string;
  actionKey?: string;
  riskLevel?: string;
  requiredBridge?: string;
  beginnerSummary?: string;
  advancedDetail?: string;
}

export interface SessionBenchmark {
  id: string;
  packageName: string;
  gameName: string;
  startedAtIso: string;
  durationSec: number;
  avgFps: number;
  onePercentLowFps: number;
  startTempC: number;
  peakTempC: number;
  batteryStartPct: number;
  batteryEndPct: number;
  profileUsed: string;
}

export interface ContextualRule {
  id: string;
  name: string;
  trigger: 'power_connected' | 'power_disconnected' | 'package_replaced';
  enabled: boolean;
  actionProfileId?: string;
  autoAotSpeedProfile?: boolean;
  note: string;
}

