package com.taskmonitor.service;

import com.taskmonitor.model.Task;
import com.taskmonitor.model.TaskStatus;
import com.taskmonitor.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class TaskClaimService {

    private final TaskRepository taskRepository;

    /**
     * Acquires row-level locks on due tasks, transitions them to RUNNING, and releases
     * DB locks immediately upon transaction commit before async execution begins.
     */
    @Transactional
    public List<Task> claimDueTasks(String workerNodeId, int batchSize) {
        Instant now = Instant.now();
        List<Task> dueTasks = taskRepository.findAndLockDueTasks(now, batchSize);
        if (dueTasks.isEmpty()) {
            return List.of();
        }

        for (Task task : dueTasks) {
            task.setStatus(TaskStatus.RUNNING);
            task.setWorkerId(workerNodeId);
            task.setStartedAt(now);
            task.setErrorCode(null);
            task.setErrorMessage(null);
        }

        List<Task> claimed = taskRepository.saveAll(dueTasks);
        log.info("Worker [{}] claimed {} task(s) via FOR UPDATE SKIP LOCKED", workerNodeId, claimed.size());
        return claimed;
    }

    /**
     * Reclaims tasks whose worker terminated unexpectedly while holding RUNNING status.
     */
    @Transactional
    public List<Task> recoverStaleTasks(long staleTimeoutSeconds, int batchSize) {
        Instant cutoff = Instant.now().minusSeconds(staleTimeoutSeconds);
        List<Task> staleTasks = taskRepository.findAndLockStaleRunningTasks(cutoff, batchSize);
        if (staleTasks.isEmpty()) {
            return List.of();
        }

        for (Task task : staleTasks) {
            task.setStatus(TaskStatus.RETRY_SCHEDULED);
            task.setWorkerId(null);
            task.setErrorCode("WORKER_TIMEOUT");
            task.setErrorMessage("Recovered task after worker heartbeat timeout");
            task.setScheduledAt(Instant.now());
        }

        List<Task> recovered = taskRepository.saveAll(staleTasks);
        log.warn("Recovered {} stale RUNNING task(s)", recovered.size());
        return recovered;
    }
}
