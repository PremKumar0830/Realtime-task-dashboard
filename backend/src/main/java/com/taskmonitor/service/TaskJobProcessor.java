package com.taskmonitor.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskmonitor.exception.TransientTaskException;
import com.taskmonitor.model.Task;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class TaskJobProcessor {

    private final ObjectMapper objectMapper;

    /**
     * Executes the task workload. Supports optional JSON payload directives for live demo/testing:
     * - {"durationMs": 1500} -> simulates processing time
     * - {"failTimes": 2}     -> triggers a transient failure for the first N attempts
     * - {"alwaysFail": true} -> triggers repeated failures to test DEAD_LETTER handling
     */
    public String process(Task task) {
        long durationMs = 1200L;
        int failTimes = 0;
        boolean alwaysFail = false;

        if (task.getPayload() != null && !task.getPayload().isBlank()) {
            try {
                JsonNode node = objectMapper.readTree(task.getPayload());
                if (node.has("durationMs")) {
                    durationMs = Math.min(Math.max(node.get("durationMs").asLong(1200L), 50L), 15000L);
                }
                if (node.has("failTimes")) {
                    failTimes = node.get("failTimes").asInt(0);
                }
                if (node.has("alwaysFail")) {
                    alwaysFail = node.get("alwaysFail").asBoolean(false);
                }
            } catch (Exception ex) {
                log.debug("Task ID={} payload is plain text rather than JSON; using defaults", task.getId());
            }
        }

        simulateWork(durationMs);

        if (alwaysFail) {
            throw new TransientTaskException(
                    "DOWNSTREAM_UNAVAILABLE",
                    "Downstream service rejected request for task type " + task.getTaskType()
            );
        }

        if (task.getRetryCount() < failTimes) {
            throw new TransientTaskException(
                    "TRANSIENT_IO_ERROR",
                    "Simulated transient error on attempt " + (task.getRetryCount() + 1)
                            + " of " + (failTimes + 1)
            );
        }

        return "Processed " + task.getTaskType() + " successfully in " + durationMs + " ms";
    }

    protected void simulateWork(long durationMs) {
        try {
            Thread.sleep(durationMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TransientTaskException("WORKER_INTERRUPTED", "Worker thread was interrupted");
        }
    }
}
