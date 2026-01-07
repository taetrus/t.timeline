import axios from 'axios';
import { Entity, TimelineConfig } from './types';

const API_BASE_URL = '/api';

export interface ChatResult {
  response: string;
  sessionId: string;
  config?: Partial<TimelineConfig>;
}

export const timelineApi = {
  getAllEntities: async (): Promise<Entity[]> => {
    const response = await axios.get(`${API_BASE_URL}/timeline/entities`);
    return response.data;
  },

  chat: async (message: string, sessionId?: string): Promise<ChatResult> => {
    const response = await axios.post(`${API_BASE_URL}/ai/chat`, { message, sessionId });
    return {
      response: response.data.response,
      sessionId: response.data.sessionId,
      config: response.data.config || undefined,
    };
  },

  clearChatSession: async (sessionId: string): Promise<void> => {
    await axios.delete(`${API_BASE_URL}/ai/chat/session/${sessionId}`);
  },
};
