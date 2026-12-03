import { Component, EventEmitter, Input, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { TaskItem, TaskPriority, TaskStatus, TaskType } from '../../models/task.model';

@Component({
  selector: 'app-task-table',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="bg-white border border-zinc-200/90 rounded-lg shadow-[0_1px_2px_rgba(0,0,0,0.03)] overflow-hidden">
      <div class="overflow-x-auto">
        <table class="w-full text-left border-collapse">
          <thead>
            <tr class="border-b border-zinc-200 bg-zinc-50/75 text-[11px] font-medium uppercase tracking-wider text-zinc-500">
              <th class="px-4 py-2.5">Job</th>
              <th class="px-4 py-2.5">Type</th>
              <th class="px-4 py-2.5">Priority</th>
              <th class="px-4 py-2.5">Status</th>
              <th class="px-4 py-2.5">Attempts</th>
              <th class="px-4 py-2.5">Worker</th>
              <th class="px-4 py-2.5">Updated</th>
              <th class="px-4 py-2.5 text-right">Actions</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-zinc-100 text-[13px]">
            @for (task of tasks; track task.id) {
              <tr
                (click)="inspectLogs.emit(task)"
                class="group hover:bg-zinc-50/90 transition-colors cursor-pointer">
                <td class="px-4 py-3 max-w-xs">
                  <div class="flex items-center gap-2">
                    <span class="font-mono text-xs text-zinc-400 tabular-nums">#{{ task.id }}</span>
                    <span class="font-medium text-zinc-900 truncate">{{ task.title }}</span>
                  </div>
                  @if (task.errorMessage) {
                    <p
                      class="mt-0.5 text-xs text-red-600 truncate font-mono"
                      [title]="task.errorCode + ': ' + task.errorMessage">
                      {{ task.errorCode }} — {{ task.errorMessage }}
                    </p>
                  }
                </td>

                <td class="px-4 py-3 text-xs text-zinc-600 whitespace-nowrap">
                  {{ formatTaskType(task.taskType) }}
                </td>

                <td class="px-4 py-3 whitespace-nowrap">
                  <span
                    class="inline-flex items-center gap-1.5 text-xs font-medium"
                    [ngClass]="{
                      'text-red-700': task.priority === 'CRITICAL',
                      'text-amber-700': task.priority === 'HIGH',
                      'text-zinc-700': task.priority === 'MEDIUM',
                      'text-zinc-400': task.priority === 'LOW'
                    }">
                    <span
                      class="h-1.5 w-1.5 rounded-full"
                      [ngClass]="{
                        'bg-red-500': task.priority === 'CRITICAL',
                        'bg-amber-500': task.priority === 'HIGH',
                        'bg-zinc-400': task.priority === 'MEDIUM',
                        'bg-zinc-300': task.priority === 'LOW'
                      }"></span>
                    {{ formatPriority(task.priority) }}
                  </span>
                </td>

                <td class="px-4 py-3 whitespace-nowrap">
                  <span
                    class="inline-flex items-center gap-1.5 rounded-md border px-2 py-0.5 text-xs font-medium"
                    [ngClass]="{
                      'bg-emerald-50 border-emerald-200/80 text-emerald-700': task.status === 'COMPLETED',
                      'bg-blue-50 border-blue-200/80 text-blue-700': task.status === 'RUNNING',
                      'bg-amber-50 border-amber-200/80 text-amber-800': task.status === 'PENDING' || task.status === 'RETRY_SCHEDULED',
                      'bg-red-50 border-red-200/80 text-red-700': task.status === 'DEAD_LETTER',
                      'bg-zinc-100 border-zinc-200 text-zinc-600': task.status === 'CANCELLED'
                    }">
                    <span
                      class="h-1.5 w-1.5 rounded-full"
                      [ngClass]="{
                        'bg-emerald-500': task.status === 'COMPLETED',
                        'bg-blue-500 animate-pulse': task.status === 'RUNNING',
                        'bg-amber-500': task.status === 'PENDING' || task.status === 'RETRY_SCHEDULED',
                        'bg-red-500': task.status === 'DEAD_LETTER',
                        'bg-zinc-400': task.status === 'CANCELLED'
                      }"></span>
                    {{ formatStatus(task.status) }}
                  </span>
                </td>

                <td class="px-4 py-3 font-mono text-xs text-zinc-600 tabular-nums whitespace-nowrap">
                  {{ task.retryCount }}/{{ task.maxRetries }}
                </td>

                <td class="px-4 py-3 font-mono text-xs text-zinc-500 whitespace-nowrap">
                  {{ task.workerId || '—' }}
                </td>

                <td class="px-4 py-3 text-xs text-zinc-500 tabular-nums whitespace-nowrap">
                  {{ task.updatedAt | date:'HH:mm:ss' }}
                </td>

                <td
                  class="px-4 py-3 text-right whitespace-nowrap space-x-1.5"
                  (click)="$event.stopPropagation()">
                  @if (task.status === 'DEAD_LETTER' || task.status === 'CANCELLED') {
                    <button
                      (click)="retry.emit(task.id)"
                      class="rounded-md border border-zinc-200 bg-white px-2 py-1 text-xs font-medium text-zinc-700 hover:bg-zinc-50 hover:border-zinc-300">
                      Retry
                    </button>
                  }
                  @if (task.status === 'PENDING' || task.status === 'RETRY_SCHEDULED') {
                    <button
                      (click)="cancel.emit(task.id)"
                      class="rounded-md border border-zinc-200 bg-white px-2 py-1 text-xs font-medium text-red-600 hover:bg-red-50 hover:border-red-200">
                      Cancel
                    </button>
                  }
                  <button
                    (click)="inspectLogs.emit(task)"
                    class="rounded-md px-2 py-1 text-xs font-medium text-zinc-500 hover:text-zinc-900 hover:bg-zinc-100">
                    Inspect
                  </button>
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="8" class="px-6 py-14 text-center">
                  <div class="mx-auto max-w-xs">
                    <p class="text-sm font-medium text-zinc-900">No jobs in this view</p>
                    <p class="mt-1 text-xs text-zinc-500">
                      Enqueue a new task or run a sample batch to watch workers claim and process jobs live.
                    </p>
                  </div>
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </div>
  `
})
export class TaskTableComponent {
  @Input() tasks: TaskItem[] = [];
  @Output() retry = new EventEmitter<number>();
  @Output() cancel = new EventEmitter<number>();
  @Output() inspectLogs = new EventEmitter<TaskItem>();

  formatStatus(status: TaskStatus): string {
    const map: Record<TaskStatus, string> = {
      PENDING: 'Queued',
      RUNNING: 'Running',
      RETRY_SCHEDULED: 'Retrying',
      COMPLETED: 'Completed',
      DEAD_LETTER: 'Dead letter',
      CANCELLED: 'Cancelled'
    };
    return map[status] ?? status;
  }

  formatPriority(priority: TaskPriority): string {
    return priority.charAt(0) + priority.slice(1).toLowerCase();
  }

  formatTaskType(type: TaskType): string {
    const map: Record<TaskType, string> = {
      DATA_SYNC: 'Data sync',
      REPORT_GENERATION: 'Report generation',
      EMAIL_DISPATCH: 'Email dispatch',
      PAYMENT_RECONCILIATION: 'Payment recon',
      CACHE_WARMUP: 'Cache warmup'
    };
    return map[type] ?? type;
  }
}
