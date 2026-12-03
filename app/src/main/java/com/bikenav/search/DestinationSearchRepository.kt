package com.bikenav.search

import com.bikenav.core.Destination
import com.bikenav.storage.SavedDestinationStore
import com.mapbox.geojson.Point
import com.mapbox.search.autocomplete.PlaceAutocomplete
import com.mapbox.search.autocomplete.PlaceAutocompleteSuggestion
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

class DestinationSearchRepository(
    private val savedStore: SavedDestinationStore,
) {
    private val autocomplete = PlaceAutocomplete.create(locationProvider = null)
    private val suggestionMutex = Mutex()
    private val suggestions = mutableMapOf<String, PlaceAutocompleteSuggestion>()

    suspend fun search(query: String, proximity: Point?): Result<List<Destination>> {
        val cleanQuery = query.trim().take(MAX_QUERY_LENGTH)
        if (cleanQuery.isEmpty()) return Result.success(emptyList())
        return runCatching {
            val response = autocomplete.suggestions(cleanQuery)
            val values = response.value ?: throw (response.error ?: IllegalStateException("Search unavailable"))
            val ids = values.map { UUID.randomUUID().toString() }
            suggestionMutex.withLock {
                suggestions.clear()
                values.forEachIndexed { index, suggestion -> suggestions[ids[index]] = suggestion }
            }
            values.mapIndexed { index, suggestion ->
                Destination(
                    id = ids[index],
                    name = suggestion.name,
                    address = suggestion.formattedAddress.orEmpty(),
                    latitude = suggestion.coordinate?.latitude() ?: 0.0,
                    longitude = suggestion.coordinate?.longitude() ?: 0.0,
                )
            }
        }
    }

    suspend fun selectSearchResult(id: String): Result<Destination> {
        val suggestion = suggestionMutex.withLock { suggestions[id] }
            ?: return Result.failure(IllegalArgumentException("Search result expired. Search again."))
        return runCatching {
            val response = autocomplete.select(suggestion)
            val result = response.value ?: throw (response.error ?: IllegalStateException("Could not select destination"))
            Destination(
                id = result.id,
                name = result.name,
                address = result.address?.formattedAddress ?: suggestion.formattedAddress.orEmpty(),
                latitude = result.coordinate.latitude(),
                longitude = result.coordinate.longitude(),
            )
        }
    }

    suspend fun selectSavedDestination(id: String): Destination? = savedStore.find(id)

    fun searchSaved(query: String): List<Destination> = savedStore.search(query)

    private companion object {
        const val MAX_QUERY_LENGTH = 256
    }
}
