package com.taskmanager.repository

import com.taskmanager.model.Task
import com.taskmanager.model.TaskStatus
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.jdbc.support.GeneratedKeyHolder
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.time.LocalDateTime

@Repository
class TaskRepository(private val jdbcClient: JdbcClient) {

    private val rowMapper: (ResultSet, Int) -> Task = { rs, _ ->
        Task(
            id = rs.getLong("id"),
            title = rs.getString("title"),
            description = rs.getString("description"),
            status = TaskStatus.valueOf(rs.getString("status")),
            createdAt = rs.getTimestamp("created_at").toLocalDateTime(),
            updatedAt = rs.getTimestamp("updated_at").toLocalDateTime()
        )
    }

    fun save(task: Task): Task {
        val keyHolder = GeneratedKeyHolder()
        jdbcClient.sql(
            """
            INSERT INTO tasks (title, description, status, created_at, updated_at)
            VALUES (:title, :description, :status, :createdAt, :updatedAt)
            """
        )
            .param("title", task.title)
            .param("description", task.description)
            .param("status", task.status.name)
            .param("createdAt", task.createdAt)
            .param("updatedAt", task.updatedAt)
            .update(keyHolder)

        val generatedId = keyHolder.keys?.get("ID")?.toString()?.toLong()
            ?: throw IllegalStateException("Failed to retrieve generated id")

        return task.copy(id = generatedId)
    }

    fun findById(id: Long): Task? {
        return jdbcClient.sql("SELECT * FROM tasks WHERE id = :id")
            .param("id", id)
            .query(rowMapper)
            .optional()
            .orElse(null)
    }

    fun findAll(page: Int, size: Int, status: TaskStatus?): List<Task> {
        val offset = page * size

        return if (status != null) {
            jdbcClient.sql(
                """
                SELECT * FROM tasks
                WHERE status = :status
                ORDER BY created_at DESC
                LIMIT :limit OFFSET :offset
                """
            )
                .param("status", status.name)
                .param("limit", size)
                .param("offset", offset)
                .query(rowMapper)
                .list()
        } else {
            jdbcClient.sql(
                """
                SELECT * FROM tasks
                ORDER BY created_at DESC
                LIMIT :limit OFFSET :offset
                """
            )
                .param("limit", size)
                .param("offset", offset)
                .query(rowMapper)
                .list()
        }
    }

    fun countAll(status: TaskStatus?): Long {
        return if (status != null) {
            jdbcClient.sql("SELECT COUNT(*) FROM tasks WHERE status = :status")
                .param("status", status.name)
                .query(Long::class.java)
                .single()
        } else {
            jdbcClient.sql("SELECT COUNT(*) FROM tasks")
                .query(Long::class.java)
                .single()
        }
    }

    fun updateStatus(id: Long, status: TaskStatus): Boolean {
        val updatedRows = jdbcClient.sql(
            """
            UPDATE tasks SET status = :status, updated_at = :updatedAt
            WHERE id = :id
            """
        )
            .param("status", status.name)
            .param("updatedAt", LocalDateTime.now())
            .param("id", id)
            .update()

        return updatedRows > 0
    }

    fun deleteById(id: Long): Boolean {
        val deletedRows = jdbcClient.sql("DELETE FROM tasks WHERE id = :id")
            .param("id", id)
            .update()

        return deletedRows > 0
    }
}
