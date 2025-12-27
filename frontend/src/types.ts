export interface Entity {
  id: number;
  name: string;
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
