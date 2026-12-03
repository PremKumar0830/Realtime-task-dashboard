export type TaskStatus =
  | 'PENDING'
  | 'RUNNING'
  | 'COMPLETED'
  | 'RETRY_SCHEDULED'
  | 'DEAD_LETTER'
  | 'CANCELLED';

export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export type TaskType =
  | 'DATA_SYNC'
  | 'REPORT_GENERATION'
  | 'EMAIL_DISPATCH'
  | 'PAYMENT_RECONCILIATION'
  | 'CACHE_WARMUP';

export interface TaskItem {
  id: number;
  title: string;
  description?: string;
  taskType: TaskType;
  status: TaskStatus;
  priority: TaskPriority;
  payload?: string;
  retryCount: number;
  maxRetries: number;
  workerId?: string;
  errorCode?: string;
  errorMessage?: string;
  scheduledAt: string;
  startedAt?: string;
  completedAt?: string;
  createdAt: string;
  updatedAt: string;
}

export interface CreateTaskPayload {
  title: string;
  description?: string;
  taskType: TaskType;
  priority: TaskPriority;
  payload?: string;
  maxRetries: number;
}

export interface TaskUpdateEvent {
  eventType: string;
  task: TaskItem;
  timestamp: string;
}

export interface NotificationEvent {
  id: string;
  taskId: number;
  severity: 'INFO' | 'SUCCESS' | 'WARNING' | 'ERROR';
  title: string;
  message: string;
  timestamp: string;
}

export interface DashboardMetrics {
  totalTasks: number;
  pendingTasks: number;
  runningTasks: number;
  completedTasks: number;
  retryScheduledTasks: number;
  deadLetterTasks: number;
  cancelledTasks: number;
  successRate: number;
}

export interface TaskExecutionLog {
  id: number;
  taskId: number;
  attemptNumber: number;
  workerId: string;
  outcome: string;
  message: string;
  durationMs: number;
  executedAt: string;
}
