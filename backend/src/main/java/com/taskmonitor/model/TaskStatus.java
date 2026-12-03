package com.taskmonitor.model;

public enum TaskStatus {
    PENDING,
    RUNNING,
    COMPLETED,
    RETRY_SCHEDULED,
    DEAD_LETTER,
    CANCELLED
}
