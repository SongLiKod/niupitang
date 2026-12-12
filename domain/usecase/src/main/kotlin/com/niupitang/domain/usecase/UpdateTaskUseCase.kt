package com.niupitang.domain.usecase

import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.TaskState
import javax.inject.Inject

class UpdateTaskUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val coordinator: TaskScheduleCoordinator,
    private val reopenTask: ReopenTaskUseCase,
) {
    suspend operator fun invoke(task: Task): ValidationResult {
        val editingTerminal = task.state == TaskState.DONE || task.state == TaskState.ARCHIVED
        val candidate = if (editingTerminal) {
            reopenTask.prepare(task) ?: return ValidationResult.Invalid(
                "这个任务没有可用的下一次提醒时间。请调整触发日期、截止日期或规则后再保存。",
            )
        } else {
            task
        }
        val l4Count = if (candidate.strengthLevel == StrengthLevel.L4) {
            taskRepository.countLevel(StrengthLevel.L4).let { count ->
                if (candidate.id != 0L) {
                    val old = taskRepository.get(candidate.id)
                    if (old?.strengthLevel == StrengthLevel.L4) (count - 1).coerceAtLeast(0) else count
                } else count
            }
        } else {
            0
        }
        val result = TaskValidator.validate(candidate, l4Count)
        if (result is ValidationResult.Valid) coordinator.persistAndSchedule(candidate)
        return result
    }
}
