package com.bikenav.storage

import android.content.Context
import com.bikenav.core.Destination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

class SavedDestinationStore(private val file: File) {
    constructor(context: Context) : this(File(context.filesDir, "saved_destinations.json"))

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val _destinations = MutableStateFlow<List<Destination>>(emptyList())
    val destinations: StateFlow<List<Destination>> = _destinations.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        mutex.withLock {
            _destinations.value = readLocked()
        }
    }

    suspend fun save(destination: Destination) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val updated = listOf(destination) + readLocked().filterNot { it.id == destination.id }
            writeLocked(updated.take(MAX_DESTINATIONS))
            _destinations.value = updated.take(MAX_DESTINATIONS)
        }
    }

    suspend fun find(id: String): Destination? = mutex.withLock {
        _destinations.value.firstOrNull { it.id == id }
    }

    fun search(query: String): List<Destination> {
        val normalized = query.trim().lowercase()
        val source = _destinations.value
        if (normalized.isEmpty()) return source.take(MAX_RESULTS)
        return source.filter {
            it.name.lowercase().contains(normalized) || it.address.lowercase().contains(normalized)
        }.take(MAX_RESULTS)
    }

    private fun readLocked(): List<Destination> = runCatching {
        if (!file.exists()) return@runCatching emptyList()
        json.decodeFromString(ListSerializer(Destination.serializer()), file.readText())
    }.getOrElse { emptyList() }

    private fun writeLocked(destinations: List<Destination>) {
        val temporary = File(file.parentFile, "${file.name}.tmp")
        temporary.writeText(json.encodeToString(ListSerializer(Destination.serializer()), destinations))
        if (file.exists() && !file.delete()) {
            temporary.delete()
            error("Could not update saved destinations")
        }
        if (!temporary.renameTo(file)) {
            temporary.delete()
            error("Could not save destinations")
        }
    }

    private companion object {
        const val MAX_DESTINATIONS = 20
        const val MAX_RESULTS = 8
    }
}
