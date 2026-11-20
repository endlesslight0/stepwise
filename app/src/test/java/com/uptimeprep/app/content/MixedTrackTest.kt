package com.uptimeprep.app.content

import com.uptimeprep.app.data.ContentRepository
import com.uptimeprep.app.data.FolderAssets
import com.uptimeprep.app.engine.sessionItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MixedTrackTest {
    private val devops = ContentRepository.load(FolderAssets(File("src/main/assets"))).course("devops")!!
    private val tracks = devops.tracks.dropLast(1)
    private val mixed = devops.tracks.last()

    /** Ref -> id of the track it comes from. */
    private val homeTrack = tracks.flatMap { t -> t.lessons.flatMap { it.sessionItems() }.map { it.ref to t.id } }.toMap()

    @Test fun `the mixed track holds every exercise exactly once under its original ref`() {
        val original = tracks.flatMap { t -> t.lessons.flatMap { it.sessionItems() } }
        val items = mixed.lessons.flatMap { it.sessionItems() }

        assertEquals(original.size, items.size)
        assertEquals(original.associate { it.ref to it.exercise }, items.associate { it.ref to it.exercise })
    }

    @Test fun `every mixed lesson interleaves several tracks`() {
        for (lesson in mixed.lessons) {
            val sources = lesson.sessionItems().groupingBy { homeTrack.getValue(it.ref) }.eachCount()
            assertTrue("${lesson.id} draws from only ${sources.keys}", sources.size >= 3)
            assertTrue("${lesson.id} is dominated by one track: $sources", sources.values.max() <= lesson.exercises.size / 2)
        }
    }

    @Test fun `mixed lessons are evenly sized and have their own ids`() {
        val sizes = mixed.lessons.map { it.exercises.size }
        assertTrue("sizes $sizes", sizes.all { it in (MixedTrack.LESSON_SIZE - 1)..MixedTrack.LESSON_SIZE })
        val ids = mixed.lessons.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.none { id -> tracks.any { t -> t.lessons.any { it.id == id } } })
    }

    @Test fun `the mix is the same on every launch`() {
        assertEquals(mixed, MixedTrack.from(tracks, "mixed"))
    }
}
