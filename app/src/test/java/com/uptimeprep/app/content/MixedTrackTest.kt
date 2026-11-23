package com.uptimeprep.app.content

import com.uptimeprep.app.data.ContentRepository
import com.uptimeprep.app.data.FolderAssets
import com.uptimeprep.app.engine.sessionItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MixedTrackTest {
    private val courses = ContentRepository.load(FolderAssets(File("src/main/assets"))).courses.filter { it.mixedTrack != null }

    private fun Course.mixed() = tracks.last()

    /** Ref -> id of the track it comes from. */
    private fun Course.homeTrack() = authoredTracks.flatMap { t -> t.lessons.flatMap { it.sessionItems() }.map { it.ref to t.id } }.toMap()

    @Test fun `devops and telc B1 have a mixed track`() {
        assertEquals(setOf("devops", "telc-b1"), courses.map { it.id }.toSet())
    }

    @Test fun `the mixed track holds every exercise it doesn't leave out exactly once under its original ref`() {
        for (course in courses) {
            val leftOut = course.mixedTrack!!.leaveOut
            val original = course.authoredTracks.flatMap { t -> t.lessons.flatMap { it.sessionItems() } }
                .filterNot { it.exercise.kind in leftOut }
            val items = course.mixed().lessons.flatMap { it.sessionItems() }

            assertEquals(course.id, original.size, items.size)
            assertEquals(course.id, original.associate { it.ref to it.exercise }, items.associate { it.ref to it.exercise })
        }
    }

    @Test fun `telc B1's mix leaves out letters and speaking turns`() {
        val b1 = courses.single { it.id == "telc-b1" }
        val kinds = b1.mixed().lessons.flatMap { l -> l.exercises.map { it.kind } }.toSet()
        assertTrue(kinds.none { it == ExerciseKind.Open || it == ExerciseKind.Speak })
        assertTrue(ExerciseKind.Read in kinds && ExerciseKind.Listen in kinds)
    }

    @Test fun `every mixed lesson interleaves several tracks`() {
        for (course in courses) {
            val homeTrack = course.homeTrack()
            for (lesson in course.mixed().lessons) {
                val sources = lesson.sessionItems().groupingBy { homeTrack.getValue(it.ref) }.eachCount()
                assertTrue("${lesson.id} draws from only ${sources.keys}", sources.size >= 3)
                assertTrue("${lesson.id} is dominated by one track: $sources", sources.values.max() <= lesson.exercises.size / 2)
            }
        }
    }

    @Test fun `mixed lessons are evenly sized and have their own ids`() {
        for (course in courses) {
            val lessons = course.mixed().lessons
            val sizes = lessons.map { it.exercises.size }
            assertTrue("sizes $sizes", sizes.all { it in (MixedTrack.LESSON_SIZE - 1)..MixedTrack.LESSON_SIZE })
            val ids = lessons.map { it.id }
            assertEquals(ids.size, ids.toSet().size)
            assertTrue(ids.none { id -> course.authoredTracks.any { t -> t.lessons.any { it.id == id } } })
        }
    }

    @Test fun `the mixed track is titled by the course, in its language`() {
        val mix = courses.single { it.id == "telc-b1" }.mixed()
        assertEquals("de-mix", mix.id)
        assertEquals("Gemischt: Alle Prüfungsteile", mix.title)
        assertEquals("Runde 1", mix.units.first().title)
        assertEquals("Mix 1", mix.lessons.first().title)
        assertEquals("Mixed: All Topics", courses.single { it.id == "devops" }.mixed().title)
    }

    @Test fun `the mix is the same on every launch`() {
        for (course in courses) assertEquals(course.mixed(), MixedTrack.from(course.authoredTracks, course.mixedTrack!!))
    }
}
