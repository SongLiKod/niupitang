package com.niupitang.data.repository

import com.niupitang.data.database.LocationPresetDao
import com.niupitang.domain.model.LocationPreset
import com.niupitang.domain.model.LocationPresetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class LocationPresetRepositoryImpl @Inject constructor(
    private val dao: LocationPresetDao,
) : LocationPresetRepository {
    override fun observeAll(): Flow<List<LocationPreset>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getAll(): List<LocationPreset> = dao.getAll().map { it.toDomain() }
    override suspend fun upsert(preset: LocationPreset): Long = dao.upsert(preset.toEntity())
    override suspend fun delete(id: Long) = dao.delete(id)
}
