package com.taskmanager.controller

import com.fasterxml.jackson.databind.ObjectMapper
import com.taskmanager.dto.CreateTaskRequest
import com.taskmanager.dto.PageResponse
import com.taskmanager.dto.TaskResponse
import com.taskmanager.dto.UpdateStatusRequest
import com.taskmanager.exception.GlobalExceptionHandler
import com.taskmanager.exception.TaskNotFoundException
import com.taskmanager.model.TaskStatus
import com.taskmanager.service.TaskService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.reactive.server.WebTestClient
import reactor.core.publisher.Mono
import java.time.LocalDateTime

class TaskControllerTest {

    private lateinit var webTestClient: WebTestClient
    private lateinit var taskService: TaskService

    private val now = LocalDateTime.of(2026, 3, 26, 12, 0, 0)

    private val sampleResponse = TaskResponse(
        id = 1L,
        title = "Prepare report",
        description = "Monthly financial report",
        status = TaskStatus.NEW,
        createdAt = now,
        updatedAt = now
    )

    @BeforeEach
    fun setUp() {
        taskService = mockk()
        val controller = TaskController(taskService)
        webTestClient = WebTestClient
            .bindToController(controller)
            .controllerAdvice(GlobalExceptionHandler())
            .build()
    }

    @Test
    fun `POST should create task and return 201`() {
        val request = CreateTaskRequest(title = "Prepare report", description = "Monthly financial report")

        every { taskService.createTask(any()) } returns Mono.just(sampleResponse)

        webTestClient.post()
            .uri("/api/tasks")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(request)
            .exchange()
            .expectStatus().isCreated
            .expectBody()
            .jsonPath("$.id").isEqualTo(1)
            .jsonPath("$.title").isEqualTo("Prepare report")
            .jsonPath("$.description").isEqualTo("Monthly financial report")
            .jsonPath("$.status").isEqualTo("NEW")
            .jsonPath("$.createdAt").exists()
            .jsonPath("$.updatedAt").exists()

        verify(exactly = 1) { taskService.createTask(any()) }
    }

    @Test
    fun `POST should return 400 when title is blank`() {
        webTestClient.post()
            .uri("/api/tasks")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(mapOf("title" to "", "description" to "Some description"))
            .exchange()
            .expectStatus().isBadRequest
    }

    @Test
    fun `POST should return 400 when title is too short`() {
        webTestClient.post()
            .uri("/api/tasks")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(mapOf("title" to "ab", "description" to "Some description"))
            .exchange()
            .expectStatus().isBadRequest
    }

    @Test
    fun `POST should return 400 when title is too long`() {
        webTestClient.post()
            .uri("/api/tasks")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(mapOf("title" to "a".repeat(101), "description" to "Some description"))
            .exchange()
            .expectStatus().isBadRequest
    }

    @Test
    fun `GET should return task by id`() {
        every { taskService.getTaskById(1L) } returns Mono.just(sampleResponse)

        webTestClient.get()
            .uri("/api/tasks/1")
            .exchange()
            .expectStatus().isOk
            .expectBody()
            .jsonPath("$.id").isEqualTo(1)
            .jsonPath("$.title").isEqualTo("Prepare report")
            .jsonPath("$.status").isEqualTo("NEW")

        verify(exactly = 1) { taskService.getTaskById(1L) }
    }

    @Test
    fun `GET should return 404 when task not found`() {
        every { taskService.getTaskById(99L) } returns Mono.error(TaskNotFoundException(99L))

        webTestClient.get()
            .uri("/api/tasks/99")
            .exchange()
            .expectStatus().isNotFound
            .expectBody()
            .jsonPath("$.message").isEqualTo("Task with id 99 not found")

        verify(exactly = 1) { taskService.getTaskById(99L) }
    }

    @Test
    fun `GET should return paginated task list`() {
        val pageResponse = PageResponse(
            content = listOf(sampleResponse),
            page = 0,
            size = 10,
            totalElements = 1L,
            totalPages = 1
        )

        every { taskService.getTasks(0, 10, null) } returns Mono.just(pageResponse)

        webTestClient.get()
            .uri("/api/tasks?page=0&size=10")
            .exchange()
            .expectStatus().isOk
            .expectBody()
            .jsonPath("$.content").isArray
            .jsonPath("$.content[0].id").isEqualTo(1)
            .jsonPath("$.page").isEqualTo(0)
            .jsonPath("$.size").isEqualTo(10)
            .jsonPath("$.totalElements").isEqualTo(1)
            .jsonPath("$.totalPages").isEqualTo(1)

        verify(exactly = 1) { taskService.getTasks(0, 10, null) }
    }

    @Test
    fun `GET should return filtered task list by status`() {
        val pageResponse = PageResponse(
            content = listOf(sampleResponse),
            page = 0,
            size = 10,
            totalElements = 1L,
            totalPages = 1
        )

        every { taskService.getTasks(0, 10, TaskStatus.NEW) } returns Mono.just(pageResponse)

        webTestClient.get()
            .uri("/api/tasks?page=0&size=10&status=NEW")
            .exchange()
            .expectStatus().isOk
            .expectBody()
            .jsonPath("$.content[0].status").isEqualTo("NEW")

        verify(exactly = 1) { taskService.getTasks(0, 10, TaskStatus.NEW) }
    }

    @Test
    fun `PATCH should update task status`() {
        val updatedResponse = sampleResponse.copy(status = TaskStatus.DONE)
        val request = UpdateStatusRequest(status = TaskStatus.DONE)

        every { taskService.updateStatus(1L, any()) } returns Mono.just(updatedResponse)

        webTestClient.patch()
            .uri("/api/tasks/1/status")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(request)
            .exchange()
            .expectStatus().isOk
            .expectBody()
            .jsonPath("$.id").isEqualTo(1)
            .jsonPath("$.status").isEqualTo("DONE")

        verify(exactly = 1) { taskService.updateStatus(1L, any()) }
    }

    @Test
    fun `PATCH should return 404 when updating non-existent task`() {
        val request = UpdateStatusRequest(status = TaskStatus.DONE)

        every { taskService.updateStatus(99L, any()) } returns Mono.error(TaskNotFoundException(99L))

        webTestClient.patch()
            .uri("/api/tasks/99/status")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(request)
            .exchange()
            .expectStatus().isNotFound

        verify(exactly = 1) { taskService.updateStatus(99L, any()) }
    }

    @Test
    fun `DELETE should return 204 No Content`() {
        every { taskService.deleteTask(1L) } returns Mono.empty()

        webTestClient.delete()
            .uri("/api/tasks/1")
            .exchange()
            .expectStatus().isNoContent

        verify(exactly = 1) { taskService.deleteTask(1L) }
    }

    @Test
    fun `DELETE should return 404 when task not found`() {
        every { taskService.deleteTask(99L) } returns Mono.error(TaskNotFoundException(99L))

        webTestClient.delete()
            .uri("/api/tasks/99")
            .exchange()
            .expectStatus().isNotFound

        verify(exactly = 1) { taskService.deleteTask(99L) }
    }
}
