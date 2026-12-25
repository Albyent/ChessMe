package com.chessme.core.engine

import com.chessme.core.chess.Move
import com.chessme.core.chess.PieceType
import com.chessme.core.chess.Position
import kotlin.math.exp
import kotlin.random.Random

enum class BotTier(val label: String) {
    BEGINNER("Beginner"),
    CLUB("Club"),
    MASTER("Master"),
    GRANDMASTER("Grandmaster")
}

enum class BotStyle(val label: String) {
    FRIENDLY("Friendly"),
    AGGRESSIVE("Aggressive"),
    TACTICAL("Tactical"),
    POSITIONAL("Positional"),
    ENDGAME("Endgame"),
    UNIVERSAL("Universal")
}

data class BotPersona(
    val id: String,
    val name: String,
    val elo: Int,
    val tier: BotTier,
    val style: BotStyle,
    val crestPiece: PieceType,
    val description: String,
    val preferredFirstMovesWhite: List<String> = emptyList(),
    val preferredRepliesToE4: List<String> = emptyList()
)

object BotCatalog {
    val bots: List<BotPersona> = listOf(
        // Featured 4 matching Play Hub Stitch design + full 16-bot Elo ladder
        BotPersona("clara", "Clara", 400, BotTier.BEGINNER, BotStyle.FRIENDLY, PieceType.PAWN,
            "Develops slowly and leaves pieces undefended. Ideal for practicing board vision.",
            listOf("e2e4", "d2d4"), listOf("e7e5", "d7d5")),
        BotPersona("mateo", "Mateo", 1100, BotTier.CLUB, BotStyle.TACTICAL, PieceType.KNIGHT,
            "Tactical club player who punishes hanging pieces but misses deep sacrifices.",
            listOf("e2e4", "g1f3"), listOf("e7e5", "c7c5")),
        BotPersona("elena", "Elena", 1800, BotTier.MASTER, BotStyle.POSITIONAL, PieceType.BISHOP,
            "Prefers solid pawn structures, bishop pairs, and clean endgame technique.",
            listOf("d2d4", "c2c4"), listOf("c7c6", "e7e6")),
        BotPersona("magnus", "Magnus", 2800, BotTier.GRANDMASTER, BotStyle.UNIVERSAL, PieceType.KING,
            "Relentless calculation and endgame squeeze with near-perfect accuracy.",
            listOf("e2e4", "d2d4", "c2c4"), listOf("c7c5", "e7e5", "g8f6")),

        // Additional 12 Elo-calibrated bots spanning 250 -> 3000+
        BotPersona("sam", "Sam", 250, BotTier.BEGINNER, BotStyle.FRIENDLY, PieceType.PAWN,
            "Brand-new player still learning piece safety and basic checkmates."),
        BotPersona("nina", "Nina", 600, BotTier.BEGINNER, BotStyle.AGGRESSIVE, PieceType.PAWN,
            "Loves early queen attacks and pawn storms while neglecting castling."),
        BotPersona("tariq", "Tariq", 800, BotTier.BEGINNER, BotStyle.POSITIONAL, PieceType.KNIGHT,
            "Brings minor pieces out steadily and castles early, vulnerable to 2-move tactics."),
        BotPersona("lucas", "Lucas", 950, BotTier.CLUB, BotStyle.AGGRESSIVE, PieceType.KNIGHT,
            "Plays sharp gambits and looks for direct king attacks on the f7 square."),
        BotPersona("priya", "Priya", 1250, BotTier.CLUB, BotStyle.ENDGAME, PieceType.BISHOP,
            "Trades queens willingly and tests your basic king-and-pawn endgame discipline."),
        BotPersona("henrik", "Henrik", 1400, BotTier.CLUB, BotStyle.POSITIONAL, PieceType.ROOK,
            "Solid club tournament player who fights for open files and central control."),
        BotPersona("sofia", "Sofia", 1550, BotTier.CLUB, BotStyle.TACTICAL, PieceType.KNIGHT,
            "Spots forks, pins, and skewers reliably and punishes passive play."),
        BotPersona("kenji", "Kenji", 1700, BotTier.MASTER, BotStyle.AGGRESSIVE, PieceType.ROOK,
            "Dynamic attacking style favoring opposite-side castling and pawn breaks."),
        BotPersona("viktor", "Viktor", 2000, BotTier.MASTER, BotStyle.ENDGAME, PieceType.ROOK,
            "Candidate Master strength with strong rook endgame conversion and prophylaxis."),
        BotPersona("amara", "Amara", 2200, BotTier.MASTER, BotStyle.TACTICAL, PieceType.QUEEN,
            "National Master who calculates sharp tactical complications accurately."),
        BotPersona("mikhail", "Mikhail", 2450, BotTier.GRANDMASTER, BotStyle.AGGRESSIVE, PieceType.QUEEN,
            "International Master who welcomes speculative sacrifices for initiative."),
        BotPersona("stockfish_max", "Stockfish 19", 3100, BotTier.GRANDMASTER, BotStyle.UNIVERSAL, PieceType.KING,
            "Unrestricted full-strength Stockfish 19 NNUE running locally on your device.")
    )

