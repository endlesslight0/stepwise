package com.uptimeprep.app.data

import com.uptimeprep.app.content.Course
import com.uptimeprep.app.content.CourseUnit
import com.uptimeprep.app.content.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsTest {
    private fun track(id: String) = Track(id, id, "", "#000000", "", listOf(CourseUnit("$id-u", "", "", emptyList())))
    private val devops = Course("devops", "", "", "#000000", "", tracks = listOf(track("k8s"), track("sre")))
    private val german = Course("telc-b1", "", "", "#000000", "", tracks = listOf(track("lesen"), track("hoeren")))

    @Test fun `each course remembers its own current track`() {
        val settings = Settings().withTrack(devops, "sre").withTrack(german, "hoeren")

        assertEquals("sre", settings.trackIn(devops).id)
        assertEquals("hoeren", settings.trackIn(german).id)
    }

    @Test fun `a course opens on its first track until one is picked`() {
        assertEquals("lesen", Settings().withTrack(devops, "sre").trackIn(german).id)
    }

    @Test fun `the track picked before courses existed still applies to its course`() {
        val legacy = Settings(currentTrackId = "sre")

        assertEquals("sre", legacy.trackIn(devops).id)
        assertEquals("lesen", legacy.trackIn(german).id)
    }

    @Test fun `a remembered track that no longer exists falls back to the first`() {
        assertEquals("k8s", Settings(currentTracks = mapOf("devops" to "gone")).trackIn(devops).id)
    }
}
