import axios from 'axios';
import { Entity } from './types';

const API_BASE_URL = '/api';

export const timelineApi = {
  getAllEntities: async (): Promise<Entity[]> => {
    const response = await axios.get(`${API_BASE_URL}/timeline/entities`);
    return response.data;
  },

  chat: async (message: string): Promise<string> => {
    const response = await axios.post(`${API_BASE_URL}/ai/chat`, { message });
    return response.data.response;
  },

  generateUI: async (prompt: string): Promise<string> => {
    const response = await axios.post(`${API_BASE_URL}/ai/generate-ui`, { prompt });
    return response.data.content;
  },
};

// Alias for convenience
export const api = timelineApi;
