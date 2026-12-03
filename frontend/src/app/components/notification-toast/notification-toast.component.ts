import { Component, EventEmitter, Input, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { NotificationEvent } from '../../models/task.model';

@Component({
  selector: 'app-notification-toast',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="fixed bottom-4 right-4 z-50 flex flex-col gap-2 w-full max-w-xs sm:max-w-sm pointer-events-none">
      @for (note of notifications; track note.id) {
        <div
          class="pointer-events-auto bg-white border border-zinc-200 rounded-lg shadow-lg shadow-zinc-900/5 px-3.5 py-3 transition-all">
          <div class="flex items-start gap-2.5">
            <span
              class="mt-1.5 h-2 w-2 rounded-full shrink-0"
              [ngClass]="{
                'bg-emerald-500': note.severity === 'SUCCESS',
                'bg-amber-500': note.severity === 'WARNING',
                'bg-red-500': note.severity === 'ERROR',
                'bg-zinc-400': note.severity === 'INFO'
              }"></span>
            <div class="min-w-0 flex-1">
              <p class="text-xs font-semibold text-zinc-900 leading-snug">{{ note.title }}</p>
              <p class="text-xs text-zinc-600 mt-0.5 leading-relaxed">{{ note.message }}</p>
            </div>
            <button
              (click)="dismiss.emit(note.id)"
              aria-label="Dismiss notification"
              class="text-zinc-400 hover:text-zinc-700 p-0.5 -mr-1 -mt-0.5 text-xs">
              ✕
            </button>
          </div>
        </div>
      }
    </div>
  `
})
export class NotificationToastComponent {
  @Input() notifications: NotificationEvent[] = [];
  @Output() dismiss = new EventEmitter<string>();
}
