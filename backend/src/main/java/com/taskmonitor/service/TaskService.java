package com.taskmonitor.service;

import com.taskmonitor.dto.CreateTaskRequest;
import com.taskmonitor.dto.DashboardMetricsResponse;
import com.taskmonitor.dto.TaskResponse;
import com.taskmonitor.exception.InvalidTaskStateException;
import com.taskmonitor.exception.TaskNotFoundException;
import com.taskmonitor.model.Task;
import com.taskmonitor.model.TaskExecutionLog;
import com.taskmonitor.model.TaskStatus;
import com.taskmonitor.repository.TaskExecutionLogRepository;
import com.taskmonitor.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TaskService {

    private final TaskRepository taskRepository;
    private final TaskExecutionLogRepository executionLogRepository;
    private final TaskEventPublisher eventPublisher;

    @Transactional
    public TaskResponse createTask(CreateTaskRequest request) {
        Task task = Task.builder()
                .title(request.getTitle().trim())
                .description(request.getDescription())
                .taskType(request.getTaskType())
                .priority(request.getPriority())
                .priorityWeight(request.getPriority().getWeight())
                .status(TaskStatus.PENDING)
                .payload(request.getPayload())
                .retryCount(0)
                .maxRetries(request.getMaxRetries())
                .scheduledAt(request.getScheduledAt() != null ? request.getScheduledAt() : Instant.now())
                .build();

        Task saved = taskRepository.save(task);
        eventPublisher.publishTaskUpdate("TASK_CREATED", saved);
        eventPublisher.publishNotification(
                saved.getId(),
                "INFO",
                "Task Queued",
                String.format("#%d '%s' scheduled with %s priority.", saved.getId(), saved.getTitle(), saved.getPriority())
        );
        return TaskResponse.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getTasks(TaskStatus status) {
        List<Task> tasks = (status == null)
                ? taskRepository.findAllByOrderByCreatedAtDesc()
                : taskRepository.findByStatusOrderByCreatedAtDesc(status);
        return tasks.stream().map(TaskResponse::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public TaskResponse getTaskById(Long id) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new TaskNotFoundException(id));
        return TaskResponse.fromEntity(task);
    }

    @Transactional(readOnly = true)
    public List<TaskExecutionLog> getExecutionLogs(Long taskId) {
        if (!taskRepository.existsById(taskId)) {
            throw new TaskNotFoundException(taskId);
        }
        return executionLogRepository.findByTaskIdOrderByExecutedAtDesc(taskId);
    }

    @Transactional
    public TaskResponse retryTask(Long id) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new TaskNotFoundException(id));

        if (task.getStatus() != TaskStatus.DEAD_LETTER && task.getStatus() != TaskStatus.CANCELLED) {
            throw new InvalidTaskStateException(
                    "Only DEAD_LETTER or CANCELLED tasks can be manually retried. Current status: " + task.getStatus());
        }

        task.setStatus(TaskStatus.PENDING);
        task.setRetryCount(0);
        task.setErrorCode(null);
        task.setErrorMessage(null);
        task.setWorkerId(null);
        task.setCompletedAt(null);
        task.setScheduledAt(Instant.now());

        Task saved = taskRepository.save(task);
        eventPublisher.publishTaskUpdate("TASK_RETRIED", saved);
        eventPublisher.publishNotification(
                saved.getId(),
                "INFO",
                "Manual Retry Triggered",
                String.format("#%d '%s' has been re-queued for execution.", saved.getId(), saved.getTitle())
        );
        return TaskResponse.fromEntity(saved);
    }

    @Transactional
    public TaskResponse cancelTask(Long id) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new TaskNotFoundException(id));

        if (task.getStatus() != TaskStatus.PENDING && task.getStatus() != TaskStatus.RETRY_SCHEDULED) {
            throw new InvalidTaskStateException(
                    "Only PENDING or RETRY_SCHEDULED tasks can be cancelled. Current status: " + task.getStatus());
        }

        task.setStatus(TaskStatus.CANCELLED);
        task.setCompletedAt(Instant.now());
        Task saved = taskRepository.save(task);

        eventPublisher.publishTaskUpdate("TASK_CANCELLED", saved);
        eventPublisher.publishNotification(
                saved.getId(),
                "WARNING",
                "Task Cancelled",
                String.format("#%d '%s' was cancelled before execution.", saved.getId(), saved.getTitle())
        );
        return TaskResponse.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public DashboardMetricsResponse getMetrics() {
        long pending = taskRepository.countByStatus(TaskStatus.PENDING);
        long running = taskRepository.countByStatus(TaskStatus.RUNNING);
        long completed = taskRepository.countByStatus(TaskStatus.COMPLETED);
        long retryScheduled = taskRepository.countByStatus(TaskStatus.RETRY_SCHEDULED);
        long deadLetter = taskRepository.countByStatus(TaskStatus.DEAD_LETTER);
        long cancelled = taskRepository.countByStatus(TaskStatus.CANCELLED);
        long total = pending + running + completed + retryScheduled + deadLetter + cancelled;

        long terminalCount = completed + deadLetter;
        double successRate = terminalCount == 0
                ? 100.0
                : Math.round(((double) completed / terminalCount) * 1000.0) / 10.0;

        return DashboardMetricsResponse.builder()
                .totalTasks(total)
                .pendingTasks(pending)
                .runningTasks(running)
                .completedTasks(completed)
                .retryScheduledTasks(retryScheduled)
                .deadLetterTasks(deadLetter)
                .cancelledTasks(cancelled)
                .successRate(successRate)
                .build();
    }
}
