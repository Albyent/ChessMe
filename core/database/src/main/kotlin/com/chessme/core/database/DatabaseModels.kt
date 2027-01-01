package com.chessme.core.database

import kotlinx.serialization.Serializable

@Serializable
enum class AppThemeId(val displayName: String, val isDark: Boolean) {
    PAPER_SAGE("Paper & Sage", false),
    WARM_SEPIA("Warm Sepia", false),
    OBSIDIAN_AMBER("Obsidian", true),
    FOREST_CHAMPAGNE("Forest", true),
    POP_DUOTONE("Pop Duotone", false),
    MIDNIGHT_GLACIER("Midnight Glacier", true)
}

@Serializable
enum class DuotoneSwatch(val displayName: String) {
    ROSE("Dusty Rose"),
    CYAN("Electric Cyan"),
    OCHRE("Sunny Ochre"),
    SLATE("Slate")
}

@Serializable
enum class BoardPaletteId(val displayName: String) {
    SAGE("Sage"),
    WALNUT("Walnut"),
    PINE("Pine"),
    ROSE("Rose"),
    CYAN("Cyan"),
    OCHRE("Ochre"),
    GLACIER("Glacier"),
    SLATE("Slate")
}

@Serializable
enum class PieceSetId(val displayName: String, val subtitle: String) {
    CBURNETT("CBurnett", "Sculpted classic Staunton"),
    POP_STICKER("Pop Sticker", "Chunky die-cut pop sticker"),
    KOSAL("Kosal", "Sharp geometric modern"),
    MERIDA("Merida", "Carved tournament woodcut"),
    ALPHA("Alpha", "Clean bold club silhouette")
}

@Serializable
enum class CoordinatesMode(val displayName: String) {
    INSIDE("Inside"),
    OUTSIDE("Outside"),
    OFF("Off")
}

@Serializable
enum class SoundPackId(val displayName: String, val subtitle: String) {
    CLASSIC_WOOD("Classic Wood", "Weighted Staunton on oak"),
    TOURNAMENT_MARBLE("Stone & Marble", "Crisp mineral clack"),
    MODERN_CLUB("Modern Crisp", "Tight studio tap"),
    SOFT_FELT("Soft Felt", "Gentle cushioned wood")
}

@Serializable
data class AppPreferences(
    val appTheme: AppThemeId = AppThemeId.PAPER_SAGE,
    val duotoneSwatch: DuotoneSwatch = DuotoneSwatch.ROSE,
    val boardPalette: BoardPaletteId = BoardPaletteId.SAGE,
    val pieceSet: PieceSetId = PieceSetId.CBURNETT,
    val soundPack: SoundPackId = SoundPackId.CLASSIC_WOOD,
    val syncBoardWithTheme: Boolean = true,
    val hatchedDarkSquares: Boolean = false,
    val coordinatesMode: CoordinatesMode = CoordinatesMode.INSIDE,
    val pieceIconNotation: Boolean = false,
    val moveConfirmation: Boolean = false,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val ttsEnabled: Boolean = true,
    val profileName: String = "Alex"
) {
    fun effectiveBoardPalette(): BoardPaletteId = if (!syncBoardWithTheme) boardPalette else when (appTheme) {
        AppThemeId.PAPER_SAGE -> BoardPaletteId.SAGE
        AppThemeId.WARM_SEPIA -> BoardPaletteId.WALNUT
        AppThemeId.OBSIDIAN_AMBER -> BoardPaletteId.WALNUT
        AppThemeId.FOREST_CHAMPAGNE -> BoardPaletteId.PINE
        AppThemeId.POP_DUOTONE -> when (duotoneSwatch) {
            DuotoneSwatch.ROSE -> BoardPaletteId.ROSE
            DuotoneSwatch.CYAN -> BoardPaletteId.CYAN
            DuotoneSwatch.OCHRE -> BoardPaletteId.OCHRE
            DuotoneSwatch.SLATE -> BoardPaletteId.SLATE
        }
        AppThemeId.MIDNIGHT_GLACIER -> BoardPaletteId.GLACIER
    }
}

@Serializable
data class EcoOpening(
    val id: Long,
    val eco: String,
    val name: String,
    val pgn: String,
    val side: String,
    val plyCount: Int,
    val masterGames: Int,
    val whiteWinPct: Int,
    val drawPct: Int,
    val blackWinPct: Int,
    val popularityRank: Int
)

