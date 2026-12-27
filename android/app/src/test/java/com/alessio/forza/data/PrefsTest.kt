package com.alessio.forza.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.alessio.forza.LocalPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Local preferences: the id of the data and the weight unit
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class PrefsTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun weightUnitDefaultsToKgAndSurvivesARestart() {
        assertFalse(LocalPrefs(ctx).useLb.value)
        LocalPrefs(ctx).setUseLb(true)
        // a new object reads the saved value, as after closing the app
        assertTrue(LocalPrefs(ctx).useLb.value)
    }

    @Test
    fun localIdIsCreatedOnceAndKept() {
        val first = LocalPrefs(ctx).localId
        assertTrue(first.isNotBlank())
        assertEquals(first, LocalPrefs(ctx).localId)
    }
}