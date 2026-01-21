import axios from 'axios';
import { EM, TimelineConfig, LiveStatus, ModelStatus } from './types';

const API_BASE_URL = '/api';

export interface ChatResult {
  response: string;
  sessionId: string;
  config?: Partial<TimelineConfig>;
}

export const timelineApi = {
  getAllEMs: async (): Promise<EM[]> => {
    const response = await axios.get(`${API_BASE_URL}/timeline/ems`);
    return response.data;
  },

  chat: async (message: string, sessionId?: string): Promise<ChatResult> => {
    console.log('[DEBUG] api.chat called with:', { message, sessionId });
    try {
      const response = await axios.post(`${API_BASE_URL}/ai/chat`, { message, sessionId });
      console.log('[DEBUG] api.chat response:', response.data);
      return {
        response: response.data.response,
        sessionId: response.data.sessionId,
        config: response.data.config || undefined,
      };
    } catch (error) {
      console.error('[DEBUG] api.chat ERROR:', error);
      throw error;
    }
  },

  clearChatSession: async (sessionId: string): Promise<void> => {
    await axios.delete(`${API_BASE_URL}/ai/chat/session/${sessionId}`);
  },
};

// Live Feed API
export const liveApi = {
  start: async (): Promise<LiveStatus> => {
    const response = await axios.post(`${API_BASE_URL}/timeline/live/start`);
    return response.data;
  },

  stop: async (): Promise<LiveStatus> => {
    const response = await axios.post(`${API_BASE_URL}/timeline/live/stop`);
    return response.data;
  },

  reset: async (): Promise<LiveStatus> => {
    const response = await axios.post(`${API_BASE_URL}/timeline/live/reset`);
    return response.data;
  },

  getStatus: async (): Promise<LiveStatus> => {
    const response = await axios.get(`${API_BASE_URL}/timeline/live/status`);
    return response.data;
  },

  setSpeed: async (multiplier: number): Promise<LiveStatus> => {
    const response = await axios.put(`${API_BASE_URL}/timeline/live/speed`, null, {
      params: { multiplier },
    });
    return response.data;
  },

  // SSE stream URL for EventSource
  streamUrl: `${API_BASE_URL}/timeline/live/stream`,
};

// Model API
export const modelApi = {
  getStatus: async (): Promise<ModelStatus> => {
    const response = await axios.get(`${API_BASE_URL}/models`);
    return response.data;
  },

  selectModel: async (modelId: string): Promise<ModelStatus> => {
    const response = await axios.post(`${API_BASE_URL}/models/select`, { modelId });
    return response.data;
  },

  refreshModels: async (): Promise<ModelStatus> => {
    const response = await axios.post(`${API_BASE_URL}/models/refresh`);
    return response.data;
  },
};