@Serializable
data class OpeningMoveStat(
    val linePrefix: String,
    val moveSan: String,
    val games: Int,
    val whiteWinPct: Int,
    val drawPct: Int,
    val blackWinPct: Int,
    val probabilityPct: Double
)

@Serializable
data class DrillLine(
    val name: String,
    val pgn: String
)

@Serializable
data class OpeningCourse(
    val id: String,
    val eco: String,
    val title: String,
    val side: String,
    val difficulty: String,
    val mainLinePgn: String,
    val summary: String,
    val history: String,
    val plans: List<String>,
    val traps: List<String>,
    val drillLines: List<DrillLine>,
    val masterGames: Int,
    val whiteWinPct: Int,
    val drawPct: Int,
    val blackWinPct: Int,
    val positionCount: Int
)

@Serializable
data class LessonArrowSpec(
    val from: String,
    val to: String,
    val kind: String
)

@Serializable
data class SquareHighlightSpec(
    val square: String,
    val kind: String
)

@Serializable
data class WhatIfBranch(
    val label: String,
    val fromPrev: Boolean = false,
    val movesUci: List<String> = emptyList(),
    val commentary: String = "",
    val arrows: List<LessonArrowSpec> = emptyList(),
    val highlights: List<SquareHighlightSpec> = emptyList()
)

@Serializable
data class ModelFrame(
    val moveUci: String? = null,
    val moveSan: String = "",
    val headline: String = "",
    val body: String = "",
    val arrows: List<LessonArrowSpec> = emptyList(),
    val highlights: List<SquareHighlightSpec> = emptyList(),
    val whatIfs: List<WhatIfBranch> = emptyList()
)

