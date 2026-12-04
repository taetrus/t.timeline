export interface EM {
  id: number;
  name: string;
  startTime: string | null;
  endTime: string | null;
  sms: SM[];
}

export interface SM {
  id: number;
  emId: number;
  name: string;
  startTime: string;
  endTime: string | null; // null while the SM is running
  cms: CM[];
}

export interface CM {
  id: number;
  smId: number;
  name: string;
  startTime: string;
  endTime: string | null; // null while the CM is running
}

/** The item the operator selected on the timeline, in the ledger, or from a chat reply. */
export type Selection = { kind: 'em' | 'sm' | 'cm'; id: number } | null;

export interface ChatMessage {
  role: 'user' | 'assistant';
  content: string;
}

// Speech-to-Text Types

export interface SpeechSettings {
  autoSendAfterTranscription: boolean;
  language: 'tr' | 'en';
}

export interface TranscriptionResult {
  text: string | null;
  success: boolean;
  error: string | null;
}

export interface SpeechHealthResponse {
  available: boolean;
  message: string;
}

export type RecordingState = 'idle' | 'recording' | 'transcribing';

// Live Feed Types

export type LiveEventType =
  | 'EM_CREATED'
  | 'EM_UPDATED'
  | 'SM_CREATED'
  | 'SM_UPDATED'
  | 'CM_CREATED'
  | 'CM_UPDATED'
  | 'GENERATION_STARTED'
  | 'GENERATION_STOPPED'
  | 'GENERATION_RESET';

export interface LiveEvent {
  type: LiveEventType;
  data: EM | SM | CM | { speedMultiplier?: number } | null;
}

export interface LiveStatus {
  running: boolean;
  speedMultiplier: number;
  generatedEMCount: number;
  currentEMId: number | null;
  currentSMId: number | null;
  currentCMId: number | null;
}

// Timeline Configuration Types for AI-driven visualization control

export interface TimelineConfig {
  display: DisplayConfig;
  features: FeatureConfig;
  filter: FilterConfig;
  zoom: ZoomConfig;
  highlight: HighlightConfig;
}

export interface DisplayConfig {
  emHeight: number;
  smHeight: number;
  cmHeight: number;
  emColor: string;
  smColor: string;
  cmColor: string;
  showLabels: boolean;
  showTicks: boolean;
  tickMode: 'auto' | 'major' | 'minor' | 'none';
}

export interface FeatureConfig {
  zoomEnabled: boolean;
  filterEnabled: boolean;
  tooltipEnabled: boolean;
  markerEnabled: boolean;
  panEnabled: boolean;
}

export interface FilterConfig {
  emIds: number[] | null;  // null = show all
  smIds: number[] | null;
  cmIds: number[] | null;
  emNames: string[] | null;  // Filter by name pattern
  timeRange: TimeRange | null;
}

export interface ZoomConfig {
  level: number;  // 1.0 = 100%, 2.0 = 200% zoom
  centerTime: string | null;  // ISO timestamp to center on
  timeRange: TimeRange | null;  // Specific range to show
}

export interface TimeRange {
  start: string;  // ISO timestamp
  end: string;
}

export interface HighlightConfig {
  emIds: number[];
  smIds: number[];
  cmIds: number[];
  highlightColor: string;
  dimOpacity: number;  // Opacity for non-highlighted items (0-1)
}

// Model Selection Types

export interface AvailableModel {
  id: string;
  name: string;
  isFree: boolean;
  supportsTools: boolean;
}

export interface ModelStatus {
  currentModel: string;
  provider: 'openrouter' | 'lmstudio';
  availableModels: AvailableModel[];
}

// Default configuration. Colors follow the Railway Timetable palette in index.css;
// the AI display-config tools may override them per request.
/**
 * Display values the backend sends when the AI did not set them
 * (TimelineConfigDTO.DisplayConfig.defaults()). Every config tool includes them,
 * so the frontend treats a matching value as "not set" and keeps its own palette.
 */
export const BACKEND_DISPLAY_DEFAULTS: Partial<DisplayConfig> = {
  emHeight: 30,
  smHeight: 20,
  cmHeight: 14,
  emColor: '#4a90d9',
  smColor: '#7fb069',
  cmColor: '#e07b53',
  showLabels: true,
  showTicks: true,
  tickMode: 'auto',
};

/** Highlight colour the backend fills in when the AI names none (TimelineConfigTools). */
export const BACKEND_HIGHLIGHT_DEFAULT = '#ffcc00';

/**
 * Drops values that only echo backend defaults, so the timetable palette stays:
 * display values equal to DisplayConfig.defaults(), and the default yellow highlight
 * (yellow means "running" on this board; the frontend highlight is cream).
 */
export const withoutBackendDefaults = (input: Partial<TimelineConfig>): Partial<TimelineConfig> => {
  let config = input;
  if (config.highlight && config.highlight.highlightColor?.toLowerCase() === BACKEND_HIGHLIGHT_DEFAULT) {
    const { highlightColor: _default, ...highlight } = config.highlight;
    config = { ...config, highlight: highlight as HighlightConfig };
  }
  if (!config.display) return config;
  const display = Object.fromEntries(
    Object.entries(config.display).filter(
      ([key, value]) => value !== null && BACKEND_DISPLAY_DEFAULTS[key as keyof DisplayConfig] !== value
    )
  ) as Partial<DisplayConfig>;
  const { display: _dropped, ...rest } = config;
  return Object.keys(display).length > 0 ? { ...rest, display: display as DisplayConfig } : rest;
};

export const DEFAULT_TIMELINE_CONFIG: TimelineConfig = {
  display: {
    emHeight: 30,
    smHeight: 18,
    cmHeight: 4,
    emColor: '#efe6d2',   // Cream (EM name)
    smColor: '#253252',   // Slate (completed SM); running SMs use signal yellow
    cmColor: '#3a4a6e',   // Lighter slate (completed CM)
    showLabels: true,
    showTicks: true,
    tickMode: 'auto',
  },
  features: {
    zoomEnabled: true,
    filterEnabled: true,
    tooltipEnabled: true,
    markerEnabled: true,
    panEnabled: false,
  },
  filter: {
    emIds: null,
    smIds: null,
    cmIds: null,
    emNames: null,
    timeRange: null,
  },
  zoom: {
    level: 1.0,
    centerTime: null,
    timeRange: null,
  },
  highlight: {
    emIds: [],
    smIds: [],
    cmIds: [],
    highlightColor: '#efe6d2', // Cream outline
    dimOpacity: 0.3,
  },
};
