package com.bikenav.storage

import com.bikenav.core.Destination
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SavedDestinationStoreTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun savesReloadsDeduplicatesAndFilters() = runTest {
        val file = File(temporary.root, "destinations.json")
        val store = SavedDestinationStore(file)
        val palace = Destination("1", "Bengaluru Palace", "Palace Road", 12.99, 77.59)
        val park = Destination("2", "Cubbon Park", "Kasturba Road", 12.97, 77.59)
        store.save(park)
        store.save(palace)
        store.save(park)

        assertEquals(listOf(park, palace), store.destinations.value)
        assertEquals(listOf(palace), store.search("palace"))

        val reloaded = SavedDestinationStore(file)
        reloaded.load()
        assertEquals(listOf(park, palace), reloaded.destinations.value)
        assertEquals(park, reloaded.find("2"))
    }

    @Test
    fun missingOrInvalidFileBecomesEmpty() = runTest {
        val file = File(temporary.root, "invalid.json")
        file.writeText("not-json")
        val store = SavedDestinationStore(file)
        store.load()
        assertEquals(emptyList<Destination>(), store.destinations.value)
    }
}
