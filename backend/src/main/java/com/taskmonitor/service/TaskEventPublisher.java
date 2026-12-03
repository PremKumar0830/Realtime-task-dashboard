package com.taskmonitor.service;

import com.taskmonitor.dto.NotificationEvent;
import com.taskmonitor.dto.TaskResponse;
import com.taskmonitor.dto.TaskUpdateEvent;
import com.taskmonitor.model.Task;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class TaskEventPublisher {

    public static final String TOPIC_TASKS = "/topic/tasks";
    public static final String TOPIC_NOTIFICATIONS = "/topic/notifications";

    private final SimpMessagingTemplate messagingTemplate;

    public void publishTaskUpdate(String eventType, Task task) {
        TaskUpdateEvent event = TaskUpdateEvent.builder()
                .eventType(eventType)
                .task(TaskResponse.fromEntity(task))
                .timestamp(Instant.now())
                .build();
        log.debug("Publishing WebSocket task update [{}] for task ID={}", eventType, task.getId());
        messagingTemplate.convertAndSend(TOPIC_TASKS, event);
    }

    public void publishNotification(Long taskId, String severity, String title, String message) {
        NotificationEvent notification = NotificationEvent.builder()
                .id(UUID.randomUUID().toString())
                .taskId(taskId)
                .severity(severity)
                .title(title)
                .message(message)
                .timestamp(Instant.now())
                .build();
        log.debug("Publishing WebSocket notification [{}] for task ID={}", severity, taskId);
        messagingTemplate.convertAndSend(TOPIC_NOTIFICATIONS, notification);
    }
}
