package dev.pages.babaipo

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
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
    }

    @Test fun oldDataStaysMarkedAndRetriesAreSpacedOut() = InstrumentationRegistry.getInstrumentation().runOnMainSync {
        val now = LocalDateTime.now()
        next.complete(IpoFeed(emptyList(), now.minusHours(3)))
        val model = AppViewModel(ApplicationProvider.getApplicationContext<Application>(), repository)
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
        assertFalse(model.feed.value.failed || model.feed.value.loading)

        // The phone's saved copy is shown, but marked as offline.
        next = CompletableDeferred(IpoFeed(emptyList(), now, fromCache = true))
        model.refresh()
        assertTrue(model.feed.value.feed != null && model.feed.value.failed)
    }
}
