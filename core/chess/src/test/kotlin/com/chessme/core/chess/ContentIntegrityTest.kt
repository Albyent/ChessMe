package com.chessme.core.chess

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ContentIntegrityTest {

    @Serializable
    data class LessonCheck(
        val id: String,
        val concept_fen: String,
        val practice_fen: String,
        val practice_solution_uci: String,
        val refutation_ucis: List<String>,
        val playout_fen: String
    )

    @Serializable
    data class CourseCheck(val id: String, val pgn: String)

    @Serializable
    data class VerifyManifest(val lessons: List<LessonCheck>, val course_lines: List<CourseCheck>)

    @Test
    fun all50LessonsAnd30CoursesAnd5500PuzzlesAre100PercentFideLegal() {
        val manifestFile = File("/home/albyent/Projects/ChessMe/.assets-cache/content_verify.json")
        assertTrue("Missing verify manifest", manifestFile.exists())
        val manifest = Json.decodeFromString<VerifyManifest>(manifestFile.readText())

        val errors = mutableListOf<String>()
        assertTrue("Expected 50 lessons", manifest.lessons.size == 50)
        for (l in manifest.lessons) {
            Position.fromFen(l.concept_fen).onFailure {
                errors.add("Lesson ${l.id} invalid concept_fen: ${l.concept_fen} -> ${it.message}")
            }
            val practicePos = Position.fromFen(l.practice_fen).getOrNull()
            if (practicePos == null) {
                errors.add("Lesson ${l.id} invalid practice_fen: ${l.practice_fen} -> ${Position.fromFen(l.practice_fen).exceptionOrNull()?.message}")
            } else {
                if (practicePos.findLegalUciMove(l.practice_solution_uci) == null) {
                    errors.add("Lesson ${l.id} illegal solution ${l.practice_solution_uci} in ${l.practice_fen}")
                }
                for (refUci in l.refutation_ucis) {
                    if (practicePos.findLegalUciMove(refUci) == null) {
                        errors.add("Lesson ${l.id} illegal refutation $refUci in ${l.practice_fen}")
                    }
                }
            }
            Position.fromFen(l.playout_fen).onFailure {
                errors.add("Lesson ${l.id} invalid playout_fen: ${l.playout_fen} -> ${it.message}")
            }
        }
        assertTrue("Lesson integrity failures:\n${errors.joinToString("\n")}", errors.isEmpty())

        assertTrue("Expected 30 courses", manifest.course_lines.size == 30)
        for (c in manifest.course_lines) {
            val parsed = PgnCodec.parse(c.pgn)
            assertTrue("Course ${c.id} invalid PGN ${c.pgn}: ${parsed.exceptionOrNull()}", parsed.isSuccess)
        }

        // Verify ALL 5,500 bundled CC0 puzzles have valid FEN & every single move in the solution is strictly legal!
        val csvFile = File("/home/albyent/Projects/ChessMe/.assets-cache/puzzles_cc0.csv")
        assertTrue("Missing puzzles CSV", csvFile.exists())
        var checked = 0
        csvFile.useLines { lines ->
            lines.drop(1).take(5500).forEach { line ->
                val parts = line.split(',')
                if (parts.size >= 3) {
                    val pid = parts[0]
                    val fen = parts[1]
                    val moves = parts[2].split(' ').filter { it.isNotBlank() }
                    var pos = Position.fromFen(fen).getOrElse {
                        throw AssertionError("Puzzle $pid invalid FEN $fen: ${it.message}")
                    }
                    for (uci in moves) {
                        val m = pos.findLegalUciMove(uci)
                            ?: throw AssertionError("Puzzle $pid illegal move $uci in ${pos.toFen()}")
                        pos = pos.makeMove(m)
                    }
                    checked++
                }
            }
        }
        assertTrue("Expected 5500 verified puzzles, got $checked", checked == 5500)
    }
}
