package com.uptimeprep.app.data

import com.uptimeprep.app.content.ContentValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ContentRepositoryTest {
    private val repo = ContentRepository.load(FolderAssets(File("src/main/assets")))

    @Test fun `loads every bundled course`() {
        assertTrue("devops" in repo.courses.map { it.id })
        assertEquals(repo.courses.size, repo.courses.map { it.id }.toSet().size)
        assertTrue(repo.courses.all { it.tracks.isNotEmpty() })
    }

    @Test fun `every bundled course passes validation, with ids unique across courses`() {
        val authored = repo.courses.flatMap { it.authoredTracks }
        assertEquals(emptyList<String>(), ContentValidator.problems(authored) + ContentValidator.courseProblems(repo.courses))
    }

    @Test fun `generated mixed tracks' ids don't clash with any other id`() {
        val ids = repo.tracks.flatMap { t -> listOf(t.id) + t.units.map { it.id } + t.lessons.map { it.id } }
        assertEquals(ids.groupingBy { it }.eachCount().filterValues { it > 1 }, emptyMap<String, Int>())
    }

    @Test fun `a course's generated mixed track comes last, and only where the course asks for one`() {
        for (course in repo.courses) {
            val mixed = course.mixedTrack
            if (mixed == null) assertTrue(course.tracks.none { it.icon == "mixed" })
            else assertEquals(mixed.id, course.tracks.last().id)
        }
        assertEquals("mixed", repo.course("devops")!!.mixedTrack!!.id)
    }

    @Test fun `story bank questions come with the course that has the story bank`() {
        val devops = repo.course("devops")!!
        assertTrue(devops.storyBank)
        assertTrue(devops.behavioralQuestions.isNotEmpty())
        assertTrue(repo.courses.filterNot { it.storyBank }.all { it.behavioralQuestions.isEmpty() })
    }

    @Test fun `every exercise ref belongs to exactly one course`() {
        val perCourse = repo.courses.map { it.refs }
        assertEquals(repo.refs, perCourse.flatten().toSet())
        assertEquals(repo.refs.size, perCourse.sumOf { it.size })
    }

    @Test fun `the course id written into tracks' lessons is unchanged for existing devops progress`() {
        // Saved progress refers to these ids; moving the content into a course must not rename them.
        val devops = repo.course("devops")!!
        assertEquals("k8s", devops.tracks.first().id)
        assertTrue(devops.refs.any { it.startsWith("k8s-") })
    }
}
