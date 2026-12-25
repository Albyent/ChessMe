package com.chessme.core.chess

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ContentIntegrityTest {

    @Serializable
    data class ArrowDto(val from: String, val to: String, val kind: String)

    @Serializable
    data class HighlightDto(val square: String, val kind: String)

    @Serializable
    data class WhatIfDto(
        val label: String,
        val fromPrev: Boolean = false,
        val movesUci: List<String> = emptyList(),
        val commentary: String = "",
        val arrows: List<ArrowDto> = emptyList(),
        val highlights: List<HighlightDto> = emptyList()
    )

    @Serializable
    data class FrameDto(
        val moveUci: String? = null,
        val moveSan: String = "",
        val headline: String = "",
        val body: String = "",
        val arrows: List<ArrowDto> = emptyList(),
        val highlights: List<HighlightDto> = emptyList(),
        val whatIfs: List<WhatIfDto> = emptyList()
    )

    @Serializable
    data class ContrastDto(
        val fen: String,
        val badMoveUci: String,
        val badMoveSan: String,
        val badRefutationUci: List<String> = emptyList(),
        val badExplanation: String,
        val goodMoveUci: String,
        val goodMoveSan: String,
        val goodExplanation: String,
        val whyQuestion: String,
        val whyOptions: List<String>,
        val correctOptionIndex: Int,
        val whyCorrectFeedback: String
    )

    @Serializable
    data class DrillDto(
        val title: String,
        val fen: String,
        val prompt: String,
        val solutionUci: List<String>,
        val refutations: Map<String, String> = emptyMap(),
        val successBody: String = "",
        val arrows: List<ArrowDto> = emptyList(),
        val highlights: List<HighlightDto> = emptyList()
    )

    @Serializable
    data class SparringDto(
        val fen: String,
        val goal: String,
        val coachPlanHint: String,
        val botElo: Int,
        val objectiveType: String = "WIN_ADVANTAGE",
        val minUserMoves: Int = 4,
        val targetCp: Int = 180
    )

    @Serializable
    data class MasterclassDto(
        val startFen: String,
        val frames: List<FrameDto>,
        val contrast: ContrastDto,
        val drills: List<DrillDto>,
        val sparring: SparringDto,
        val triggers: List<String>
    )

    @Serializable
    data class MasterclassEntry(val id: String, val tier: Int, val payload: MasterclassDto)

    @Serializable
    data class OpeningChapterDto(
        val id: String,
        val courseId: String,
        val chapterIndex: Int,
        val title: String,
        val subtitle: String,
        val side: String,
        val startFen: String,
        val frames: List<FrameDto>,
        val drills: List<DrillDto>,
        val sparringFen: String,
        val sparringGoal: String,
        val sparringCoachHint: String,
        val keyIdeas: List<String>
    )

    @Serializable
    data class ExamItemDto(
        val id: String,
        val fen: String,
        val solutionUci: List<String>
    )

    @Serializable
    data class CourseCheck(val id: String, val pgn: String)

    @Serializable
    data class VerifyManifest(
        val masterclasses: List<MasterclassEntry>,
        val opening_chapters: List<OpeningChapterDto>,
        val placement_questions: List<ExamItemDto>,
        val tier_exams: List<ExamItemDto>,
        val course_lines: List<CourseCheck>
    )

    private val json = Json { ignoreUnknownKeys = true }

    private fun verifyLine(ctx: String, startFen: String, moves: List<String>, errors: MutableList<String>) {
        var pos = Position.fromFen(startFen).getOrElse {
            errors.add("$ctx invalid FEN $startFen -> ${it.message}")
            return
        }
        for ((idx, uci) in moves.withIndex()) {
            val mv = pos.findLegalUciMove(uci)
            if (mv == null) {
                errors.add("$ctx illegal move #${idx + 1} '$uci' in ${pos.toFen()}")
                return
            }
            pos = pos.makeMove(mv)
        }
    }

    private fun verifyFramesAndWhatIfs(ctx: String, startFen: String, frames: List<FrameDto>, errors: MutableList<String>) {
        var cur = Position.fromFen(startFen).getOrElse {
            errors.add("$ctx invalid startFen $startFen -> ${it.message}")
            return
        }
        var prev = cur
        for ((fIdx, frame) in frames.withIndex()) {
            val mvUci = frame.moveUci
            if (mvUci != null) {
                val mv = cur.findLegalUciMove(mvUci)
                if (mv == null) {
                    errors.add("$ctx frame $fIdx illegal move '$mvUci' in ${cur.toFen()}")
                    return
                }
                prev = cur
                cur = cur.makeMove(mv)
            } else {
                prev = cur
            }
            for ((wIdx, wif) in frame.whatIfs.withIndex()) {
                val basePos = if (wif.fromPrev) prev else cur
                verifyLine("$ctx frame $fIdx whatIf $wIdx", basePos.toFen(), wif.movesUci, errors)
            }
        }
    }

    private fun verifyDrills(ctx: String, drills: List<DrillDto>, errors: MutableList<String>) {
        for ((dIdx, drill) in drills.withIndex()) {
            if (drill.solutionUci.isEmpty() || drill.solutionUci.size % 2 == 0) {
                errors.add("$ctx drill $dIdx solutionUci must have odd length: ${drill.solutionUci}")
                continue
            }
            verifyLine("$ctx drill $dIdx", drill.fen, drill.solutionUci, errors)
            val startPos = Position.fromFen(drill.fen).getOrNull() ?: continue
            for (refUci in drill.refutations.keys) {
                if (startPos.findLegalUciMove(refUci) == null) {
                    errors.add("$ctx drill $dIdx illegal refutation '$refUci' in ${drill.fen}")
                }
            }
        }
    }

    @Test
    fun all60Masterclasses52OpeningChapters56Exams30CoursesAnd5500PuzzlesAre100PercentFideLegal() {
        val manifestFile = File("/home/albyent/Projects/ChessMe/.assets-cache/content_verify.json")
        assertTrue("Missing verify manifest", manifestFile.exists())
        val manifest = json.decodeFromString<VerifyManifest>(manifestFile.readText())

        val errors = mutableListOf<String>()

        // 1. 60 GM Masterclasses (10 per tier 0..5)
        assertEquals("Expected 60 Masterclasses", 60, manifest.masterclasses.size)
        for (entry in manifest.masterclasses) {
            val mc = entry.payload
            val ctx = "Masterclass ${entry.id}"
            assertTrue("$ctx needs >= 3 drills", mc.drills.size >= 3)
            verifyFramesAndWhatIfs(ctx, mc.startFen, mc.frames, errors)
            verifyLine("$ctx contrast bad", mc.contrast.fen, listOf(mc.contrast.badMoveUci) + mc.contrast.badRefutationUci, errors)
            verifyLine("$ctx contrast good", mc.contrast.fen, listOf(mc.contrast.goodMoveUci), errors)
            verifyDrills(ctx, mc.drills, errors)
            Position.fromFen(mc.sparring.fen).onFailure {
                errors.add("$ctx invalid sparring FEN ${mc.sparring.fen} -> ${it.message}")
            }.onSuccess { sp ->
                if (sp.legalMoves().isEmpty()) {
                    errors.add("$ctx sparring FEN has zero legal moves: ${mc.sparring.fen}")
                }
            }
        }

        // 2. 52 GM Opening Chapters across 11 flagship openings
        assertEquals("Expected 52 Opening Chapters", 52, manifest.opening_chapters.size)
        for (ch in manifest.opening_chapters) {
            val ctx = "Chapter ${ch.id}"
            verifyFramesAndWhatIfs(ctx, ch.startFen, ch.frames, errors)
            verifyDrills(ctx, ch.drills, errors)
            Position.fromFen(ch.sparringFen).onFailure {
                errors.add("$ctx invalid sparring FEN ${ch.sparringFen} -> ${it.message}")
            }.onSuccess { sp ->
                if (sp.legalMoves().isEmpty()) {
                    errors.add("$ctx sparring FEN has zero legal moves: ${ch.sparringFen}")
                }
            }
        }

        // 3. 8 Placement Diagnostic Questions + 48 Blind Mixed Tier Exam Items
        assertEquals("Expected 8 Placement Questions", 8, manifest.placement_questions.size)
        assertEquals("Expected 48 Tier Exam Items", 48, manifest.tier_exams.size)
        for (q in manifest.placement_questions + manifest.tier_exams) {
            verifyLine("Exam ${q.id}", q.fen, q.solutionUci, errors)
        }

        assertTrue("v2.0 Content FIDE legality failures:\n${errors.joinToString("\n")}", errors.isEmpty())

        // 4. 30 Opening Course PGNs
        assertEquals("Expected 30 courses", 30, manifest.course_lines.size)
        for (c in manifest.course_lines) {
            val parsed = PgnCodec.parse(c.pgn)
            assertTrue("Course ${c.id} invalid PGN ${c.pgn}: ${parsed.exceptionOrNull()}", parsed.isSuccess)
        }

        // 5. ALL 5,500 bundled CC0 puzzles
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
        assertEquals("Expected 5500 verified puzzles", 5500, checked)
    }
}