@Serializable
data class MistakeContrastSpec(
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
data class MultiMoveDrill(
    val title: String,
    val fen: String,
    val prompt: String,
    val solutionUci: List<String>,
    val refutations: Map<String, String> = emptyMap(),
    val successBody: String,
    val arrows: List<LessonArrowSpec> = emptyList(),
    val highlights: List<SquareHighlightSpec> = emptyList(),
    val acceptableUci: List<String> = emptyList(),
    val objective: String = "REHEARSE",
    val explanation: String = ""
)

@Serializable
data class SparringSpec(
    val fen: String,
    val goal: String,
    val coachPlanHint: String,
    val botElo: Int,
    val objectiveType: String = "WIN_ADVANTAGE",
    val minUserMoves: Int = 4,
    val targetCp: Int = 180,
    val userSide: String? = null
)

@Serializable
data class MasterclassPayload(
    val startFen: String,
    val frames: List<ModelFrame>,
    val contrast: MistakeContrastSpec,
    val drills: List<MultiMoveDrill>,
    val sparring: SparringSpec,
    val triggers: List<String>
)

@Serializable
data class OpeningChapter(
    val id: String,
    val courseId: String,
    val chapterIndex: Int,
    val title: String,
    val subtitle: String,
    val side: String,
    val startFen: String,
    val frames: List<ModelFrame>,
    val drills: List<MultiMoveDrill>,
    val sparringFen: String,
    val sparringGoal: String,
    val sparringCoachHint: String,
    val keyIdeas: List<String>
)

@Serializable
data class PlacementQuestion(
    val id: String,
    val difficultyElo: Int,
    val recommendedTier: Int,
    val fen: String,
    val prompt: String,
    val solutionUci: List<String>,
    val explanation: String,
    val acceptableUci: List<String> = emptyList(),
    val category: String = "Tactics"
)

@Serializable
data class TierExamItem(
    val id: String,
    val tier: Int,
    val fen: String,
    val prompt: String,
    val solutionUci: List<String>,
    val conceptReveal: String,
    val linkedLessonId: String,
    val acceptableUci: List<String> = emptyList()
)

@Serializable
data class WoodpeckerSet(
    val id: String,
    val title: String,
    val subtitle: String,
    val minRating: Int,
    val maxRating: Int,
    val themes: List<String>,
    val count: Int
)

@Serializable
data class WoodpeckerCycleRecord(
    val setId: String,
    val cycleNum: Int = 0,
    val bestSeconds: Int = 0,
    val bestAccuracy: Int = 0,
    val completedCount: Int = 0
)

@Serializable
data class TierExamResult(
    val tier: Int,
    val bestScore: Int,
    val total: Int,
    val passed: Boolean,
    val completedAtMillis: Long
)

@Serializable
data class VisionGymStats(
    val drillType: String,
    val bestScore: Int = 0,
    val totalAttempts: Int = 0
)

@Serializable
data class LessonContent(
    val id: String,
    val pillar: String,
    val orderIndex: Int,
    val title: String,
    val subtitle: String,
    val keycapMove: String,
    val estimatedMinutes: Int,
    val xpReward: Int,
    val conceptFen: String,
    val conceptHeadline: String,
    val conceptBody: String,
    val conceptArrows: List<LessonArrowSpec>,
    val practiceFen: String,
    val practicePrompt: String,
    val practiceSolutionUci: String,
    val practiceSolutionSan: String,
    val practiceRefutations: Map<String, String>,
    val practiceSuccessBody: String,
    val playoutFen: String,
    val playoutGoal: String,
    val playoutBotElo: Int,
    val tier: Int = 0,
    val eloBand: String = "0–600",
    val motifTags: List<String> = emptyList(),
    val masterclass: MasterclassPayload? = null
)

@Serializable
data class PuzzleContent(
    val id: String,
    val fen: String,
    val movesUci: List<String>,
    val rating: Int,
    val popularity: Int,
    val themes: List<String>,
    val primaryMotif: String,
    val gameUrl: String? = null,
    val alternatives: Map<Int, List<String>> = emptyMap()
)

@Serializable
data class SavedGameRecord(
    val id: Long = 0,
    val createdAtMillis: Long,
    val whiteName: String,
    val blackName: String,
    val result: String,
    val mode: String, // BOT, PASS_AND_PLAY, IMPORTED
    val openingName: String,
    val pgn: String,
    val whiteAccuracy: Double? = null,
    val blackAccuracy: Double? = null,
    val reviewJson: String? = null
)

@Serializable
data class RepertoireMoveRecord(
    val id: Long = 0,
    val repertoireId: String,
    val side: String, // White or Black
    val linePrefix: String,
    val moveSan: String,
    val note: String = "",
    val easeFactor: Double = 2.5,
    val intervalDays: Int = 1,
    val repetitions: Int = 0,
    val nextDueEpochDay: Long = 0L
)

@Serializable
data class BlindSpotCandidate(
    val linePrefix: String,
    val opponentMoveSan: String,
    val probabilityPct: Double,
    val games: Int,
    val whiteWinPct: Int,
    val drawPct: Int,
    val blackWinPct: Int
)

@Serializable
data class LessonProgressRecord(
    val lessonId: String,
    val currentStep: Int, // 0..5 (5 = completed all 5 stages)
    val mastered: Boolean,
    val nextReviewEpochDay: Long = 0L,
    val easeFactor: Double = 2.5,
    val intervalDays: Int = 1,
    val masteryLevel: Int = 0, // 0=Unseen, 1=Understood, 2=Practiced, 3=Retained, 4=Mastered
    val recallCount: Int = 0
)

@Serializable
data class UserProfileStats(
    val localPlayElo: Int = 1200,
    val eloDeltaMonth: Int = 0,
    val puzzleRating: Int = 1200,
    val puzzleStreak: Int = 0,
    val bestPuzzleStreak: Int = 0,
    val dailyStreakDays: Int = 1,
    val totalXp: Int = 0,
    val openingsMasteryPct: Int = 0,
    val tacticsMasteryPct: Int = 0,
    val middlegameMasteryPct: Int = 0,
    val endgameMasteryPct: Int = 0,
    val recommendedTier: Int = 1,
    val diagnosticCompleted: Boolean = false,
    val placementEstimate: Int? = null,
    val lastActiveDay: Long? = null
)

@Serializable
data class BackupPayload(
    val version: Int = 1,
    val exportedAtMillis: Long,
    val preferences: AppPreferences,
    val stats: UserProfileStats,
    val lessonProgress: List<LessonProgressRecord>,
    val repertoireMoves: List<RepertoireMoveRecord>,
    val savedGames: List<SavedGameRecord>,
    val training: Map<String, List<Map<String, String>>> = emptyMap()
)

@Serializable
data class VisionTask(
    val id: String, val kind: String, val fen: String, val prompt: String,
    val target: String, val explanation: String, val hint: String,
    val movesUci: List<String>, val evidence: List<String>
)

@Serializable
data class KnightRoute(val startSq: String, val targetSq: String, val parHops: Int, val blockedSq: String?)
