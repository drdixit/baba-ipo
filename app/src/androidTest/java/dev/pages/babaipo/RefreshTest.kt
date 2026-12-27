package dev.pages.babaipo

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import dev.pages.babaipo.data.GmpHistory
import dev.pages.babaipo.data.IpoFeed
import dev.pages.babaipo.data.IpoRepository
import java.io.IOException
import java.time.LocalDateTime
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RefreshTest {
    private var loads = 0
    private var next = CompletableDeferred<IpoFeed>()
    private val repository = object : IpoRepository {
        override suspend fun load(): IpoFeed { loads++; return next.await() }
        override suspend fun gmpHistory(id: String) = emptyList<GmpHistory>()
    }

    private val test = InstrumentationRegistry.getInstrumentation()
    private val now = LocalDateTime.now()

    private fun model() = AppViewModel(ApplicationProvider.getApplicationContext<Application>(), SavedStateHandle(), repository)

    private fun waitUntil(what: String, done: () -> Boolean) {
        repeat(100) {
            var ok = false
            test.runOnMainSync { ok = done() }
            if (ok) return
            Thread.sleep(50)
        }
        throw AssertionError("Never happened: $what")
    }

    @Test fun oldDataStaysMarkedAndRetriesAreSpacedOut() {
        lateinit var model: AppViewModel
        test.runOnMainSync {
            next.complete(IpoFeed(emptyList(), now.minusHours(3)))
            model = model()
            assertEquals(1, loads)

            // Old data from the server must not cause a load every minute.
            model.refreshIfStale(now.plusMinutes(1))
            assertEquals(1, loads)

            next = CompletableDeferred<IpoFeed>().apply { completeExceptionally(IOException()) }
            model.refreshIfStale(now.plusMinutes(16))
            assertEquals(2, loads)
            assertTrue(model.feed.value.failed)

            // While a retry is running, the data still counts as unconfirmed.
            next = CompletableDeferred()
            model.refresh()
            assertTrue(model.feed.value.loading && model.feed.value.failed)
            next.complete(IpoFeed(emptyList(), now))
        }
        waitUntil("the retry works") { !model.feed.value.failed && !model.feed.value.loading }

        // The phone's saved copy is shown, but marked as offline and never as refreshed.
        test.runOnMainSync {
            next = CompletableDeferred(IpoFeed(emptyList(), now, fromCache = true))
            model.refresh()
        }
        waitUntil("the saved copy is shown") { !model.feed.value.loading }
        assertTrue(model.feed.value.feed != null && model.feed.value.failed && !model.feed.value.justRefreshed)
    }

    @Test fun refreshByHandCanBeSeenAndSaysItWorked() {
        lateinit var model: AppViewModel
        test.runOnMainSync {
            next.complete(IpoFeed(emptyList(), now))
            model = model()
            // Opening the app is not a refresh someone asked for.
            assertFalse(model.feed.value.loading || model.feed.value.justRefreshed)
            model.refresh()
        }
        // The answer is already there, but the spinner stays long enough to see.
        Thread.sleep(600)
        assertTrue(model.feed.value.loading)
        waitUntil("it says the refresh worked") { !model.feed.value.loading && model.feed.value.justRefreshed }
        waitUntil("the message goes away") { !model.feed.value.justRefreshed }
    }
}
