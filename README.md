# Real-Time Task Monitoring & Notification Dashboard

A full-stack asynchronous task orchestration, monitoring, and real-time notification system built with **Java 17, Spring Boot 3, PostgreSQL, WebSockets (STOMP/SockJS), Angular 18, Tailwind CSS, and RxJS**.

## Key Engineering Highlights

1. **Asynchronous Execution Engine & Real-Time Push (WebSockets + RxJS)**
   - Replaces manual client polling with an event-driven architecture.
   - Background jobs execute asynchronously on a bounded `ThreadPoolTaskExecutor` (`CompletableFuture`) while task lifecycle transitions (`PENDING` -> `RUNNING` -> `COMPLETED` / `RETRY_SCHEDULED` / `DEAD_LETTER`) are pushed instantaneously via STOMP over SockJS (`/topic/tasks`, `/topic/notifications`).

2. **Concurrency Control & Database Optimization (PostgreSQL)**
   - Prevents duplicate task execution and worker race conditions using row-level pessimistic locking (`SELECT ... FOR UPDATE SKIP LOCKED`) inside short claim transactions.
   - Accelerates due-task polling and dashboard filtering via composite indexes:
     - `idx_tasks_status_priority_scheduled` on `(status, priority_weight DESC, scheduled_at ASC)`
     - `idx_tasks_status_updated` on `(status, updated_at DESC)`

3. **Standardized Failure Recovery & High Test Coverage**
   - Automatic exponential backoff retries (`baseBackoffSeconds * 2^(retryCount - 1)`) for transient failures, transitioning exhausted jobs to `DEAD_LETTER` with persisted `TaskExecutionLog` audit records.
   - Centralized REST exception handling via `@RestControllerAdvice` returning structured `ApiErrorResponse` payloads.
   - Comprehensive JUnit 5 & Mockito test suite with JaCoCo coverage enforcement (90%+ line coverage).

---

## Quick Start

### Prerequisites
- Java 17+ & Maven 3.9+
- Docker & Docker Compose (for PostgreSQL)
- Node.js 18+ & npm (for Angular frontend)

### 1. Start PostgreSQL
```bash
docker-compose up -d
```

### 2. Run the Spring Boot Backend
```bash
cd backend
mvn clean test
mvn spring-boot:run
```
- REST API: `http://localhost:8080/api/v1/tasks`
- WebSocket Endpoint: `http://localhost:8080/ws`
- Generate JaCoCo Coverage Report: `mvn clean verify` (view at `backend/target/site/jacoco/index.html`)

### 3. Run the Angular Frontend
```bash
cd frontend
npm install
npm start
```
- Dashboard UI: `http://localhost:4200`

---

## API Overview

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `POST` | `/api/v1/tasks` | Schedule a new background task |
| `GET` | `/api/v1/tasks` | List tasks (optional `?status=RUNNING` filter) |
| `GET` | `/api/v1/tasks/{id}` | Retrieve task details |
| `GET` | `/api/v1/tasks/{id}/logs` | Retrieve execution & retry audit logs |
| `POST` | `/api/v1/tasks/{id}/retry` | Manually re-queue a `DEAD_LETTER` or `CANCELLED` task |
| `POST` | `/api/v1/tasks/{id}/cancel` | Cancel a `PENDING` or `RETRY_SCHEDULED` task |
| `GET` | `/api/v1/tasks/metrics` | Live aggregate dashboard counts & success rate |

## Live Demo Tip
When creating a task from the UI, set **Simulate Fails** (e.g., `2`) or check **Force permanent failure** to observe live exponential backoff retries, WebSocket toast notifications, audit logs, and `DEAD_LETTER` recovery in real time.
