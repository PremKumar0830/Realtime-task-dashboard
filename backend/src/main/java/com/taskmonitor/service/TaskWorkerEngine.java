package com.taskmonitor.service;

import com.taskmonitor.exception.TransientTaskException;
import com.taskmonitor.model.Task;
import com.taskmonitor.model.TaskExecutionLog;
import com.taskmonitor.model.TaskStatus;
import com.taskmonitor.repository.TaskExecutionLogRepository;
import com.taskmonitor.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
@RequiredArgsConstructor
public class TaskWorkerEngine {

    private final TaskRepository taskRepository;
    private final TaskExecutionLogRepository executionLogRepository;
    private final TaskJobProcessor jobProcessor;
    private final TaskEventPublisher eventPublisher;

    @Value("${task.worker.base-backoff-seconds:5}")
    private long baseBackoffSeconds;

    @Async("taskWorkerExecutor")
    public CompletableFuture<Void> executeTaskAsync(Task claimedTask) {
        String threadName = Thread.currentThread().getName();
        long startNanos = System.nanoTime();
        int attemptNumber = claimedTask.getRetryCount() + 1;

        claimedTask.setWorkerId(threadName);
        eventPublisher.publishTaskUpdate("TASK_STARTED", claimedTask);

        try {
            String resultSummary = jobProcessor.process(claimedTask);
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;

            claimedTask.setStatus(TaskStatus.COMPLETED);
            claimedTask.setCompletedAt(Instant.now());
            claimedTask.setErrorCode(null);
            claimedTask.setErrorMessage(null);
            Task saved = taskRepository.save(claimedTask);

            executionLogRepository.save(TaskExecutionLog.builder()
                    .taskId(saved.getId())
                    .attemptNumber(attemptNumber)
                    .workerId(threadName)
                    .outcome("SUCCESS")
                    .message(resultSummary)
                    .durationMs(durationMs)
                    .executedAt(Instant.now())
                    .build());

            eventPublisher.publishTaskUpdate("TASK_COMPLETED", saved);
            eventPublisher.publishNotification(
                    saved.getId(),
                    "SUCCESS",
                    "Task Completed",
                    String.format("#%d '%s' finished in %dms", saved.getId(), saved.getTitle(), durationMs)
            );
            log.info("Task ID={} completed by {} in {}ms", saved.getId(), threadName, durationMs);
        } catch (Exception ex) {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            handleFailure(claimedTask, ex, threadName, attemptNumber, durationMs);
        }

        return CompletableFuture.completedFuture(null);
    }

    private void handleFailure(Task task, Exception ex, String workerId, int attemptNumber, long durationMs) {
        String errorCode = (ex instanceof TransientTaskException tte)
                ? tte.getErrorCode()
                : "UNEXPECTED_WORKER_ERROR";
        String errorMessage = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();

        int nextRetryCount = task.getRetryCount() + 1;
        task.setRetryCount(nextRetryCount);
        task.setErrorCode(errorCode);
        task.setErrorMessage(errorMessage);

        boolean canRetry = nextRetryCount <= task.getMaxRetries();
        if (canRetry) {
            long backoffSeconds = calculateExponentialBackoffSeconds(nextRetryCount);
            task.setStatus(TaskStatus.RETRY_SCHEDULED);
            task.setScheduledAt(Instant.now().plusSeconds(backoffSeconds));
            Task saved = taskRepository.save(task);

            executionLogRepository.save(TaskExecutionLog.builder()
                    .taskId(saved.getId())
                    .attemptNumber(attemptNumber)
                    .workerId(workerId)
                    .outcome("RETRY_SCHEDULED")
                    .message(String.format("[%s] %s (retrying in %ds)", errorCode, errorMessage, backoffSeconds))
                    .durationMs(durationMs)
                    .executedAt(Instant.now())
                    .build());

            eventPublisher.publishTaskUpdate("TASK_RETRY_SCHEDULED", saved);
            eventPublisher.publishNotification(
                    saved.getId(),
                    "WARNING",
                    "Retry Scheduled",
                    String.format("#%d '%s' failed (%s). Retry %d/%d in %ds.",
                            saved.getId(), saved.getTitle(), errorCode, nextRetryCount, saved.getMaxRetries(), backoffSeconds)
            );
            log.warn("Task ID={} failed on attempt {}; scheduled retry in {}s", saved.getId(), attemptNumber, backoffSeconds);
        } else {
            task.setStatus(TaskStatus.DEAD_LETTER);
            task.setCompletedAt(Instant.now());
            Task saved = taskRepository.save(task);

            executionLogRepository.save(TaskExecutionLog.builder()
                    .taskId(saved.getId())
                    .attemptNumber(attemptNumber)
                    .workerId(workerId)
                    .outcome("DEAD_LETTER")
                    .message(String.format("[%s] %s (retries exhausted)", errorCode, errorMessage))
                    .durationMs(durationMs)
                    .executedAt(Instant.now())
                    .build());

            eventPublisher.publishTaskUpdate("TASK_DEAD_LETTER", saved);
            eventPublisher.publishNotification(
                    saved.getId(),
                    "ERROR",
                    "Task Moved to Dead Letter",
                    String.format("#%d '%s' exhausted all %d retries: %s",
                            saved.getId(), saved.getTitle(), saved.getMaxRetries(), errorMessage)
            );
            log.error("Task ID={} moved to DEAD_LETTER after {} attempts: {}", saved.getId(), attemptNumber, errorMessage);
        }
    }

    public long calculateExponentialBackoffSeconds(int retryAttempt) {
        long safeBase = baseBackoffSeconds > 0 ? baseBackoffSeconds : 5L;
        return safeBase * (1L << Math.min(retryAttempt - 1, 10));
    }
}
