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
  endTime: string;
  cms: CM[];
}

export interface CM {
  id: number;
  smId: number;
  name: string;
  startTime: string;
  endTime: string;
}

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

// Default configuration - Dark theme with amber accents
export const DEFAULT_TIMELINE_CONFIG: TimelineConfig = {
  display: {
    emHeight: 30,
    smHeight: 20,
    cmHeight: 14,
    emColor: '#F5A623',   // Bright amber
    smColor: '#F5A623',   // Bright amber (matches accent)
    cmColor: '#C4851C',   // Darker amber (visual distinction)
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
    highlightColor: '#FFB83D', // Hover amber
    dimOpacity: 0.3,
  },
};
