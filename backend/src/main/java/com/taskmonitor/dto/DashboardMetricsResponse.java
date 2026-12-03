package com.taskmonitor.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardMetricsResponse {
    private long totalTasks;
    private long pendingTasks;
    private long runningTasks;
    private long completedTasks;
    private long retryScheduledTasks;
    private long deadLetterTasks;
    private long cancelledTasks;
    private double successRate;
}
