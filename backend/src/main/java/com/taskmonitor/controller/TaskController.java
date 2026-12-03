package com.taskmonitor.controller;

import com.taskmonitor.dto.CreateTaskRequest;
import com.taskmonitor.dto.DashboardMetricsResponse;
import com.taskmonitor.dto.TaskResponse;
import com.taskmonitor.model.TaskExecutionLog;
import com.taskmonitor.model.TaskStatus;
import com.taskmonitor.service.TaskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    @PostMapping
    public ResponseEntity<TaskResponse> createTask(@Valid @RequestBody CreateTaskRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(taskService.createTask(request));
    }

    @GetMapping
    public ResponseEntity<List<TaskResponse>> listTasks(
            @RequestParam(required = false) TaskStatus status) {
        return ResponseEntity.ok(taskService.getTasks(status));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TaskResponse> getTask(@PathVariable Long id) {
        return ResponseEntity.ok(taskService.getTaskById(id));
    }

    @GetMapping("/{id}/logs")
    public ResponseEntity<List<TaskExecutionLog>> getExecutionLogs(@PathVariable Long id) {
        return ResponseEntity.ok(taskService.getExecutionLogs(id));
    }

    @PostMapping("/{id}/retry")
    public ResponseEntity<TaskResponse> retryTask(@PathVariable Long id) {
        return ResponseEntity.ok(taskService.retryTask(id));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<TaskResponse> cancelTask(@PathVariable Long id) {
        return ResponseEntity.ok(taskService.cancelTask(id));
    }

    @GetMapping("/metrics")
    public ResponseEntity<DashboardMetricsResponse> getMetrics() {
        return ResponseEntity.ok(taskService.getMetrics());
    }
}
