package com.taskmonitor.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskmonitor.dto.CreateTaskRequest;
import com.taskmonitor.dto.DashboardMetricsResponse;
import com.taskmonitor.dto.TaskResponse;
import com.taskmonitor.exception.GlobalExceptionHandler;
import com.taskmonitor.exception.InvalidTaskStateException;
import com.taskmonitor.exception.TaskNotFoundException;
import com.taskmonitor.model.TaskExecutionLog;
import com.taskmonitor.model.TaskPriority;
import com.taskmonitor.model.TaskStatus;
import com.taskmonitor.model.TaskType;
import com.taskmonitor.service.TaskService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TaskController.class)
@Import(GlobalExceptionHandler.class)
class TaskControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private TaskService taskService;

    @Test
    void createTask_returns201WhenValid() throws Exception {
        CreateTaskRequest request = CreateTaskRequest.builder()
                .title("Nightly Sync")
                .taskType(TaskType.DATA_SYNC)
                .priority(TaskPriority.HIGH)
                .maxRetries(3)
                .build();

        TaskResponse response = TaskResponse.builder()
                .id(1L)
                .title("Nightly Sync")
                .status(TaskStatus.PENDING)
                .priority(TaskPriority.HIGH)
                .build();

        when(taskService.createTask(any(CreateTaskRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void createTask_returns400WithValidationErrorsWhenInvalid() throws Exception {
        CreateTaskRequest invalid = CreateTaskRequest.builder().title("").build();

        mockMvc.perform(post("/api/v1/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.validationErrors.title").exists());
    }

    @Test
    void getTask_returns404WhenNotFound() throws Exception {
        when(taskService.getTaskById(404L)).thenThrow(new TaskNotFoundException(404L));

        mockMvc.perform(get("/api/v1/tasks/404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("TASK_NOT_FOUND"));
    }

    @Test
    void retryTask_returns409OnInvalidState() throws Exception {
        when(taskService.retryTask(5L)).thenThrow(new InvalidTaskStateException("Cannot retry RUNNING task"));

        mockMvc.perform(post("/api/v1/tasks/5/retry"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("INVALID_TASK_STATE"));
    }

    @Test
    void listTasksAndLogsAndMetrics_return200() throws Exception {
        when(taskService.getTasks(null)).thenReturn(List.of(TaskResponse.builder().id(1L).title("Job").build()));
        when(taskService.getExecutionLogs(1L)).thenReturn(List.of(TaskExecutionLog.builder().id(1L).taskId(1L).outcome("SUCCESS").build()));
        when(taskService.getMetrics()).thenReturn(DashboardMetricsResponse.builder().totalTasks(1).successRate(100.0).build());
        when(taskService.cancelTask(1L)).thenReturn(TaskResponse.builder().id(1L).status(TaskStatus.CANCELLED).build());

        mockMvc.perform(get("/api/v1/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1));

        mockMvc.perform(get("/api/v1/tasks/1/logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].outcome").value("SUCCESS"));

        mockMvc.perform(get("/api/v1/tasks/metrics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTasks").value(1));

        mockMvc.perform(post("/api/v1/tasks/1/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void unexpectedException_returns500StandardizedPayload() throws Exception {
        when(taskService.getTaskById(999L)).thenThrow(new RuntimeException("DB connection lost"));

        mockMvc.perform(get("/api/v1/tasks/999"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.errorCode").value("INTERNAL_SERVER_ERROR"));
    }
}
