package com.taskmonitor.service;

import com.taskmonitor.model.Task;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class TaskSchedulerPoller {

    private final TaskClaimService taskClaimService;
    private final TaskWorkerEngine taskWorkerEngine;
    private final TaskEventPublisher eventPublisher;

    private final String nodeId = "node-" + UUID.randomUUID().toString().substring(0, 8);

    @Value("${task.worker.batch-size:10}")
    private int batchSize;

    @Value("${task.worker.stale-lock-timeout-seconds:120}")
    private long staleLockTimeoutSeconds;

    @Scheduled(fixedDelayString = "${task.worker.poll-interval-ms:1000}")
    public void pollAndDispatch() {
        List<Task> claimedTasks = taskClaimService.claimDueTasks(nodeId, batchSize);
        for (Task task : claimedTasks) {
            taskWorkerEngine.executeTaskAsync(task);
        }
    }

    @Scheduled(fixedDelay = 30000)
    public void recoverStuckWorkers() {
        List<Task> recovered = taskClaimService.recoverStaleTasks(staleLockTimeoutSeconds, batchSize);
        for (Task task : recovered) {
            eventPublisher.publishTaskUpdate("TASK_RECOVERED", task);
            eventPublisher.publishNotification(
                    task.getId(),
                    "WARNING",
                    "Stale Task Recovered",
                    String.format("#%d '%s' was re-queued after worker timeout.", task.getId(), task.getTitle())
            );
        }
    }
}