    val featuredFour: List<BotPersona> = bots.take(4)

    fun byId(id: String): BotPersona = bots.firstOrNull { it.id == id } ?: featuredFour[1]
}

/**
 * Calibrated bot move selector:
 * - Elo >= 1320 uses native Stockfish UCI_LimitStrength & UCI_Elo
 * - Elo < 1320 runs MultiPV=8 shallow search + softmax temperature sampling so beginner bots play realistic human mistakes.
 */
class HumanizedBotMoveSelector(
    private val engine: UciEngine,
    private val random: Random = Random.Default
) {
    suspend fun chooseMove(position: Position, bot: BotPersona, plyCount: Int = 0): Move? {
        val legal = position.legalMoves()
        if (legal.isEmpty()) return null
        if (legal.size == 1) return legal[0]

        // Light opening preference on ply 0..1 for persona flavor
        if (plyCount == 0 && bot.preferredFirstMovesWhite.isNotEmpty() && random.nextDouble() < 0.75) {
            val uci = bot.preferredFirstMovesWhite.random(random)
            position.findLegalUciMove(uci)?.let { return it }
        }

        if (bot.elo >= 3000) {
            val res = engine.analyzeOnce(
                position.toFen(),
                EngineSearchConfig(multiPv = 1, depth = 18, moveTimeMs = 900L, limitStrengthElo = null, skillLevel = 20)
            )
            return res.bestMoveUci?.let { position.findLegalUciMove(it) } ?: legal.first()
        }

        if (bot.elo >= 1320) {
            val res = engine.analyzeOnce(
                position.toFen(),
                EngineSearchConfig(
                    multiPv = 1,
                    depth = (8 + (bot.elo - 1320) / 180).coerceIn(8, 16),
                    moveTimeMs = 500L,
                    limitStrengthElo = bot.elo.coerceIn(1320, 3000)
                )
            )
            return res.bestMoveUci?.let { position.findLegalUciMove(it) } ?: legal.first()
        }

        // Sub-1320 humanized Multi-PV softmax selection
        val depth = when {
            bot.elo <= 400 -> 2
            bot.elo <= 750 -> 3
            bot.elo <= 1050 -> 5
            else -> 7
        }
        val res = engine.analyzeOnce(
            position.toFen(),
            EngineSearchConfig(multiPv = 8, depth = depth, moveTimeMs = 300L, skillLevel = (bot.elo / 120).coerceIn(0, 10))
        )
        val candidates = res.lines.mapNotNull { line ->
            val uci = line.pvUci.firstOrNull() ?: return@mapNotNull null
            val move = position.findLegalUciMove(uci) ?: return@mapNotNull null
            val cp = when (val s = line.score) {
                is EvalScore.Centipawns -> s.cp
                is EvalScore.Mate -> if (s.moves > 0) 9_000 else -9_000
            }
            move to cp
        }
        if (candidates.isEmpty()) {
            return res.bestMoveUci?.let { position.findLegalUciMove(it) } ?: legal.random(random)
        }

        // Temperature controls how wide the centipawn loss distribution is for this Elo band
        val temperature = when {
            bot.elo <= 300 -> 420.0
            bot.elo <= 500 -> 280.0
            bot.elo <= 800 -> 170.0
            bot.elo <= 1050 -> 105.0
            else -> 65.0
        }

        val bestCp = candidates.maxOf { it.second }
        val weights = candidates.map { (move, cp) ->
            val styleBias = when (bot.style) {
                BotStyle.AGGRESSIVE -> if (move.isCapture) 25.0 else 0.0
                BotStyle.TACTICAL -> if (move.isCapture || move.promotion != null) 20.0 else 0.0
                BotStyle.POSITIONAL -> if (!move.isCapture) 10.0 else 0.0
                else -> 0.0
            }
            val diff = (cp - bestCp + styleBias).coerceAtLeast(-900.0)
            exp(diff / temperature)
        }
        val total = weights.sum()
        var pick = random.nextDouble() * total
        for (i in candidates.indices) {
            pick -= weights[i]
            if (pick <= 0.0) return candidates[i].first
        }
        return candidates.first().first
    }
}
