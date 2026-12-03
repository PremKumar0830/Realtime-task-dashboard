package com.taskmonitor.service;

import com.taskmonitor.dto.NotificationEvent;
import com.taskmonitor.dto.TaskUpdateEvent;
import com.taskmonitor.model.Task;
import com.taskmonitor.model.TaskPriority;
import com.taskmonitor.model.TaskStatus;
import com.taskmonitor.model.TaskType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TaskEventPublisherTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private TaskEventPublisher eventPublisher;

    @Test
    void publishTaskUpdate_broadcastsToTasksTopic() {
        Task task = Task.builder()
                .id(12L)
                .title("Cache Refresh")
                .taskType(TaskType.CACHE_WARMUP)
                .priority(TaskPriority.MEDIUM)
                .status(TaskStatus.RUNNING)
                .build();

        eventPublisher.publishTaskUpdate("TASK_STARTED", task);

        ArgumentCaptor<TaskUpdateEvent> captor = ArgumentCaptor.forClass(TaskUpdateEvent.class);
        verify(messagingTemplate).convertAndSend(eq(TaskEventPublisher.TOPIC_TASKS), captor.capture());
        assertThat(captor.getValue().getEventType()).isEqualTo("TASK_STARTED");
        assertThat(captor.getValue().getTask().getId()).isEqualTo(12L);
    }

    @Test
    void publishNotification_broadcastsToNotificationsTopic() {
        eventPublisher.publishNotification(12L, "SUCCESS", "Completed", "Finished cleanly");

        ArgumentCaptor<NotificationEvent> captor = ArgumentCaptor.forClass(NotificationEvent.class);
        verify(messagingTemplate).convertAndSend(eq(TaskEventPublisher.TOPIC_NOTIFICATIONS), captor.capture());
        assertThat(captor.getValue().getTaskId()).isEqualTo(12L);
        assertThat(captor.getValue().getSeverity()).isEqualTo("SUCCESS");
        assertThat(captor.getValue().getId()).isNotBlank();
    }
}
