package com.taskmonitor.service;

import com.taskmonitor.exception.TransientTaskException;
import com.taskmonitor.model.Task;
import com.taskmonitor.model.TaskExecutionLog;
import com.taskmonitor.model.TaskPriority;
import com.taskmonitor.model.TaskStatus;
import com.taskmonitor.model.TaskType;
import com.taskmonitor.repository.TaskExecutionLogRepository;
import com.taskmonitor.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskWorkerEngineTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskExecutionLogRepository executionLogRepository;

    @Mock
    private TaskJobProcessor jobProcessor;

    @Mock
    private TaskEventPublisher eventPublisher;

    @InjectMocks
    private TaskWorkerEngine workerEngine;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(workerEngine, "baseBackoffSeconds", 5L);
    }

    @Test
    void executeTaskAsync_completesSuccessfullyAndPublishesEvents() {
        Task task = buildTask(1L, 0, 3);
        when(jobProcessor.process(task)).thenReturn("Done in 100ms");
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        CompletableFuture<Void> future = workerEngine.executeTaskAsync(task);
        future.join();

        assertThat(task.getStatus()).isEqualTo(TaskStatus.COMPLETED);
        assertThat(task.getCompletedAt()).isNotNull();
        assertThat(task.getErrorCode()).isNull();

        verify(eventPublisher).publishTaskUpdate("TASK_STARTED", task);
        verify(eventPublisher).publishTaskUpdate("TASK_COMPLETED", task);
        verify(eventPublisher).publishNotification(eq(1L), eq("SUCCESS"), eq("Task Completed"), anyString());

        ArgumentCaptor<TaskExecutionLog> logCaptor = ArgumentCaptor.forClass(TaskExecutionLog.class);
        verify(executionLogRepository).save(logCaptor.capture());
        assertThat(logCaptor.getValue().getOutcome()).isEqualTo("SUCCESS");
        assertThat(logCaptor.getValue().getAttemptNumber()).isEqualTo(1);
    }

    @Test
    void executeTaskAsync_schedulesExponentialBackoffRetryOnTransientFailure() {
        Task task = buildTask(2L, 1, 3);
        when(jobProcessor.process(task))
                .thenThrow(new TransientTaskException("TRANSIENT_IO_ERROR", "Connection reset"));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        Instant before = Instant.now();
        workerEngine.executeTaskAsync(task).join();

        assertThat(task.getStatus()).isEqualTo(TaskStatus.RETRY_SCHEDULED);
        assertThat(task.getRetryCount()).isEqualTo(2);
        assertThat(task.getErrorCode()).isEqualTo("TRANSIENT_IO_ERROR");
        // Retry attempt 2 -> 5 * 2^(2-1) = 10 seconds
        assertThat(task.getScheduledAt()).isAfterOrEqualTo(before.plusSeconds(9));

        verify(eventPublisher).publishTaskUpdate("TASK_RETRY_SCHEDULED", task);
        verify(eventPublisher).publishNotification(eq(2L), eq("WARNING"), eq("Retry Scheduled"), anyString());
    }

    @Test
    void executeTaskAsync_movesToDeadLetterWhenRetriesExhausted() {
        Task task = buildTask(3L, 2, 2);
        when(jobProcessor.process(task)).thenThrow(new IllegalStateException("Fatal error"));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        workerEngine.executeTaskAsync(task).join();

        assertThat(task.getStatus()).isEqualTo(TaskStatus.DEAD_LETTER);
        assertThat(task.getRetryCount()).isEqualTo(3);
        assertThat(task.getErrorCode()).isEqualTo("UNEXPECTED_WORKER_ERROR");
        assertThat(task.getCompletedAt()).isNotNull();

        verify(eventPublisher).publishTaskUpdate("TASK_DEAD_LETTER", task);
        verify(eventPublisher).publishNotification(eq(3L), eq("ERROR"), eq("Task Moved to Dead Letter"), anyString());
    }

    @Test
    void calculateExponentialBackoffSeconds_scalesProperly() {
        assertThat(workerEngine.calculateExponentialBackoffSeconds(1)).isEqualTo(5L);
        assertThat(workerEngine.calculateExponentialBackoffSeconds(2)).isEqualTo(10L);
        assertThat(workerEngine.calculateExponentialBackoffSeconds(3)).isEqualTo(20L);
    }

    private Task buildTask(Long id, int retryCount, int maxRetries) {
        return Task.builder()
                .id(id)
                .title("Invoice Reconciliation")
                .taskType(TaskType.PAYMENT_RECONCILIATION)
                .priority(TaskPriority.HIGH)
                .priorityWeight(TaskPriority.HIGH.getWeight())
                .status(TaskStatus.RUNNING)
                .retryCount(retryCount)
                .maxRetries(maxRetries)
                .scheduledAt(Instant.now())
                .build();
    }
}
