import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { TaskApiService } from './services/task-api.service';
import { ConnectionState, TaskWebSocketService } from './services/task-websocket.service';
import {
  CreateTaskPayload,
  DashboardMetrics,
  NotificationEvent,
  TaskExecutionLog,
  TaskItem,
  TaskPriority,
  TaskStatus
} from './models/task.model';
import { MetricsCardsComponent } from './components/metrics-cards/metrics-cards.component';
import { TaskTableComponent } from './components/task-table/task-table.component';
import { CreateTaskModalComponent } from './components/create-task-modal/create-task-modal.component';
import { NotificationToastComponent } from './components/notification-toast/notification-toast.component';

interface StatusTab {
  key: TaskStatus | 'ALL';
  label: string;
}

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    MetricsCardsComponent,
    TaskTableComponent,
    CreateTaskModalComponent,
    NotificationToastComponent
  ],
  templateUrl: './app.component.html'
})
export class AppComponent implements OnInit {
  private readonly api = inject(TaskApiService);
  private readonly ws = inject(TaskWebSocketService);
  private readonly destroyRef = inject(DestroyRef);

  tasks: TaskItem[] = [];
  selectedStatus: TaskStatus | 'ALL' = 'ALL';
  selectedPriority: TaskPriority | 'ALL' = 'ALL';
  searchQuery = '';
  connectionState: ConnectionState = 'DISCONNECTED';
  showCreateModal = false;

  selectedTaskForLogs: TaskItem | null = null;
  executionLogs: TaskExecutionLog[] = [];
  loadingLogs = false;

  notifications: NotificationEvent[] = [];

  metrics: DashboardMetrics = {
    totalTasks: 0,
    pendingTasks: 0,
    runningTasks: 0,
    completedTasks: 0,
    retryScheduledTasks: 0,
    deadLetterTasks: 0,
    cancelledTasks: 0,
    successRate: 100
  };

  readonly statusTabs: StatusTab[] = [
    { key: 'ALL', label: 'All' },
    { key: 'PENDING', label: 'Queued' },
    { key: 'RUNNING', label: 'Running' },
    { key: 'RETRY_SCHEDULED', label: 'Retrying' },
    { key: 'COMPLETED', label: 'Completed' },
    { key: 'DEAD_LETTER', label: 'Dead letter' },
    { key: 'CANCELLED', label: 'Cancelled' }
  ];

  ngOnInit(): void {
    this.loadInitialData();
    this.ws.connect();

    this.ws.connectionState$
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((state) => (this.connectionState = state));

    this.ws.taskUpdates$
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((event) => {
        this.upsertTask(event.task);
        this.recalculateMetrics();
        if (this.selectedTaskForLogs?.id === event.task.id) {
          this.selectedTaskForLogs = event.task;
          this.fetchLogs(event.task.id);
        }
      });

    this.ws.notifications$
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((note) => {
        this.notifications = [note, ...this.notifications].slice(0, 4);
        setTimeout(() => this.dismissNotification(note.id), 4500);
      });
  }

  get filteredTasks(): TaskItem[] {
    const q = this.searchQuery.trim().toLowerCase();
    return this.tasks.filter((t) => {
      if (this.selectedStatus !== 'ALL' && t.status !== this.selectedStatus) {
        return false;
      }
      if (this.selectedPriority !== 'ALL' && t.priority !== this.selectedPriority) {
        return false;
      }
      if (!q) return true;
      return (
        t.title.toLowerCase().includes(q) ||
        String(t.id).includes(q) ||
        (t.workerId?.toLowerCase().includes(q) ?? false) ||
        (t.errorCode?.toLowerCase().includes(q) ?? false)
      );
    });
  }

  getTabCount(status: TaskStatus | 'ALL'): number {
    if (status === 'ALL') return this.tasks.length;
    return this.tasks.filter((t) => t.status === status).length;
  }

