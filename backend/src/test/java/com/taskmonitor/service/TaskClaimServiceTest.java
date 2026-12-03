package com.taskmonitor.service;

import com.taskmonitor.model.Task;
import com.taskmonitor.model.TaskPriority;
import com.taskmonitor.model.TaskStatus;
import com.taskmonitor.model.TaskType;
import com.taskmonitor.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskClaimServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @InjectMocks
    private TaskClaimService taskClaimService;

    @Test
    void claimDueTasks_returnsEmptyWhenNoTasksDue() {
        when(taskRepository.findAndLockDueTasks(any(Instant.class), eq(10))).thenReturn(List.of());

        List<Task> claimed = taskClaimService.claimDueTasks("node-1", 10);

        assertThat(claimed).isEmpty();
        verify(taskRepository, never()).saveAll(any());
    }

    @Test
    void claimDueTasks_marksTasksRunningAndAssignsWorker() {
        Task task = Task.builder()
                .id(1L)
                .title("Sync Inventory")
                .taskType(TaskType.DATA_SYNC)
                .priority(TaskPriority.HIGH)
                .status(TaskStatus.PENDING)
                .errorCode("OLD_ERR")
                .errorMessage("Old error")
                .build();

        when(taskRepository.findAndLockDueTasks(any(Instant.class), eq(5))).thenReturn(List.of(task));
        when(taskRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        List<Task> claimed = taskClaimService.claimDueTasks("node-alpha", 5);

        assertThat(claimed).hasSize(1);
        Task updated = claimed.get(0);
        assertThat(updated.getStatus()).isEqualTo(TaskStatus.RUNNING);
        assertThat(updated.getWorkerId()).isEqualTo("node-alpha");
        assertThat(updated.getStartedAt()).isNotNull();
        assertThat(updated.getErrorCode()).isNull();
        assertThat(updated.getErrorMessage()).isNull();
        verify(taskRepository).saveAll(List.of(task));
    }

    @Test
    void recoverStaleTasks_returnsEmptyWhenNoStaleTasks() {
        when(taskRepository.findAndLockStaleRunningTasks(any(Instant.class), eq(10))).thenReturn(List.of());

        List<Task> recovered = taskClaimService.recoverStaleTasks(120, 10);

        assertThat(recovered).isEmpty();
        verify(taskRepository, never()).saveAll(any());
    }

    @Test
    void recoverStaleTasks_requeuesStuckRunningTasks() {
        Task stuck = Task.builder()
                .id(7L)
                .title("Stuck Job")
                .status(TaskStatus.RUNNING)
                .workerId("dead-worker")
                .build();

        when(taskRepository.findAndLockStaleRunningTasks(any(Instant.class), eq(10))).thenReturn(List.of(stuck));
        when(taskRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        List<Task> recovered = taskClaimService.recoverStaleTasks(120, 10);

        assertThat(recovered).hasSize(1);
        assertThat(recovered.get(0).getStatus()).isEqualTo(TaskStatus.RETRY_SCHEDULED);
        assertThat(recovered.get(0).getWorkerId()).isNull();
        assertThat(recovered.get(0).getErrorCode()).isEqualTo("WORKER_TIMEOUT");
    }
}
