export interface Entity {
  id: number;
  name: string;
  startTime: string | null;
  endTime: string | null;
  stateMachines: StateMachine[];
}

export interface StateMachine {
  id: number;
  entityId: number;
  name: string;
  startTime: string;
  endTime: string;
  concurrentModes: ConcurrentMode[];
}

export interface ConcurrentMode {
  id: number;
  stateMachineId: number;
  name: string;
  startTime: string;
  endTime: string;
}

export interface ChatMessage {
  role: 'user' | 'assistant';
  content: string;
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
  entityHeight: number;
  smHeight: number;
  cmHeight: number;
  entityColor: string;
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
  entityIds: number[] | null;  // null = show all
  smIds: number[] | null;
  cmIds: number[] | null;
  entityNames: string[] | null;  // Filter by name pattern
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
  entityIds: number[];
  smIds: number[];
  cmIds: number[];
  highlightColor: string;
  dimOpacity: number;  // Opacity for non-highlighted items (0-1)
}

// Default configuration - Dark theme with amber accents
export const DEFAULT_TIMELINE_CONFIG: TimelineConfig = {
  display: {
    entityHeight: 30,
    smHeight: 20,
    cmHeight: 14,
    entityColor: '#F5A623',   // Bright amber
    smColor: '#F5A623',       // Bright amber (matches accent)
    cmColor: '#C4851C',       // Darker amber (visual distinction)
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
    entityIds: null,
    smIds: null,
    cmIds: null,
    entityNames: null,
    timeRange: null,
  },
  zoom: {
    level: 1.0,
    centerTime: null,
    timeRange: null,
  },
  highlight: {
    entityIds: [],
    smIds: [],
    cmIds: [],
    highlightColor: '#FFB83D', // Hover amber
    dimOpacity: 0.3,
  },
};
