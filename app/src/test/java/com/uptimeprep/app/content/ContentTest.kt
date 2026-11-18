package com.uptimeprep.app.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ContentTest {
    private val sample = """
        {"id":"t","title":"T","subtitle":"s","color":"#112233","icon":"cloud","units":[
          {"id":"t-u1","title":"U","description":"d","lessons":[
            {"id":"t-l1","title":"L","exercises":[
              {"type":"choice","prompt":"p","options":["a","b"],"answer":5,"explain":"e"},
              {"type":"fill","prompt":"no blank here","options":["a","b"],"answer":0,"explain":"e"},
              {"type":"match","prompt":"p","pairs":[{"left":"a","right":"1"},{"left":"b","right":"2"},{"left":"c","right":"3"}],"explain":"e"},
              {"type":"open","prompt":"p","keyPoints":["a","b","c"],"modelAnswer":"m"}
            ]}
          ]}
        ]}
    """.trimIndent()

    @Test fun `parses every exercise kind from JSON`() {
        val track = ContentParser.parseTrack(sample)
        val kinds = track.lessons.single().exercises.map { it::class }
        assertEquals(listOf(Choice::class, Fill::class, Match::class, OpenAnswer::class), kinds)
    }

    @Test fun `validator reports authoring mistakes with their location`() {
        val problems = ContentValidator.problems(listOf(ContentParser.parseTrack(sample)))
        assertTrue(problems.any { "t-l1#0" in it && "answer" in it })
        assertTrue(problems.any { "t-l1#1" in it && "___" in it })
        assertEquals(2, problems.size)
    }

    @Test fun `every bundled track parses and passes validation`() {
        val files = File("src/main/assets/tracks").listFiles { f -> f.extension == "json" }.orEmpty().sortedBy { it.name }
        assertTrue("no bundled tracks found", files.isNotEmpty())
        val tracks = files.map { f ->
            runCatching { ContentParser.parseTrack(f.readText()) }
                .getOrElse { throw AssertionError("${f.name}: ${it.message}", it) }
        }
        assertEquals(emptyList<String>(), ContentValidator.problems(tracks))
    }
}
