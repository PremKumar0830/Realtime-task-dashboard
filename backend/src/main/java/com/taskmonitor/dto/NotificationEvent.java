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
public class NotificationEvent {
    private String id;
    private Long taskId;
    private String severity; // INFO, SUCCESS, WARNING, ERROR
    private String title;
    private String message;
    private Instant timestamp;
}
