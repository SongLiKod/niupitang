package com.niupitang.service.location

import com.niupitang.core.common.AppLogger
import com.niupitang.domain.model.LocationPreset
import com.niupitang.domain.model.LocationPresetRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskMockLocationHook
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 任务提醒期间临时接管模拟定位。
 *
 * 只有存在多个任务同时催办时才需要记录队列：最后一个任务结束时回落到仍处于
 * 绑定状态的那个提醒，避免 A 任务完成把 B 任务正在用的模拟位置一起关掉。
 */
@Singleton
class TaskMockLocationCoordinator @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val presetRepository: LocationPresetRepository,
    private val mockLocation: MockLocationController,
    private val logger: AppLogger,
) : TaskMockLocationHook {

    private val active = LinkedHashMap<Long, LocationPreset>()
    private var ownerTaskId: Long? = null

    override suspend fun startForTask(task: Task) {
        val presetId = task.locationPresetId ?: return
        val settings = runCatching { settingsRepository.current() }.getOrNull() ?: return
        if (!settings.mockLocationEnabled) {
            logger.d(TAG, "skip mock location for task ${task.id}: master switch off")
            return
        }
        val preset = runCatching { presetRepository.getAll() }
            .getOrDefault(emptyList())
            .firstOrNull { it.id == presetId }
        if (preset == null) {
            logger.w(TAG, "skip mock location for task ${task.id}: preset $presetId missing")
            return
        }
        synchronized(this) {
            val result = applyPreset(preset)
            if (result.isSuccess) {
                active[task.id] = preset
                ownerTaskId = task.id
            } else {
                logger.w(
                    TAG,
                    "start mock location for task ${task.id} failed: ${result.exceptionOrNull()?.message}",
                    result.exceptionOrNull(),
                )
            }
        }
    }

    override fun stopForTask(taskId: Long) {
        synchronized(this) {
            active.remove(taskId)
            if (ownerTaskId != taskId) return
            val fallback = active.entries.lastOrNull()
            if (fallback == null) {
                ownerTaskId = null
                runCatching { mockLocation.stop() }
                return
            }
            val result = applyPreset(fallback.value)
            if (result.isSuccess) {
                ownerTaskId = fallback.key
            } else {
                logger.w(
                    TAG,
                    "restore mock location for task ${fallback.key} failed: ${result.exceptionOrNull()?.message}",
                    result.exceptionOrNull(),
                )
                active.remove(fallback.key)
                ownerTaskId = null
                runCatching { mockLocation.stop() }
            }
        }
    }

    private fun applyPreset(preset: LocationPreset): Result<Unit> {
        mockLocation.refreshAuthorization()
        val result = mockLocation.start(
            lat = preset.lat,
            lng = preset.lng,
            address = preset.address,
            intervalMs = 1000L,
        )
        if (result.isSuccess) {
            mockLocation.setPickedLocation(preset.lat, preset.lng, preset.address, preset.id)
        }
        return result
    }

    companion object {
        private const val TAG = "TaskMockLocation"
    }
}