  loadInitialData(): void {
    this.api.getTasks().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (data) => {
        this.tasks = data;
        this.recalculateMetrics();
      },
      error: () => {
        // Backend offline; connection badge reflects stream status
      }
    });
  }

  onCreateTask(payload: CreateTaskPayload): void {
    this.api.createTask(payload).subscribe({
      next: () => (this.showCreateModal = false)
    });
  }

  dispatchBurstDemo(): void {
    const samples: Array<{ title: string; taskType: CreateTaskPayload['taskType']; priority: TaskPriority; failTimes: number; alwaysFail: boolean; durationMs: number }> = [
      { title: 'Reconcile UPI settlements', taskType: 'PAYMENT_RECONCILIATION', priority: 'CRITICAL', failTimes: 0, alwaysFail: false, durationMs: 1400 },
      { title: 'Sync warehouse inventory', taskType: 'DATA_SYNC', priority: 'HIGH', failTimes: 0, alwaysFail: false, durationMs: 1900 },
      { title: 'Dispatch order receipts', taskType: 'EMAIL_DISPATCH', priority: 'HIGH', failTimes: 1, alwaysFail: false, durationMs: 1600 },
      { title: 'Generate daily ledger PDF', taskType: 'REPORT_GENERATION', priority: 'MEDIUM', failTimes: 0, alwaysFail: false, durationMs: 2400 },
      { title: 'Warm catalog price cache', taskType: 'CACHE_WARMUP', priority: 'LOW', failTimes: 0, alwaysFail: false, durationMs: 1200 },
      { title: 'Export webhook audit batch', taskType: 'DATA_SYNC', priority: 'MEDIUM', failTimes: 0, alwaysFail: true, durationMs: 1500 }
    ];

    for (const s of samples) {
      this.api.createTask({
        title: s.title,
        taskType: s.taskType,
        priority: s.priority,
        maxRetries: 2,
        payload: JSON.stringify({
          durationMs: s.durationMs,
          failTimes: s.failTimes,
          alwaysFail: s.alwaysFail
        })
      }).subscribe();
    }
  }

  onRetryTask(id: number): void {
    this.api.retryTask(id).subscribe();
  }

  onCancelTask(id: number): void {
    this.api.cancelTask(id).subscribe();
  }

  onInspectLogs(task: TaskItem): void {
    this.selectedTaskForLogs = task;
    this.fetchLogs(task.id);
  }

  private fetchLogs(taskId: number): void {
    this.loadingLogs = true;
    this.api.getExecutionLogs(taskId).subscribe({
      next: (logs) => {
        this.executionLogs = logs;
        this.loadingLogs = false;
      },
      error: () => (this.loadingLogs = false)
    });
  }

  dismissNotification(id: string): void {
    this.notifications = this.notifications.filter((n) => n.id !== id);
  }

  private upsertTask(updated: TaskItem): void {
    const idx = this.tasks.findIndex((t) => t.id === updated.id);
    if (idx >= 0) {
      this.tasks = [
        ...this.tasks.slice(0, idx),
        updated,
        ...this.tasks.slice(idx + 1)
      ];
    } else {
      this.tasks = [updated, ...this.tasks];
    }
  }

  private recalculateMetrics(): void {
    const count = (s: TaskStatus) => this.tasks.filter((t) => t.status === s).length;
    const completed = count('COMPLETED');
    const deadLetter = count('DEAD_LETTER');
    const terminal = completed + deadLetter;

    this.metrics = {
      totalTasks: this.tasks.length,
      pendingTasks: count('PENDING'),
      runningTasks: count('RUNNING'),
      completedTasks: completed,
      retryScheduledTasks: count('RETRY_SCHEDULED'),
      deadLetterTasks: deadLetter,
      cancelledTasks: count('CANCELLED'),
      successRate: terminal === 0 ? 100 : Math.round((completed / terminal) * 1000) / 10
    };
  }
}
