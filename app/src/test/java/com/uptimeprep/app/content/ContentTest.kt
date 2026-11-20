package com.uptimeprep.app.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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

    @Test fun `validator checks a passage's questions against their options`() {
        val track = ContentParser.parseTrack("""
            {"id":"r","title":"R","subtitle":"s","color":"#112233","icon":"x","units":[
              {"id":"r-u1","title":"U","description":"d","lessons":[
                {"id":"r-l1","title":"L","exercises":[
                  {"type":"passage","prompt":"p","text":"t","options":["a","b"],"questions":[{"text":"q1","answer":1},{"text":"q2","answer":2}],"explain":"e"},
                  {"type":"passage","prompt":"p","text":"","questions":[],"explain":"e"},
                  {"type":"passage","prompt":"p","text":"t","questions":[{"text":"q","options":["richtig","falsch"],"answer":0}],"explain":"e"},
                  {"type":"choice","prompt":"p","options":["a","b"],"answer":0,"explain":"e"}
                ]}
              ]}
            ]}
        """.trimIndent())
        val problems = ContentValidator.problems(listOf(track))
        assertTrue(problems.any { "r-l1#0" in it && "q2" in it && "answer" in it })
        assertTrue(problems.any { "r-l1#1" in it && "no questions" in it })
        assertTrue(problems.any { "r-l1#1" in it && "blank text" in it })
        assertEquals(problems.toString(), 3, problems.size)
    }

    @Test fun `a passage with a script is a listening exercise, and needs no written text`() {
        val track = ContentParser.parseTrack("""
            {"id":"h","title":"H","subtitle":"s","color":"#112233","icon":"x","units":[
              {"id":"h-u1","title":"U","description":"d","lessons":[
                {"id":"h-l1","title":"L","exercises":[
                  {"type":"passage","prompt":"p","audio":[{"speaker":"A","text":"Hallo!"},{"speaker":"B","text":"Hallo."}],"plays":1,
                   "questions":[{"text":"q","options":["richtig","falsch"],"answer":0}],"explain":"e"},
                  {"type":"passage","prompt":"p","audio":[{"text":" "}],"plays":0,
                   "questions":[{"text":"q","options":["richtig","falsch"],"answer":0}],"explain":"e"},
                  {"type":"passage","prompt":"p","text":"t","questions":[{"text":"q","options":["a","b"],"answer":0}],"explain":"e"},
                  {"type":"choice","prompt":"p","options":["a","b"],"answer":0,"explain":"e"}
                ]}
              ]}
            ]}
        """.trimIndent())
        val exercises = track.lessons.single().exercises
        assertEquals(listOf(ExerciseKind.Listen, ExerciseKind.Listen, ExerciseKind.Read), exercises.take(3).map { it.kind })
        val problems = ContentValidator.problems(listOf(track))
        assertTrue(problems.any { "h-l1#1" in it && "blank line" in it })
        assertTrue(problems.any { "h-l1#1" in it && "plays" in it })
        assertEquals(problems.toString(), 2, problems.size)
    }

    @Test fun `an open answer given aloud is a speaking exercise`() {
        val spoken = OpenAnswer("Stellen Sie sich vor.", listOf("Name", "Herkunft", "Beruf"), "Ich heiße …", speak = true)
        val written = spoken.copy(speak = false)

        assertEquals(ExerciseKind.Speak, spoken.kind)
        assertEquals(ExerciseKind.Open, written.kind)
    }
}
