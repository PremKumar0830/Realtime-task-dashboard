package com.taskmonitor.dto;

import com.taskmonitor.model.Task;
import com.taskmonitor.model.TaskPriority;
import com.taskmonitor.model.TaskStatus;
import com.taskmonitor.model.TaskType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskResponse {

    private Long id;
    private String title;
    private String description;
    private TaskType taskType;
    private TaskStatus status;
    private TaskPriority priority;
    private String payload;
    private int retryCount;
    private int maxRetries;
    private String workerId;
    private String errorCode;
    private String errorMessage;
    private Instant scheduledAt;
    private Instant startedAt;
    private Instant completedAt;
    private Instant createdAt;
    private Instant updatedAt;

    public static TaskResponse fromEntity(Task task) {
        return TaskResponse.builder()
                .id(task.getId())
                .title(task.getTitle())
                .description(task.getDescription())
                .taskType(task.getTaskType())
                .status(task.getStatus())
                .priority(task.getPriority())
                .payload(task.getPayload())
                .retryCount(task.getRetryCount())
                .maxRetries(task.getMaxRetries())
                .workerId(task.getWorkerId())
                .errorCode(task.getErrorCode())
                .errorMessage(task.getErrorMessage())
                .scheduledAt(task.getScheduledAt())
                .startedAt(task.getStartedAt())
                .completedAt(task.getCompletedAt())
                .createdAt(task.getCreatedAt())
                .updatedAt(task.getUpdatedAt())
                .build();
    }
}
