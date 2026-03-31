package com.taskmanager.exception

class TaskNotFoundException(val taskId: Long) :
    RuntimeException("Task with id $taskId not found")
