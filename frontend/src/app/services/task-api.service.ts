import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import {
  CreateTaskPayload,
  DashboardMetrics,
  TaskExecutionLog,
  TaskItem,
  TaskStatus
} from '../models/task.model';

@Injectable({ providedIn: 'root' })
export class TaskApiService {
  private readonly baseUrl = environment.apiBaseUrl;

  constructor(private readonly http: HttpClient) {}

  getTasks(status?: TaskStatus): Observable<TaskItem[]> {
    let params = new HttpParams();
    if (status) {
      params = params.set('status', status);
    }
    return this.http.get<TaskItem[]>(this.baseUrl, { params });
  }

  createTask(payload: CreateTaskPayload): Observable<TaskItem> {
    return this.http.post<TaskItem>(this.baseUrl, payload);
  }

  retryTask(id: number): Observable<TaskItem> {
    return this.http.post<TaskItem>(`${this.baseUrl}/${id}/retry`, {});
  }

  cancelTask(id: number): Observable<TaskItem> {
    return this.http.post<TaskItem>(`${this.baseUrl}/${id}/cancel`, {});
  }

  getExecutionLogs(id: number): Observable<TaskExecutionLog[]> {
    return this.http.get<TaskExecutionLog[]>(`${this.baseUrl}/${id}/logs`);
  }

  getMetrics(): Observable<DashboardMetrics> {
    return this.http.get<DashboardMetrics>(`${this.baseUrl}/metrics`);
  }
}
