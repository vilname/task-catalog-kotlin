package com.taskmanager.service

import com.taskmanager.dto.CreateTaskRequest
import com.taskmanager.dto.UpdateStatusRequest
import com.taskmanager.exception.TaskNotFoundException
import com.taskmanager.model.Task
import com.taskmanager.model.TaskStatus
import com.taskmanager.repository.TaskRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import reactor.test.StepVerifier
import java.time.LocalDateTime

class TaskServiceTest {

    private lateinit var taskRepository: TaskRepository
    private lateinit var taskService: TaskService

    private val now = LocalDateTime.of(2026, 3, 26, 12, 0, 0)

    private val sampleTask = Task(
        id = 1L,
        title = "Prepare report",
        description = "Monthly financial report",
        status = TaskStatus.NEW,
        createdAt = now,
        updatedAt = now
    )

    @BeforeEach
    fun setUp() {
        taskRepository = mockk()
        taskService = TaskService(taskRepository)
    }

    @Test
    fun `should create task successfully`() {
        val request = CreateTaskRequest(title = "Prepare report", description = "Monthly financial report")

        every { taskRepository.save(any()) } returns sampleTask

        StepVerifier.create(taskService.createTask(request))
            .assertNext { response ->
                assertEquals(1L, response.id)
                assertEquals("Prepare report", response.title)
                assertEquals("Monthly financial report", response.description)
                assertEquals(TaskStatus.NEW, response.status)
                assertNotNull(response.createdAt)
                assertNotNull(response.updatedAt)
            }
            .verifyComplete()

        verify(exactly = 1) { taskRepository.save(any()) }
    }

    @Test
    fun `should get task by id successfully`() {
        every { taskRepository.findById(1L) } returns sampleTask

        StepVerifier.create(taskService.getTaskById(1L))
            .assertNext { response ->
                assertEquals(1L, response.id)
                assertEquals("Prepare report", response.title)
                assertEquals(TaskStatus.NEW, response.status)
            }
            .verifyComplete()

        verify(exactly = 1) { taskRepository.findById(1L) }
    }

    @Test
    fun `should throw TaskNotFoundException when task not found`() {
        every { taskRepository.findById(99L) } returns null

        StepVerifier.create(taskService.getTaskById(99L))
            .expectErrorMatches { it is TaskNotFoundException && it.taskId == 99L }
            .verify()

        verify(exactly = 1) { taskRepository.findById(99L) }
    }

    @Test
    fun `should update task status successfully`() {
        val updatedTask = sampleTask.copy(status = TaskStatus.DONE, updatedAt = now.plusHours(1))
        val request = UpdateStatusRequest(status = TaskStatus.DONE)

        every { taskRepository.updateStatus(1L, TaskStatus.DONE) } returns true
        every { taskRepository.findById(1L) } returns updatedTask

        StepVerifier.create(taskService.updateStatus(1L, request))
            .assertNext { response ->
                assertEquals(1L, response.id)
                assertEquals(TaskStatus.DONE, response.status)
            }
            .verifyComplete()

        verify(exactly = 1) { taskRepository.updateStatus(1L, TaskStatus.DONE) }
        verify(exactly = 1) { taskRepository.findById(1L) }
    }

    @Test
    fun `should throw TaskNotFoundException when updating non-existent task`() {
        val request = UpdateStatusRequest(status = TaskStatus.DONE)

        every { taskRepository.updateStatus(99L, TaskStatus.DONE) } returns false

        StepVerifier.create(taskService.updateStatus(99L, request))
            .expectErrorMatches { it is TaskNotFoundException && it.taskId == 99L }
            .verify()

        verify(exactly = 1) { taskRepository.updateStatus(99L, TaskStatus.DONE) }
    }

    @Test
    fun `should delete task successfully`() {
        every { taskRepository.deleteById(1L) } returns true

        StepVerifier.create(taskService.deleteTask(1L))
            .verifyComplete()

        verify(exactly = 1) { taskRepository.deleteById(1L) }
    }

    @Test
    fun `should throw TaskNotFoundException when deleting non-existent task`() {
        every { taskRepository.deleteById(99L) } returns false

        StepVerifier.create(taskService.deleteTask(99L))
            .expectErrorMatches { it is TaskNotFoundException && it.taskId == 99L }
            .verify()

        verify(exactly = 1) { taskRepository.deleteById(99L) }
    }

    @Test
    fun `should get tasks with pagination`() {
        val tasks = listOf(sampleTask)

        every { taskRepository.findAll(0, 10, null) } returns tasks
        every { taskRepository.countAll(null) } returns 1L

        StepVerifier.create(taskService.getTasks(0, 10, null))
            .assertNext { response ->
                assertEquals(1, response.content.size)
                assertEquals(0, response.page)
                assertEquals(10, response.size)
                assertEquals(1L, response.totalElements)
                assertEquals(1, response.totalPages)
                assertEquals("Prepare report", response.content[0].title)
            }
            .verifyComplete()

        verify(exactly = 1) { taskRepository.findAll(0, 10, null) }
        verify(exactly = 1) { taskRepository.countAll(null) }
    }

    @Test
    fun `should get tasks with status filter`() {
        val tasks = listOf(sampleTask)

        every { taskRepository.findAll(0, 10, TaskStatus.NEW) } returns tasks
        every { taskRepository.countAll(TaskStatus.NEW) } returns 1L

        StepVerifier.create(taskService.getTasks(0, 10, TaskStatus.NEW))
            .assertNext { response ->
                assertEquals(1, response.content.size)
                assertEquals(TaskStatus.NEW, response.content[0].status)
                assertEquals(1L, response.totalElements)
            }
            .verifyComplete()

        verify(exactly = 1) { taskRepository.findAll(0, 10, TaskStatus.NEW) }
        verify(exactly = 1) { taskRepository.countAll(TaskStatus.NEW) }
    }

    @Test
    fun `should return empty page when no tasks found`() {
        every { taskRepository.findAll(0, 10, TaskStatus.CANCELLED) } returns emptyList()
        every { taskRepository.countAll(TaskStatus.CANCELLED) } returns 0L

        StepVerifier.create(taskService.getTasks(0, 10, TaskStatus.CANCELLED))
            .assertNext { response ->
                assertEquals(0, response.content.size)
                assertEquals(0L, response.totalElements)
                assertEquals(0, response.totalPages)
            }
            .verifyComplete()
    }
}
