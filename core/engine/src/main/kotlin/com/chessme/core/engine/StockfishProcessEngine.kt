package com.chessme.core.engine

import com.chessme.core.chess.Position
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Out-of-process Stockfish 19 UCI engine controller.
 * Android 10-15 W^X compliant when pointed at `${context.applicationInfo.nativeLibraryDir}/libstockfish.so`.
 * Falls back cleanly to [FallbackAlphaBetaEngine] if the binary is unavailable or crashes on an unsupported ABI.
 */
class StockfishProcessEngine(
    private val binaryPath: String?,
    private val threads: Int = Runtime.getRuntime().availableProcessors().coerceIn(1, 4),
    private val hashMb: Int = 32
) : UciEngine {

    private val mutex = Mutex()
    private val writeLock = Any()
    private val watchdog = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "ChessMe-UCI-Watchdog").apply { isDaemon = true }
    }
    private val fallback = FallbackAlphaBetaEngine()

    @Volatile
    private var process: Process? = null
    @Volatile
    private var writer: BufferedWriter? = null
    @Volatile
    private var reader: BufferedReader? = null
    @Volatile
    private var detectedName: String = "Stockfish 19"
    @Volatile
    private var nativeAvailable: Boolean = false

    override val engineName: String get() = if (nativeAvailable) detectedName else fallback.engineName
    override val isNativeStockfish: Boolean get() = nativeAvailable

    override suspend fun ensureStarted(): Boolean = mutex.withLock {
        ensureStartedLocked()
    }

    private fun sendLineSafe(w: BufferedWriter?, line: String): Boolean {
        if (w == null) return false
        return synchronized(writeLock) {
            try {
                w.write(line)
                w.write("\n")
                w.flush()
                true
            } catch (_: IOException) {
                false
            }
        }
    }

    private fun destroyProcessQuietly() {
        synchronized(writeLock) {
            runCatching { writer?.close() }
            runCatching { reader?.close() }
            runCatching { process?.destroyForcibly() }
            writer = null
            reader = null
            process = null
            nativeAvailable = false
        }
    }

    private fun ensureStartedLocked(): Boolean {
        if (process?.isAlive == true && nativeAvailable) return true
        val path = binaryPath ?: return false
        val bin = File(path)
        if (!bin.exists() || !bin.canExecute()) return false

        return try {
            val pb = ProcessBuilder(bin.absolutePath)
            pb.redirectErrorStream(true)
            val proc = pb.start()
            val w = BufferedWriter(OutputStreamWriter(proc.outputStream))
            val r = BufferedReader(InputStreamReader(proc.inputStream))

            if (!sendLineSafe(w, "uci")) {
                proc.destroyForcibly()
                return false
            }

            val ok = waitForTokenWithWatchdog(proc, r, "uciok", 5_000L) { line ->
                if (line.startsWith("id name ")) {
                    detectedName = line.removePrefix("id name ").trim()
                }
            }
            if (!ok) {
                proc.destroyForcibly()
                return false
            }

            if (!sendLineSafe(w, "setoption name Threads value $threads") ||
                !sendLineSafe(w, "setoption name Hash value $hashMb") ||
                !sendLineSafe(w, "isready") ||
                !waitForTokenWithWatchdog(proc, r, "readyok", 5_000L)
            ) {
                proc.destroyForcibly()
                return false
            }

            process = proc
            writer = w
            reader = r
            nativeAvailable = true
            true
        } catch (_: Throwable) {
            destroyProcessQuietly()
            false
        }
    }

    private fun terminalAnalysisOrNull(fen: String): EngineAnalysis? {
        val pos = Position.fromFen(fen).getOrNull() ?: return null
        if (pos.legalMoves().isNotEmpty()) return null
        val score = if (pos.isInCheck(pos.sideToMove)) EvalScore.Mate(0) else EvalScore.Centipawns(0)
        return EngineAnalysis(
            fen = fen,
            depth = 0,
            lines = listOf(PvLine(multiPvIndex = 1, depth = 0, score = score, pvUci = emptyList(), nodes = 0L)),
            bestMoveUci = null
        )
    }

    override fun analyzeStream(fen: String, config: EngineSearchConfig): Flow<EngineAnalysis> = callbackFlow {
        val searchJob = launch(Dispatchers.IO) {
            terminalAnalysisOrNull(fen)?.let { terminal ->
                send(terminal)
                close()
                return@launch
            }
            val started = ensureStarted()
            if (!started) {
                fallback.analyzeStream(fen, config).collect { send(it) }
                close()
                return@launch
            }

            var fallbackNeeded = false
            mutex.withLock {
                if (!ensureStartedLocked()) {
                    fallbackNeeded = true
                    return@withLock
                }
                val proc = process ?: run { fallbackNeeded = true; return@withLock }
                val w = writer ?: run { fallbackNeeded = true; return@withLock }
                val r = reader ?: run { fallbackNeeded = true; return@withLock }
                try {
                    configureOptionsLocked(proc, w, r, config)

                    if (!sendLineSafe(w, "position fen $fen") || !sendLineSafe(w, buildGoCommand(config))) {
                        throw IOException("Failed to write UCI search command")
                    }

                    val linesByMultiPv = LinkedHashMap<Int, PvLine>()
                    var maxDepth = 0
                    var bestMove: String? = null
                    var lastEmitMs = 0L

                    while (true) {
                        val line = r.readLine() ?: throw IOException("Engine stream closed unexpectedly")
                        if (line.startsWith("info ") && line.contains(" pv ")) {
                            val parsed = parseInfoLine(line)
                            if (parsed != null) {
                                linesByMultiPv[parsed.multiPvIndex] = parsed
                                if (parsed.depth > maxDepth) maxDepth = parsed.depth
                                val now = System.currentTimeMillis()
                                if (now - lastEmitMs >= 80L || parsed.multiPvIndex == config.multiPv) {
                                    lastEmitMs = now
                                    trySend(
                                        EngineAnalysis(
                                            fen = fen,
                                            depth = maxDepth,
                                            lines = linesByMultiPv.values.sortedBy { it.multiPvIndex },
                                            bestMoveUci = linesByMultiPv[1]?.pvUci?.firstOrNull()
                                        )
                                    )
                                }
                            }
                        } else if (line.startsWith("bestmove ")) {
                            bestMove = line.split(' ').getOrNull(1)?.takeIf { it != "(none)" }
                            trySend(
                                EngineAnalysis(
                                    fen = fen,
                                    depth = maxDepth,
                                    lines = linesByMultiPv.values.sortedBy { it.multiPvIndex },
                                    bestMoveUci = bestMove ?: linesByMultiPv[1]?.pvUci?.firstOrNull()
                                )
                            )
                            break
                        }
                    }
                } catch (_: IOException) {
                    destroyProcessQuietly()
                    fallbackNeeded = true
                }
            }

            if (fallbackNeeded) {
                fallback.analyzeStream(fen, config).collect { send(it) }
            }
            close()
        }

        awaitClose {
            // Immediately signal Stockfish to stop so blocking r.readLine() receives bestmove and releases mutex
            sendLineSafe(writer, "stop")
            searchJob.cancel()
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun analyzeOnce(fen: String, config: EngineSearchConfig): EngineAnalysis =
        withContext(Dispatchers.IO) {
            terminalAnalysisOrNull(fen)?.let { return@withContext it }
            if (!ensureStarted()) {
                return@withContext fallback.analyzeOnce(fen, config)
            }
            var fallbackNeeded = false
            val nativeResult = mutex.withLock {
                if (!ensureStartedLocked()) {
                    fallbackNeeded = true
                    return@withLock null
                }
                val proc = process ?: run { fallbackNeeded = true; return@withLock null }
                val w = writer ?: run { fallbackNeeded = true; return@withLock null }
                val r = reader ?: run { fallbackNeeded = true; return@withLock null }
                try {
                    configureOptionsLocked(proc, w, r, config)

                    if (!sendLineSafe(w, "position fen $fen") || !sendLineSafe(w, buildGoCommand(config))) {
                        throw IOException("Failed to write UCI search command")
                    }

                    val linesByMultiPv = LinkedHashMap<Int, PvLine>()
                    var maxDepth = 0
                    var bestMove: String? = null

                    while (true) {
                        val line = r.readLine() ?: throw IOException("Engine stream closed unexpectedly")
                        if (line.startsWith("info ") && line.contains(" pv ")) {
                            val parsed = parseInfoLine(line)
                            if (parsed != null) {
                                linesByMultiPv[parsed.multiPvIndex] = parsed
                                if (parsed.depth > maxDepth) maxDepth = parsed.depth
                            }
                        } else if (line.startsWith("bestmove ")) {
                            bestMove = line.split(' ').getOrNull(1)?.takeIf { it != "(none)" }
                            break
                        }
                    }

                    EngineAnalysis(
                        fen = fen,
                        depth = maxDepth,
                        lines = linesByMultiPv.values.sortedBy { it.multiPvIndex },
                        bestMoveUci = bestMove ?: linesByMultiPv[1]?.pvUci?.firstOrNull()
                    )
                } catch (_: IOException) {
                    destroyProcessQuietly()
                    fallbackNeeded = true
                    null
                }
            }
            if (fallbackNeeded || nativeResult == null) {
                fallback.analyzeOnce(fen, config)
            } else {
                nativeResult
            }
        }

    override suspend fun stop() = withContext(Dispatchers.IO) {
        sendLineSafe(writer, "stop")
        Unit
    }

    override suspend fun close() = withContext(Dispatchers.IO) {
        sendLineSafe(writer, "stop")
        mutex.withLock {
            sendLineSafe(writer, "quit")
            destroyProcessQuietly()
        }
    }

    private fun configureOptionsLocked(proc: Process, w: BufferedWriter, r: BufferedReader, config: EngineSearchConfig) {
        val multiPv = config.multiPv.coerceIn(1, 10)
        sendLineSafe(w, "setoption name MultiPV value $multiPv")
        if (config.limitStrengthElo != null) {
            sendLineSafe(w, "setoption name UCI_LimitStrength value true")
            sendLineSafe(w, "setoption name UCI_Elo value ${config.limitStrengthElo.coerceIn(1320, 3190)}")
        } else {
            sendLineSafe(w, "setoption name UCI_LimitStrength value false")
            val skill = (config.skillLevel ?: 20).coerceIn(0, 20)
            sendLineSafe(w, "setoption name Skill Level value $skill")
        }
        if (!sendLineSafe(w, "isready") || !waitForTokenWithWatchdog(proc, r, "readyok", 5_000L)) {
            throw IOException("Engine failed readyok handshake")
        }
    }

    private fun buildGoCommand(config: EngineSearchConfig): String {
        val parts = ArrayList<String>(5)
        parts.add("go")
        if (config.depth > 0) {
            parts.add("depth")
            parts.add(config.depth.toString())
        }
        if (config.moveTimeMs > 0) {
            parts.add("movetime")
            parts.add(config.moveTimeMs.toString())
        }
        if (parts.size == 1) {
            // Never send bare infinite "go" without explicit bounds
            parts.add("depth")
            parts.add("18")
        }
        return parts.joinToString(" ")
    }

    private fun waitForTokenWithWatchdog(
        proc: Process,
        r: BufferedReader,
        token: String,
        timeoutMs: Long,
        onLine: ((String) -> Unit)? = null
    ): Boolean {
        val killer = watchdog.schedule({
            runCatching { proc.destroyForcibly() }
        }, timeoutMs, TimeUnit.MILLISECONDS)
        return try {
            while (true) {
                val line = r.readLine() ?: return false
                onLine?.invoke(line)
                if (line.trim() == token) return true
            }
            @Suppress("UNREACHABLE_CODE")
            false
        } catch (_: IOException) {
            false
        } finally {
            killer.cancel(false)
        }
    }

    companion object {
        internal fun parseInfoLine(line: String): PvLine? {
            val tokens = line.split(' ').filter { it.isNotEmpty() }
            var depth = 0
            var multiPv = 1
            var nodes = 0L
            var score: EvalScore? = null
            var pvStart = -1

            var i = 1
            while (i < tokens.size) {
                when (tokens[i]) {
                    "depth" -> {
                        depth = tokens.getOrNull(i + 1)?.toIntOrNull() ?: depth
                        i += 2
                    }
                    "multipv" -> {
                        multiPv = tokens.getOrNull(i + 1)?.toIntOrNull() ?: multiPv
                        i += 2
                    }
                    "nodes" -> {
                        nodes = tokens.getOrNull(i + 1)?.toLongOrNull() ?: nodes
                        i += 2
                    }
                    "score" -> {
                        val kind = tokens.getOrNull(i + 1)
                        val value = tokens.getOrNull(i + 2)?.toIntOrNull()
                        if (kind == "cp" && value != null) {
                            score = EvalScore.Centipawns(value)
                            i += 3
                        } else if (kind == "mate" && value != null) {
                            score = EvalScore.Mate(value)
                            i += 3
                        } else {
                            i++
                        }
                    }
                    "pv" -> {
                        pvStart = i + 1
                        break
                    }
                    else -> i++
                }
            }
            if (pvStart < 0 || score == null) return null
            val pv = tokens.subList(pvStart, tokens.size)
            if (pv.isEmpty()) return null
            return PvLine(multiPv, depth, score, pv, nodes)
        }
    }
}
