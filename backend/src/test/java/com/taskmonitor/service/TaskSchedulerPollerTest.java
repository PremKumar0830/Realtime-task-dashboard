package com.taskmonitor.service;

import com.taskmonitor.model.Task;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskSchedulerPollerTest {

    @Mock
    private TaskClaimService taskClaimService;

    @Mock
    private TaskWorkerEngine taskWorkerEngine;

    @Mock
    private TaskEventPublisher eventPublisher;

    @InjectMocks
    private TaskSchedulerPoller poller;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(poller, "batchSize", 10);
        ReflectionTestUtils.setField(poller, "staleLockTimeoutSeconds", 120L);
    }

    @Test
    void pollAndDispatch_dispatchesEveryClaimedTask() {
        Task t1 = Task.builder().id(1L).title("Job 1").build();
        Task t2 = Task.builder().id(2L).title("Job 2").build();
        when(taskClaimService.claimDueTasks(anyString(), eq(10))).thenReturn(List.of(t1, t2));

        poller.pollAndDispatch();

        verify(taskWorkerEngine).executeTaskAsync(t1);
        verify(taskWorkerEngine).executeTaskAsync(t2);
    }

    @Test
    void recoverStuckWorkers_publishesRecoveryNotifications() {
        Task recovered = Task.builder().id(5L).title("Stuck Job").build();
        when(taskClaimService.recoverStaleTasks(120L, 10)).thenReturn(List.of(recovered));

        poller.recoverStuckWorkers();

        verify(eventPublisher).publishTaskUpdate("TASK_RECOVERED", recovered);
        verify(eventPublisher).publishNotification(eq(5L), eq("WARNING"), eq("Stale Task Recovered"), anyString());
    }
}
