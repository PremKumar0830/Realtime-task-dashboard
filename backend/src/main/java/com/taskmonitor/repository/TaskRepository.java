package com.taskmonitor.repository;

import com.taskmonitor.model.Task;
import com.taskmonitor.model.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {

    /**
     * Claims due tasks atomically using PostgreSQL row-level locking with SKIP LOCKED.
     * Prevents concurrent workers from reading or executing the same task twice while
     * leveraging the composite index (status, priority_weight DESC, scheduled_at ASC).
     */
    @Query(value = """
            SELECT * FROM tasks
            WHERE status IN ('PENDING', 'RETRY_SCHEDULED')
              AND scheduled_at <= :now
            ORDER BY priority_weight DESC, scheduled_at ASC
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<Task> findAndLockDueTasks(@Param("now") Instant now, @Param("batchSize") int batchSize);

    /**
     * Finds tasks stuck in RUNNING state beyond the stale lock threshold (e.g. crashed worker).
     */
    @Query(value = """
            SELECT * FROM tasks
            WHERE status = 'RUNNING'
              AND updated_at < :staleCutoff
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<Task> findAndLockStaleRunningTasks(@Param("staleCutoff") Instant staleCutoff,
                                            @Param("batchSize") int batchSize);

    List<Task> findAllByOrderByCreatedAtDesc();

    List<Task> findByStatusOrderByCreatedAtDesc(TaskStatus status);

    long countByStatus(TaskStatus status);
}
