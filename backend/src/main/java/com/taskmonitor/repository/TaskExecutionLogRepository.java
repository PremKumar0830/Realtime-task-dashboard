package com.taskmonitor.repository;

import com.taskmonitor.model.TaskExecutionLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TaskExecutionLogRepository extends JpaRepository<TaskExecutionLog, Long> {
    List<TaskExecutionLog> findByTaskIdOrderByExecutedAtDesc(Long taskId);
}
