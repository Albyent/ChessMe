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
        val acceptableUci: List<String> = emptyList(),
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
        val solutionUci: List<String>,
        val acceptableUci: List<String> = emptyList(),
        val category: String = ""
    )

    @Serializable
    data class CourseCheck(val id: String, val pgn: String)

    @Serializable
    data class CourseDrillLineDto(val name: String = "", val pgn: String)

    @Serializable
    data class CourseDrillCheck(val id: String, val drills: List<CourseDrillLineDto> = emptyList())

    @Serializable
    data class VerifyManifest(
        val masterclasses: List<MasterclassEntry>,
        val opening_chapters: List<OpeningChapterDto>,
        val placement_questions: List<ExamItemDto>,
        val tier_exams: List<ExamItemDto>,
        val course_lines: List<CourseCheck>,
        val course_drills: List<CourseDrillCheck> = emptyList(),
        val eco_pgns: List<String> = emptyList()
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
            for (altUci in drill.acceptableUci) {
                if (startPos.findLegalUciMove(altUci) == null) {
                    errors.add("$ctx drill $dIdx illegal acceptableUci '$altUci' in ${drill.fen}")
                }
            }
            for (refUci in drill.refutations.keys) {
                if (startPos.findLegalUciMove(refUci) == null) {
                    errors.add("$ctx drill $dIdx illegal refutation '$refUci' in ${drill.fen}")
                }
            }
        }
    }

    @Test
    fun everyLegalMoveAgreesWithIndependentEngines() {
        val file = File(System.getProperty("academyFixtures", "../../scripts/data"), "legal.tsv.gz")
        var count = 0
        java.util.zip.GZIPInputStream(file.inputStream()).bufferedReader().useLines { lines ->
            lines.forEach { row ->
                val fen = row.substringBefore('\t')
                val board = Position.fromFen(fen).getOrThrow()
                assertEquals(fen, row.substringAfter('\t'), board.legalMoves().map { it.toUci() }.sorted().joinToString(" "))
                count++
            }
        }
        assertTrue("Incomplete corpus", count > 40_000)
    }

    @Test
    fun all60Masterclasses52OpeningChapters64Exams30CoursesAnd5500PuzzlesAre100PercentFideLegal() {
        val manifestFile = File(System.getProperty("academyFixtures", "../../scripts/data"), "content.json.gz")
        assertTrue("Missing verify manifest", manifestFile.exists())
        val manifest = json.decodeFromString<VerifyManifest>(java.util.zip.GZIPInputStream(manifestFile.inputStream()).bufferedReader().use { it.readText() })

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

        // 3. 16 Placement Diagnostic Questions (4 per domain) + 48 Blind Mixed Tier Exam Items
        assertEquals("Expected 16 Placement Questions", 16, manifest.placement_questions.size)
        val domainCounts = manifest.placement_questions.groupingBy { it.category }.eachCount()
        assertEquals("Expected 4 Tactics placement questions", 4, domainCounts["Tactics"])
        assertEquals("Expected 4 Openings placement questions", 4, domainCounts["Openings"])
        assertEquals("Expected 4 Strategy placement questions", 4, domainCounts["Strategy"])
        assertEquals("Expected 4 Endgames placement questions", 4, domainCounts["Endgames"])
        assertEquals("Expected 48 Tier Exam Items", 48, manifest.tier_exams.size)
        for (q in manifest.placement_questions + manifest.tier_exams) {
            verifyLine("Exam ${q.id}", q.fen, q.solutionUci, errors)
            val qPos = Position.fromFen(q.fen).getOrNull()
            if (qPos != null) {
                for (alt in q.acceptableUci) {
                    if (qPos.findLegalUciMove(alt) == null) {
                        errors.add("Exam ${q.id} illegal acceptableUci '$alt' in ${q.fen}")
                    }
                }
            }
        }

        assertTrue("Academy content FIDE legality failures:\n${errors.joinToString("\n")}", errors.isEmpty())

        // 4. 30 Opening Course PGNs + all 50 Course Drill Lines + all 3,865 ECO Opening Lines
        assertEquals("Expected 30 courses", 30, manifest.course_lines.size)
        for (c in manifest.course_lines) {
            val parsed = PgnCodec.parse(c.pgn)
            assertTrue("Course ${c.id} invalid PGN ${c.pgn}: ${parsed.exceptionOrNull()}", parsed.isSuccess)
        }
        var totalCourseDrills = 0
        for (cd in manifest.course_drills) {
            for (dl in cd.drills) {
                val parsed = PgnCodec.parse(dl.pgn)
                assertTrue("Course ${cd.id} drill '${dl.name}' invalid PGN ${dl.pgn}: ${parsed.exceptionOrNull()}", parsed.isSuccess)
                totalCourseDrills++
            }
        }
        assertTrue("Expected >= 30 course drill lines, got $totalCourseDrills", totalCourseDrills >= 30)

        assertTrue("Expected >= 3500 ECO lines, got ${manifest.eco_pgns.size}", manifest.eco_pgns.size >= 3500)
        for ((ecoIdx, ecoPgn) in manifest.eco_pgns.withIndex()) {
            val parsed = PgnCodec.parse(ecoPgn)
            assertTrue("ECO line #$ecoIdx invalid PGN $ecoPgn: ${parsed.exceptionOrNull()}", parsed.isSuccess)
        }

        // 5. ALL 5,500 bundled CC0 puzzles
        val csvFile = File("../../scripts/data/puzzles_cc0.csv")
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
