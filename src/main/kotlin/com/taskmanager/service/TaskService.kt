package com.taskmanager.service

import com.taskmanager.dto.CreateTaskRequest
import com.taskmanager.dto.PageResponse
import com.taskmanager.dto.TaskResponse
import com.taskmanager.dto.UpdateStatusRequest
import com.taskmanager.exception.TaskNotFoundException
import com.taskmanager.model.Task
import com.taskmanager.model.TaskStatus
import com.taskmanager.repository.TaskRepository
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono
import reactor.core.scheduler.Schedulers
import java.time.LocalDateTime

@Service
class TaskService(private val taskRepository: TaskRepository) {

    fun createTask(request: CreateTaskRequest): Mono<TaskResponse> {
        return Mono.fromCallable {
            val now = LocalDateTime.now()
            val task = Task(
                title = request.title,
                description = request.description,
                status = TaskStatus.NEW,
                createdAt = now,
                updatedAt = now
            )
            val saved = taskRepository.save(task)
            TaskResponse.from(saved)
        }.subscribeOn(Schedulers.boundedElastic())
    }

    fun getTaskById(id: Long): Mono<TaskResponse> {
        return Mono.fromCallable {
            taskRepository.findById(id)
                ?: throw TaskNotFoundException(id)
        }
            .map { TaskResponse.from(it) }
            .subscribeOn(Schedulers.boundedElastic())
    }

    fun getTasks(page: Int, size: Int, status: TaskStatus?): Mono<PageResponse<TaskResponse>> {
        return Mono.fromCallable {
            val tasks = taskRepository.findAll(page, size, status)
            val totalElements = taskRepository.countAll(status)
            val totalPages = if (totalElements == 0L) 0 else ((totalElements + size - 1) / size).toInt()

            PageResponse(
                content = tasks.map { TaskResponse.from(it) },
                page = page,
                size = size,
                totalElements = totalElements,
                totalPages = totalPages
            )
        }.subscribeOn(Schedulers.boundedElastic())
    }

    fun updateStatus(id: Long, request: UpdateStatusRequest): Mono<TaskResponse> {
        return Mono.fromCallable {
            val updated = taskRepository.updateStatus(id, request.status)
            if (!updated) {
                throw TaskNotFoundException(id)
            }
            taskRepository.findById(id)
                ?: throw TaskNotFoundException(id)
        }
            .map { TaskResponse.from(it) }
            .subscribeOn(Schedulers.boundedElastic())
    }

    fun deleteTask(id: Long): Mono<Void> {
        return Mono.fromCallable {
            val deleted = taskRepository.deleteById(id)
            if (!deleted) {
                throw TaskNotFoundException(id)
            }
        }
            .then()
            .subscribeOn(Schedulers.boundedElastic())
    }
}
