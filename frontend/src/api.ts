import axios from 'axios';
import { Entity, TimelineConfig } from './types';

const API_BASE_URL = '/api';

export interface ChatResult {
  response: string;
  config?: Partial<TimelineConfig>;
}

// Parse config from AI response
const parseConfigFromResponse = (response: string): { text: string; config?: Partial<TimelineConfig> } => {
  const configStartMarker = 'CONFIG_START';
  const configEndMarker = 'CONFIG_END';

  const startIndex = response.indexOf(configStartMarker);
  const endIndex = response.indexOf(configEndMarker);

  if (startIndex !== -1 && endIndex !== -1 && endIndex > startIndex) {
    const configJson = response.substring(startIndex + configStartMarker.length, endIndex).trim();
    const textBefore = response.substring(0, startIndex).trim();
    const textAfter = response.substring(endIndex + configEndMarker.length).trim();
    const text = [textBefore, textAfter].filter(Boolean).join('\n');

    try {
      const config = JSON.parse(configJson);
      return { text, config };
    } catch {
      // If JSON parsing fails, return original response
      return { text: response };
    }
  }

  return { text: response };
};

export const timelineApi = {
  getAllEntities: async (): Promise<Entity[]> => {
    const response = await axios.get(`${API_BASE_URL}/timeline/entities`);
    return response.data;
  },

  chat: async (message: string): Promise<ChatResult> => {
    const response = await axios.post(`${API_BASE_URL}/ai/chat`, { message });
    const rawResponse = response.data.response;
    const parsed = parseConfigFromResponse(rawResponse);
    return {
      response: parsed.text,
      config: parsed.config,
    };
  },
};
