package com.taskmonitor.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskmonitor.exception.TransientTaskException;
import com.taskmonitor.model.Task;
import com.taskmonitor.model.TaskType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TaskJobProcessorTest {

    private TaskJobProcessor processor;

    @BeforeEach
    void setUp() {
        processor = new TaskJobProcessor(new ObjectMapper()) {
            @Override
            protected void simulateWork(long durationMs) {
                // Skip sleep during unit tests for fast execution
            }
        };
    }

    @Test
    void process_succeedsWithDefaultPayload() {
        Task task = Task.builder().id(1L).taskType(TaskType.DATA_SYNC).retryCount(0).build();
        String output = processor.process(task);
        assertThat(output).contains("DATA_SYNC");
    }

    @Test
    void process_throwsTransientErrorWhenFailTimesNotReached() {
        Task task = Task.builder()
                .id(2L)
                .taskType(TaskType.EMAIL_DISPATCH)
                .payload("{\"durationMs\": 100, \"failTimes\": 2}")
                .retryCount(1)
                .build();

        assertThatThrownBy(() -> processor.process(task))
                .isInstanceOf(TransientTaskException.class)
                .hasMessageContaining("Simulated transient error");
    }

    @Test
    void process_succeedsAfterFailTimesExhausted() {
        Task task = Task.builder()
                .id(2L)
                .taskType(TaskType.EMAIL_DISPATCH)
                .payload("{\"durationMs\": 100, \"failTimes\": 2}")
                .retryCount(2)
                .build();

        assertThat(processor.process(task)).contains("100 ms");
    }

    @Test
    void process_throwsAlwaysFailDirective() {
        Task task = Task.builder()
                .id(3L)
                .taskType(TaskType.PAYMENT_RECONCILIATION)
                .payload("{\"alwaysFail\": true}")
                .retryCount(0)
                .build();

        assertThatThrownBy(() -> processor.process(task))
                .isInstanceOf(TransientTaskException.class)
                .hasMessageContaining("Downstream service rejected");
    }
}
