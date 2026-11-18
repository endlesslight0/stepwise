package com.uptimeprep.app.data

import com.uptimeprep.app.content.ExerciseKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AppStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private val state get() = File(tmp.root, AppStore.STATE_FILE)

    @Test fun `a state file that can't be read is set aside instead of being overwritten`() = runBlocking {
        state.writeText("""{"progress":{"totalXp":42""")
        val store = AppStore(tmp.root)

        assertEquals(SavedState(), store.loadState())
        store.saveState(SavedState(settings = Settings(dailyGoalXp = 10)))

        val kept = tmp.root.listFiles()!!.single { it.name.startsWith("${AppStore.STATE_FILE}.unreadable-") }
        assertEquals("""{"progress":{"totalXp":42""", kept.readText())
        assertEquals(10, store.loadState().settings.dailyGoalXp)
    }

    @Test fun `unknown exercise kinds in saved settings are dropped and the rest loads`() = runBlocking {
        state.writeText("""{"progress":{"totalXp":42},"settings":{"disabledKinds":["Open","Audio"]}}""")

        val loaded = AppStore(tmp.root).loadState()

        assertEquals(42, loaded.progress.totalXp)
        assertEquals(setOf(ExerciseKind.Open), loaded.settings.disabledKinds)
    }

    @Test fun `saved state round-trips`() = runBlocking {
        val store = AppStore(tmp.root)
        val saved = SavedState(settings = Settings(disabledKinds = setOf(ExerciseKind.Build, ExerciseKind.Fill)))

        store.saveState(saved)

        assertEquals(saved, AppStore(tmp.root).loadState())
    }
}
