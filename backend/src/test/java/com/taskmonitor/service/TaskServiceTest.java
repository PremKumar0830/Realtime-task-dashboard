package com.taskmonitor.service;

import com.taskmonitor.dto.CreateTaskRequest;
import com.taskmonitor.dto.DashboardMetricsResponse;
import com.taskmonitor.dto.TaskResponse;
import com.taskmonitor.exception.InvalidTaskStateException;
import com.taskmonitor.exception.TaskNotFoundException;
import com.taskmonitor.model.*;
import com.taskmonitor.repository.TaskExecutionLogRepository;
import com.taskmonitor.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskExecutionLogRepository executionLogRepository;

    @Mock
    private TaskEventPublisher eventPublisher;

    @InjectMocks
    private TaskService taskService;

    @Test
    void createTask_persistsAndPublishesEvents() {
        CreateTaskRequest request = CreateTaskRequest.builder()
                .title("Generate Monthly Report")
                .description("Q4 billing report")
                .taskType(TaskType.REPORT_GENERATION)
                .priority(TaskPriority.CRITICAL)
                .maxRetries(3)
                .build();

        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
            Task t = inv.getArgument(0);
            t.setId(10L);
            return t;
        });

        TaskResponse response = taskService.createTask(request);

        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getStatus()).isEqualTo(TaskStatus.PENDING);
        assertThat(response.getPriority()).isEqualTo(TaskPriority.CRITICAL);
        verify(eventPublisher).publishTaskUpdate(eq("TASK_CREATED"), any(Task.class));
        verify(eventPublisher).publishNotification(eq(10L), eq("INFO"), eq("Task Queued"), anyString());
    }

    @Test
    void getTasks_filtersByStatusWhenProvided() {
        Task running = Task.builder().id(1L).title("Active").status(TaskStatus.RUNNING)
                .taskType(TaskType.DATA_SYNC).priority(TaskPriority.MEDIUM).build();
        when(taskRepository.findByStatusOrderByCreatedAtDesc(TaskStatus.RUNNING)).thenReturn(List.of(running));

        List<TaskResponse> result = taskService.getTasks(TaskStatus.RUNNING);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStatus()).isEqualTo(TaskStatus.RUNNING);
    }

    @Test
    void getTasks_returnsAllWhenStatusIsNull() {
        Task t1 = Task.builder().id(1L).title("T1").status(TaskStatus.PENDING)
                .taskType(TaskType.CACHE_WARMUP).priority(TaskPriority.LOW).build();
        when(taskRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(t1));

        List<TaskResponse> result = taskService.getTasks(null);

        assertThat(result).hasSize(1);
    }

    @Test
    void getTaskById_throwsWhenNotFound() {
        when(taskRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> taskService.getTaskById(99L))
                .isInstanceOf(TaskNotFoundException.class);
    }

    @Test
    void getExecutionLogs_returnsLogsWhenTaskExists() {
        when(taskRepository.existsById(5L)).thenReturn(true);
        TaskExecutionLog log = TaskExecutionLog.builder().id(1L).taskId(5L).outcome("SUCCESS").build();
        when(executionLogRepository.findByTaskIdOrderByExecutedAtDesc(5L)).thenReturn(List.of(log));

        assertThat(taskService.getExecutionLogs(5L)).hasSize(1);
    }

    @Test
    void getExecutionLogs_throwsWhenTaskMissing() {
        when(taskRepository.existsById(5L)).thenReturn(false);
        assertThatThrownBy(() -> taskService.getExecutionLogs(5L))
                .isInstanceOf(TaskNotFoundException.class);
    }

    @Test
    void retryTask_requeuesDeadLetterTask() {
        Task dead = Task.builder()
                .id(4L)
                .title("Failed Email")
                .status(TaskStatus.DEAD_LETTER)
                .retryCount(3)
                .errorCode("SMTP_ERR")
                .build();
        when(taskRepository.findById(4L)).thenReturn(Optional.of(dead));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        TaskResponse response = taskService.retryTask(4L);

        assertThat(response.getStatus()).isEqualTo(TaskStatus.PENDING);
        assertThat(response.getRetryCount()).isZero();
        assertThat(response.getErrorCode()).isNull();
        verify(eventPublisher).publishTaskUpdate(eq("TASK_RETRIED"), any(Task.class));
    }

    @Test
    void retryTask_rejectsRunningTask() {
        Task running = Task.builder().id(4L).status(TaskStatus.RUNNING).build();
        when(taskRepository.findById(4L)).thenReturn(Optional.of(running));

        assertThatThrownBy(() -> taskService.retryTask(4L))
                .isInstanceOf(InvalidTaskStateException.class);
    }

    @Test
    void cancelTask_cancelsPendingTask() {
        Task pending = Task.builder().id(8L).title("Queued Job").status(TaskStatus.PENDING).build();
        when(taskRepository.findById(8L)).thenReturn(Optional.of(pending));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        TaskResponse response = taskService.cancelTask(8L);

        assertThat(response.getStatus()).isEqualTo(TaskStatus.CANCELLED);
        assertThat(response.getCompletedAt()).isNotNull();
        verify(eventPublisher).publishTaskUpdate(eq("TASK_CANCELLED"), any(Task.class));
    }

    @Test
    void cancelTask_rejectsCompletedTask() {
        Task done = Task.builder().id(8L).status(TaskStatus.COMPLETED).completedAt(Instant.now()).build();
        when(taskRepository.findById(8L)).thenReturn(Optional.of(done));

        assertThatThrownBy(() -> taskService.cancelTask(8L))
                .isInstanceOf(InvalidTaskStateException.class);
    }

    @Test
    void getMetrics_computesAggregatesAndSuccessRate() {
        when(taskRepository.countByStatus(TaskStatus.PENDING)).thenReturn(2L);
        when(taskRepository.countByStatus(TaskStatus.RUNNING)).thenReturn(1L);
        when(taskRepository.countByStatus(TaskStatus.COMPLETED)).thenReturn(9L);
        when(taskRepository.countByStatus(TaskStatus.RETRY_SCHEDULED)).thenReturn(1L);
        when(taskRepository.countByStatus(TaskStatus.DEAD_LETTER)).thenReturn(1L);
        when(taskRepository.countByStatus(TaskStatus.CANCELLED)).thenReturn(0L);

        DashboardMetricsResponse metrics = taskService.getMetrics();

        assertThat(metrics.getTotalTasks()).isEqualTo(14L);
        assertThat(metrics.getSuccessRate()).isEqualTo(90.0);
    }
}
