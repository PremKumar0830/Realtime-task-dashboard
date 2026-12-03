import { Component, Input } from '@angular/core';
import { CommonModule } from '@angular/common';
import { DashboardMetrics } from '../../models/task.model';

@Component({
  selector: 'app-metrics-cards',
  standalone: true,
  imports: [CommonModule],
  template: `
    <section
      aria-label="Queue summary"
      class="bg-white border border-zinc-200/90 rounded-lg shadow-[0_1px_2px_rgba(0,0,0,0.03)] grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 divide-y sm:divide-y-0 sm:divide-x divide-zinc-200/80">

      <div class="px-4 py-3.5">
        <div class="flex items-center justify-between">
          <span class="text-xs font-medium text-zinc-500">Total jobs</span>
        </div>
        <div class="mt-1.5 flex items-baseline gap-2">
          <span class="text-2xl font-semibold tracking-tight text-zinc-900 tabular-nums">
            {{ metrics.totalTasks }}
          </span>
        </div>
      </div>

      <div class="px-4 py-3.5">
        <div class="flex items-center gap-1.5">
          <span class="h-1.5 w-1.5 rounded-full bg-amber-500"></span>
          <span class="text-xs font-medium text-zinc-500">Queued / retrying</span>
        </div>
        <div class="mt-1.5 flex items-baseline gap-2">
          <span class="text-2xl font-semibold tracking-tight text-zinc-900 tabular-nums">
            {{ metrics.pendingTasks + metrics.retryScheduledTasks }}
          </span>
          @if (metrics.retryScheduledTasks > 0) {
            <span class="text-[11px] text-amber-700 font-medium tabular-nums">
              {{ metrics.retryScheduledTasks }} retry
            </span>
          }
        </div>
      </div>

      <div class="px-4 py-3.5">
        <div class="flex items-center gap-1.5">
          <span class="h-1.5 w-1.5 rounded-full bg-blue-500"></span>
          <span class="text-xs font-medium text-zinc-500">Running</span>
        </div>
        <div class="mt-1.5 flex items-baseline gap-2">
          <span class="text-2xl font-semibold tracking-tight text-zinc-900 tabular-nums">
            {{ metrics.runningTasks }}
          </span>
          @if (metrics.runningTasks > 0) {
            <span class="text-[11px] text-blue-600 font-medium">active</span>
          }
        </div>
      </div>

      <div class="px-4 py-3.5">
        <div class="flex items-center gap-1.5">
          <span class="h-1.5 w-1.5 rounded-full bg-emerald-500"></span>
          <span class="text-xs font-medium text-zinc-500">Completed</span>
        </div>
        <div class="mt-1.5">
          <span class="text-2xl font-semibold tracking-tight text-zinc-900 tabular-nums">
            {{ metrics.completedTasks }}
          </span>
        </div>
      </div>

      <div class="px-4 py-3.5">
        <div class="flex items-center gap-1.5">
          <span class="h-1.5 w-1.5 rounded-full bg-red-500"></span>
          <span class="text-xs font-medium text-zinc-500">Dead letter</span>
        </div>
        <div class="mt-1.5">
          <span
            class="text-2xl font-semibold tracking-tight tabular-nums"
            [ngClass]="metrics.deadLetterTasks > 0 ? 'text-red-600' : 'text-zinc-900'">
            {{ metrics.deadLetterTasks }}
          </span>
        </div>
      </div>

      <div class="px-4 py-3.5">
        <div class="flex items-center justify-between">
          <span class="text-xs font-medium text-zinc-500">Success rate</span>
        </div>
        <div class="mt-1.5 flex items-baseline gap-1.5">
          <span class="text-2xl font-semibold tracking-tight text-zinc-900 tabular-nums">
            {{ metrics.successRate }}%
          </span>
        </div>
      </div>

    </section>
  `
})
export class MetricsCardsComponent {
  @Input({ required: true }) metrics!: DashboardMetrics;
}
