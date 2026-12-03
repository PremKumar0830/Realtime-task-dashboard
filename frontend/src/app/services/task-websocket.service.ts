import { Injectable, OnDestroy } from '@angular/core';
import { Client, IMessage } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import { BehaviorSubject, Observable, Subject } from 'rxjs';
import { environment } from '../../environments/environment';
import { NotificationEvent, TaskUpdateEvent } from '../models/task.model';

export type ConnectionState = 'CONNECTED' | 'CONNECTING' | 'DISCONNECTED';

@Injectable({ providedIn: 'root' })
export class TaskWebSocketService implements OnDestroy {
  private client: Client | null = null;

  private readonly connectionStateSubject = new BehaviorSubject<ConnectionState>('DISCONNECTED');
  private readonly taskUpdatesSubject = new Subject<TaskUpdateEvent>();
  private readonly notificationsSubject = new Subject<NotificationEvent>();

  readonly connectionState$: Observable<ConnectionState> = this.connectionStateSubject.asObservable();
  readonly taskUpdates$: Observable<TaskUpdateEvent> = this.taskUpdatesSubject.asObservable();
  readonly notifications$: Observable<NotificationEvent> = this.notificationsSubject.asObservable();

  connect(): void {
    if (this.client?.active) {
      return;
    }

    this.connectionStateSubject.next('CONNECTING');

    this.client = new Client({
      webSocketFactory: () => new SockJS(environment.wsUrl),
      reconnectDelay: 3000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      onConnect: () => {
        this.connectionStateSubject.next('CONNECTED');

        this.client?.subscribe('/topic/tasks', (msg: IMessage) => {
          const event: TaskUpdateEvent = JSON.parse(msg.body);
          this.taskUpdatesSubject.next(event);
        });

        this.client?.subscribe('/topic/notifications', (msg: IMessage) => {
          const notification: NotificationEvent = JSON.parse(msg.body);
          this.notificationsSubject.next(notification);
        });
      },
      onDisconnect: () => this.connectionStateSubject.next('DISCONNECTED'),
      onWebSocketClose: () => this.connectionStateSubject.next('DISCONNECTED')
    });

    this.client.activate();
  }

  ngOnDestroy(): void {
    this.client?.deactivate();
  }
}
