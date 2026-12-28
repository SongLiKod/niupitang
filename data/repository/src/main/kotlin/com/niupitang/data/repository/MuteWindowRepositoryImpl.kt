package com.niupitang.data.repository

import com.niupitang.data.database.MuteWindowDao
import com.niupitang.data.database.MuteWindowEntity
import com.niupitang.domain.model.MuteSource
import com.niupitang.domain.model.MuteWindow
import com.niupitang.domain.model.MuteWindowRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MuteWindowRepositoryImpl @Inject constructor(
    private val dao: MuteWindowDao,
) : MuteWindowRepository {
    override fun observeAll(): Flow<List<MuteWindow>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getAll(): List<MuteWindow> = dao.getAll().map { it.toDomain() }

    override suspend fun get(id: Long): MuteWindow? = dao.get(id)?.toDomain()

    override suspend fun activeAt(now: Instant): List<MuteWindow> =
        dao.activeAt(now.toEpochMilli()).map { it.toDomain() }

    override suspend fun save(window: MuteWindow): Long {
        val entity = window.toEntity()
        return if (window.id > 0L) {
            dao.update(entity)
            window.id
        } else {
            dao.insert(entity)
        }
    }

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun deleteAll() = dao.deleteAll()

    override suspend fun deleteEnded(now: Instant): Int = dao.deleteEnded(now.toEpochMilli())
}

private fun MuteWindowEntity.toDomain(): MuteWindow = MuteWindow(
    id = id,
    startAt = Instant.ofEpochMilli(startAt),
    endAt = Instant.ofEpochMilli(endAt),
    label = label,
    source = enumOrDefault(source, MuteSource.CUSTOM),
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
)

private fun MuteWindow.toEntity(): MuteWindowEntity = MuteWindowEntity(
    id = id,
    startAt = startAt.toEpochMilli(),
    endAt = endAt.toEpochMilli(),
    label = label,
    source = source.name,
    createdAt = createdAt.toEpochMilli(),
    updatedAt = updatedAt.toEpochMilli(),
)
