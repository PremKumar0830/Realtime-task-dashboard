import { Component, EventEmitter, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CreateTaskPayload, TaskPriority, TaskType } from '../../models/task.model';

@Component({
  selector: 'app-create-task-modal',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div
      class="fixed inset-0 z-40 flex items-center justify-center bg-zinc-950/35 backdrop-blur-[1px] p-4"
      (click)="close.emit()">
      <div
        class="w-full max-w-md rounded-xl bg-white border border-zinc-200 shadow-xl overflow-hidden"
        (click)="$event.stopPropagation()">

        <div class="flex items-center justify-between px-5 py-4 border-b border-zinc-100">
          <div>
            <h2 class="text-sm font-semibold text-zinc-900">Enqueue new job</h2>
            <p class="text-xs text-zinc-500 mt-0.5">Add a background task to the default worker queue.</p>
          </div>
          <button
            type="button"
            (click)="close.emit()"
            class="rounded-md p-1 text-zinc-400 hover:text-zinc-700 hover:bg-zinc-100 text-xs">
            ✕
          </button>
        </div>

        <form (ngSubmit)="submit()" class="px-5 py-4 space-y-4">
          <div>
            <label class="block text-xs font-medium text-zinc-700 mb-1">Job title</label>
            <input
              type="text"
              [(ngModel)]="title"
              name="title"
              required
              autofocus
              placeholder="e.g. Sync Stripe invoices"
              class="w-full rounded-md bg-white border border-zinc-300 px-3 py-1.5 text-sm text-zinc-900 placeholder:text-zinc-400 focus:outline-none focus:ring-2 focus:ring-zinc-900/10 focus:border-zinc-500" />
          </div>

          <div class="grid grid-cols-2 gap-3">
            <div>
              <label class="block text-xs font-medium text-zinc-700 mb-1">Job type</label>
              <select
                [(ngModel)]="taskType"
                name="taskType"
                class="w-full rounded-md bg-white border border-zinc-300 px-2.5 py-1.5 text-sm text-zinc-900 focus:outline-none focus:ring-2 focus:ring-zinc-900/10 focus:border-zinc-500">
                <option value="DATA_SYNC">Data sync</option>
                <option value="REPORT_GENERATION">Report generation</option>
                <option value="EMAIL_DISPATCH">Email dispatch</option>
                <option value="PAYMENT_RECONCILIATION">Payment reconciliation</option>
                <option value="CACHE_WARMUP">Cache warmup</option>
              </select>
            </div>
            <div>
              <label class="block text-xs font-medium text-zinc-700 mb-1">Priority</label>
              <select
                [(ngModel)]="priority"
                name="priority"
                class="w-full rounded-md bg-white border border-zinc-300 px-2.5 py-1.5 text-sm text-zinc-900 focus:outline-none focus:ring-2 focus:ring-zinc-900/10 focus:border-zinc-500">
                <option value="CRITICAL">Critical</option>
                <option value="HIGH">High</option>
                <option value="MEDIUM">Medium</option>
                <option value="LOW">Low</option>
              </select>
            </div>
          </div>

          <div class="grid grid-cols-2 gap-3">
            <div>
              <label class="block text-xs font-medium text-zinc-700 mb-1">Max retries</label>
              <input
                type="number"
                [(ngModel)]="maxRetries"
                name="maxRetries"
                min="0"
                max="5"
                class="w-full rounded-md bg-white border border-zinc-300 px-3 py-1.5 text-sm text-zinc-900 tabular-nums focus:outline-none focus:ring-2 focus:ring-zinc-900/10 focus:border-zinc-500" />
            </div>
            <div>
              <label class="block text-xs font-medium text-zinc-700 mb-1">Est. runtime (ms)</label>
              <input
                type="number"
                [(ngModel)]="durationMs"
                name="durationMs"
                min="200"
                max="15000"
                step="100"
                class="w-full rounded-md bg-white border border-zinc-300 px-3 py-1.5 text-sm text-zinc-900 tabular-nums focus:outline-none focus:ring-2 focus:ring-zinc-900/10 focus:border-zinc-500" />
            </div>
          </div>

          <div class="pt-1 border-t border-zinc-100">
            <button
              type="button"
              (click)="showSimulation = !showSimulation"
              class="flex items-center justify-between w-full text-xs font-medium text-zinc-500 hover:text-zinc-800 py-1">
              <span>Failure & retry testing options</span>
              <span class="text-[11px] text-zinc-400">{{ showSimulation ? 'Hide' : 'Show' }}</span>
            </button>

            @if (showSimulation) {
              <div class="mt-2.5 rounded-lg bg-zinc-50 border border-zinc-200/80 p-3 space-y-3">
                <div>
                  <label class="block text-xs font-medium text-zinc-700 mb-1">
                    Transient failures before succeeding
                  </label>
                  <input
                    type="number"
                    [(ngModel)]="failTimes"
                    name="failTimes"
                    min="0"
                    max="5"
                    class="w-full rounded-md bg-white border border-zinc-300 px-3 py-1.5 text-sm text-zinc-900 tabular-nums" />
                </div>
                <label class="flex items-center gap-2 text-xs text-zinc-700 cursor-pointer select-none">
                  <input
                    type="checkbox"
                    [(ngModel)]="alwaysFail"
                    name="alwaysFail"
                    class="rounded border-zinc-300 text-zinc-900 focus:ring-zinc-900" />
                  Force permanent error (sends job to Dead Letter Queue)
                </label>
              </div>
            }
          </div>

          <div class="flex items-center justify-end gap-2 pt-3 border-t border-zinc-100">
            <button
              type="button"
              (click)="close.emit()"
              class="rounded-md border border-zinc-200 bg-white px-3.5 py-1.5 text-xs font-medium text-zinc-700 hover:bg-zinc-50">
              Cancel
            </button>
            <button
              type="submit"
              [disabled]="!title.trim()"
              class="rounded-md bg-zinc-900 px-3.5 py-1.5 text-xs font-medium text-white hover:bg-zinc-800 disabled:opacity-40">
              Enqueue job
            </button>
          </div>
        </form>
      </div>
    </div>
  `
})
export class CreateTaskModalComponent {
  @Output() close = new EventEmitter<void>();
  @Output() create = new EventEmitter<CreateTaskPayload>();

  title = '';
  taskType: TaskType = 'DATA_SYNC';
  priority: TaskPriority = 'HIGH';
  durationMs = 1800;
  maxRetries = 3;
  failTimes = 0;
  alwaysFail = false;
  showSimulation = false;

  submit(): void {
    if (!this.title.trim()) return;
    const payload = JSON.stringify({
      durationMs: this.durationMs,
      failTimes: this.failTimes,
      alwaysFail: this.alwaysFail
    });
    this.create.emit({
      title: this.title.trim(),
      taskType: this.taskType,
      priority: this.priority,
      maxRetries: this.maxRetries,
      payload
    });
  }
}
