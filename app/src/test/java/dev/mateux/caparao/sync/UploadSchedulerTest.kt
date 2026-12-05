package dev.mateux.caparao.sync

import dev.mateux.caparao.data.local.SettingsStore
import dev.mateux.caparao.ui.FakePreferences
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class UploadSchedulerTest {
    private val settings = SettingsStore(FakePreferences())
    private val queue = FakeUploadQueue()
    private val scheduler = UploadScheduler(settings.server, queue) { listOf("b1", "b2") }

    @Test
    fun noJobIsEnqueuedWithoutAServer() = runBlocking {
        scheduler.brewSaved("b1")
        scheduler.resendUnsynced()
        assertEquals(emptyList<String>(), queue.calls)
    }

    @Test
    fun aUrlWithoutATokenIsNotAServer() = runBlocking {
        settings.server.saveServer("https://coffee.example.com", " ")
        scheduler.brewSaved("b1")
        scheduler.resendUnsynced()
        assertEquals(emptyList<String>(), queue.calls)
    }

    @Test
    fun aSavedBrewKeepsAnExistingJob() {
        settings.server.saveServer("https://coffee.example.com", "dev-token")
        scheduler.brewSaved("b1")
        assertEquals(listOf("keep b1"), queue.calls)
    }

    @Test
    fun resendRestartsEveryUnsyncedBrew() = runBlocking {
        settings.server.saveServer("https://coffee.example.com", "dev-token")
        scheduler.resendUnsynced()
        assertEquals(listOf("replace b1", "replace b2"), queue.calls)
    }

    @Test
    fun openingTheAppKeepsJobsAndAddsMissingOnes() = runBlocking {
        scheduler.ensurePending()
        assertEquals(emptyList<String>(), queue.calls)
        settings.server.saveServer("https://coffee.example.com", "dev-token")
        scheduler.ensurePending()
        assertEquals(listOf("keep b1", "keep b2"), queue.calls)
    }

    @Test
    fun deletingAndRemovingCancel() {
        scheduler.brewDeleted("b1")
        scheduler.serverRemoved()
        assertEquals(listOf("cancel b1", "cancel all"), queue.calls)
    }
}
