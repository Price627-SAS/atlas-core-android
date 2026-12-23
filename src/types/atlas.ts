export type NavSection =
  | 'inicio'
  | 'juegos'
  | 'herramientas'
  | 'modulos'
  | 'auditoria'
  | 'diario'
  | 'ia'
  | 'sistema';

export type Locale = 'es' | 'en';

export type RiskLevel = 'Seguro' | 'Avanzado' | 'Experto' | 'Riesgo';

export type PrivilegeMode = 'shizuku' | 'axmanager' | 'none';

export type ThermalZone = 'normal' | 'caution' | 'critical';

export type ThemePresetId =
  | 'sinfonia'
  | 'claro'
  | 'carbon'
  | 'lab'
  | 'candy'
  | 'material-you'
  | 'amoled'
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
export type RefreshMode = '60' | '120' | 'LTPO';
export type GameMode = 'standard' | 'performance' | 'battery';
export type StandbyBucket = 'active' | 'working_set' | 'frequent' | 'rare' | 'restricted';
export type AutonomyLevel = 'propose' | 'safe' | 'plan' | 'allowlist';
export type UpdateChannel = 'Canary' | 'Alfa' | 'Beta' | 'Estable';

export interface ToolSettings {
  animationScale: AnimationScale;
  privateDnsHost: string;
  privateDnsProtected: boolean;
  alwaysOnDisplay: boolean;
  windowBlur: boolean;
  wifiScanThrottling: boolean;
  bleScanDisabled: boolean;
  warmLight: boolean;
  showTouches: boolean;
  dndEnabled: boolean;
  fixedPerformance: boolean;
  refreshMode: RefreshMode;
  resolutionScale: '100%' | '85%' | '75%';
  safeCacheLastCleaned: string | null;
  lastFstrim: string | null;
  touchHighSensitivity: boolean;
  hapticsEnabled: boolean;
}

export interface ProfileSnapshot {
  animationScale: AnimationScale;
  refreshMode: RefreshMode;
  windowBlur: boolean;
  dndEnabled: boolean;
  fixedPerformance: boolean;
  wifiScanThrottling: boolean;
  warmLight: boolean;
  alwaysOnDisplay: boolean;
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

export interface JournalEntry {
  id: string;
  seq: number;
  timestamp: string;
  action: string;
  moduleId: string;
  command: string;
  risk: RiskLevel;
  status: JournalStatus;
  reversible: boolean;
  rolledBack: boolean;
  keyPath?: string;
  beforeValue?: unknown;
  afterValue?: unknown;
  snapshotLabel: string;
  steps: JournalStepTrace[];
  prevHash: string;
  hash: string;
  encrypted: EncryptedPayload;
}

export interface AtlasModuleSpec {
  id: string;
  version: string;
  title: string;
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
  note?: string;
}

export interface DownloadableModule {
  id: string;
  name: string;
  version: string;
  sourceUrl: string;
  compat: string;
  signer: string;
  publicKeyFingerprint: string;
  sha256: string;
  verified: boolean;
  installed: boolean;
  revoked: boolean;
  description: string;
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
  renderScale: number;
  targetHz: RefreshMode | '90';
  dndOnLaunch: boolean;
  artCompiled: boolean;
  angleExperimental: boolean;
  frozenBgPackages: string[];
}

export interface CrosshairConfig {
  enabled: boolean;
  style: 'dot' | 'cross' | 'ring';
  size: number;
  opacity: number;
  color: string;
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
  wakeLocksPerHour: number;
}

export interface TriggerRule {
  id: string;
  name: string;
  enabled: boolean;
  metric: 'battery' | 'charging' | 'temp' | 'network' | 'dns';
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
  runtime: 'LiteRT / MediaPipe' | 'llama.cpp';
  quantization: string;
  sizeGb: number;
  minRamGb: number;
  license: string;
  sha256: string;
  downloaded: boolean;
  maxThreads: number;
  idleUnloadMin: number;
}

export interface AiChatMessage {
  id: string;
  role: 'user' | 'local' | 'online';
  text: string;
  at: string;
  model?: string;
}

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
  tempC: number;
  batteryPct: number;
  charging: boolean;
  ramUsedGb: number;
  ramTotalGb: number;
  storageUsedGb: number;
  storageTotalGb: number;
  networkLabel: string;
  duplicateFilesMb: number;
  reclaimableCacheMb: number;
  batteryHealthNote: string;
  isBrowserBatteryReal: boolean;
}

export interface AtlasState {
  version: number;
  locale: Locale;
  theme: ThemeConfig;
  customThemes: CustomTheme[];
  privilegeMode: PrivilegeMode;
  activeProfileId: string;
  exitProfileSnapshot: ProfileSnapshot | null;
  profiles: AtlasProfile[];
  settings: ToolSettings;
  telemetry: DeviceTelemetry;
  modules: AtlasModuleSpec[];
  downloadableModules: DownloadableModule[];
  communitySources: string[];
  allowlist: AllowlistRule[];
  blacklist: BlacklistEntry[];
  games: GameEntry[];
  crosshair: CrosshairConfig;
  packages: AuditedPackage[];
  triggers: TriggerRule[];
  journal: JournalEntry[];
  simulateVerifyFailure: boolean;
  autonomyLevel: AutonomyLevel;
  localModels: LocalModelSpec[];
  aiMessages: AiChatMessage[];
  aiWeights: AiFeedbackWeights;
  updateChannel: UpdateChannel;
  lastBackupAt: string | null;
  autoBackupEnabled: boolean;
  safeModeActive: boolean;
  checklistDoneIds: string[];
  savedMacros: { id: string; name: string; description: string; steps: string[] }[];
}
