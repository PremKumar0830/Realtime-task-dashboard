package com.taskmonitor.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskUpdateEvent {
    private String eventType;
    private TaskResponse task;
    private Instant timestamp;
}
