package com.niupitang.domain.usecase

import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import javax.inject.Inject

class CreateTaskUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val coordinator: TaskScheduleCoordinator,
) {
    suspend operator fun invoke(task: Task): ValidationResult {
        val l4Count = if (task.strengthLevel == StrengthLevel.L4) {
            taskRepository.countLevel(StrengthLevel.L4)
        } else {
            0
        }
        val result = TaskValidator.validate(task, l4Count)
        if (result is ValidationResult.Valid) coordinator.persistAndSchedule(task)
        return result
    }
}
