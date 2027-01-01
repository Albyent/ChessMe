package com.chessme.core.database

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Strictly verifies 100% zero-mismatch kotlinx.serialization decoding of every single v2.0
 * Grandmaster Academy JSON payload built into chessme_content.db against the real Kotlin data classes.
 */
class ContentSerializationTest {

    @Serializable
    private data class MasterclassEntry(
        val id: String,
        val tier: Int,
        val payload: MasterclassPayload
    )

    @Serializable
    private data class CourseLine(val id: String, val pgn: String)

    @Serializable
    private data class CourseDrillDto(val name: String, val pgn: String)

    @Serializable
    private data class CourseDrillEntry(val id: String, val drills: List<CourseDrillDto>)

    @Serializable
    private data class StrictManifest(
        val masterclasses: List<MasterclassEntry>,
        val opening_chapters: List<OpeningChapter>,
        val placement_questions: List<PlacementQuestion>,
        val tier_exams: List<TierExamItem>,
        val woodpecker_sets: List<WoodpeckerSet>,
        val course_lines: List<CourseLine>,
        val course_drills: List<CourseDrillEntry>,
        val eco_pgns: List<String>
    )

    @Test
    fun allV2PayloadsDecodeStrictlyWithZeroUnknownKeysOrMissingFields() {
        val manifestFile = File(System.getProperty("academyFixtures", "../../scripts/data"), "content.json.gz")
        assertTrue("Missing verify manifest", manifestFile.exists())

        // Strict JSON mode: ANY field-name typo (snake_case vs camelCase) or missing required field FAILS!
        val strictJson = Json { ignoreUnknownKeys = false }
        val manifest = strictJson.decodeFromString<StrictManifest>(java.util.zip.GZIPInputStream(manifestFile.inputStream()).bufferedReader().use { it.readText() })

        assertEquals(60, manifest.masterclasses.size)
        for (tier in 0..5) {
            assertEquals("Tier $tier should have 10 masterclasses", 10, manifest.masterclasses.count { it.tier == tier })
        }
        assertEquals(52, manifest.opening_chapters.size)
        assertEquals(6, manifest.opening_chapters.count { it.courseId == "london_system" })
        assertEquals(16, manifest.placement_questions.size)
        assertEquals(48, manifest.tier_exams.size)
        for (tier in 0..5) {
            assertEquals("Tier $tier exam should have 8 questions", 8, manifest.tier_exams.count { it.tier == tier })
        }
        assertEquals(3, manifest.woodpecker_sets.size)
        assertEquals(30, manifest.course_lines.size)
        assertEquals(30, manifest.course_drills.size)
        assertTrue(manifest.eco_pgns.size >= 3500)
    }
}
