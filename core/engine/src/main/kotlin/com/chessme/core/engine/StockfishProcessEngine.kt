package com.chessme.core.engine

import com.chessme.core.chess.Position
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter

/**
 * Out-of-process Stockfish 19 UCI engine controller.
 * Android 10-15 W^X compliant when pointed at `${context.applicationInfo.nativeLibraryDir}/libstockfish.so`.
 * Falls back cleanly to [FallbackAlphaBetaEngine] if the binary is unavailable on an unsupported ABI.
 */
class StockfishProcessEngine(
    private val binaryPath: String?,
    private val threads: Int = Runtime.getRuntime().availableProcessors().coerceIn(1, 4),
    private val hashMb: Int = 32
) : UciEngine {

    private val mutex = Mutex()
    private val fallback = FallbackAlphaBetaEngine()

    private var process: Process? = null
    private var writer: BufferedWriter? = null
    private var reader: BufferedReader? = null
    private var detectedName: String = "Stockfish 19"
    private var nativeAvailable: Boolean = false

    override val engineName: String get() = if (nativeAvailable) detectedName else fallback.engineName
    override val isNativeStockfish: Boolean get() = nativeAvailable

    override suspend fun ensureStarted(): Boolean = mutex.withLock {
        ensureStartedLocked()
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

            w.write("uci\n")
            w.flush()

            var ok = false
            val deadline = System.currentTimeMillis() + 5_000L
            while (System.currentTimeMillis() < deadline) {
                val line = r.readLine() ?: break
                if (line.startsWith("id name ")) {
                    detectedName = line.removePrefix("id name ").trim()
                }
                if (line.trim() == "uciok") {
                    ok = true
                    break
                }
            }
            if (!ok) {
                proc.destroyForcibly()
                return false
            }

            w.write("setoption name Threads value $threads\n")
            w.write("setoption name Hash value $hashMb\n")
            w.write("isready\n")
            w.flush()
            waitForToken(r, "readyok", 5_000L)

            process = proc
            writer = w
            reader = r
            nativeAvailable = true
            true
        } catch (_: Throwable) {
            nativeAvailable = false
            false
        }
    }

    override fun analyzeStream(fen: String, config: EngineSearchConfig): Flow<EngineAnalysis> = callbackFlow {
        val started = ensureStarted()
        if (!started) {
            fallback.analyzeStream(fen, config).collect { send(it) }
            close()
            return@callbackFlow
        }

        mutex.withLock {
            if (!ensureStartedLocked()) {
                fallback.analyzeStream(fen, config).collect { send(it) }
                close()
                return@withLock
            }
            val w = writer!!
            val r = reader!!
            configureOptionsLocked(w, r, config)

            w.write("position fen $fen\n")
            val goCmd = buildGoCommand(config)
            w.write("$goCmd\n")
            w.flush()

            val linesByMultiPv = LinkedHashMap<Int, PvLine>()
            var maxDepth = 0
            var bestMove: String? = null
            var lastEmitMs = 0L

            while (true) {
                val line = r.readLine() ?: break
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
        }
        close()
        awaitClose {
            runCatching {
                writer?.write("stop\n")
                writer?.flush()
            }
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun analyzeOnce(fen: String, config: EngineSearchConfig): EngineAnalysis =
        withContext(Dispatchers.IO) {
            if (!ensureStarted()) {
                return@withContext fallback.analyzeOnce(fen, config)
            }
            mutex.withLock {
                if (!ensureStartedLocked()) {
                    return@withLock fallback.analyzeOnce(fen, config)
                }
                val w = writer!!
                val r = reader!!
                configureOptionsLocked(w, r, config)

                w.write("position fen $fen\n")
                w.write("${buildGoCommand(config)}\n")
                w.flush()

                val linesByMultiPv = LinkedHashMap<Int, PvLine>()
                var maxDepth = 0
                var bestMove: String? = null

                while (true) {
                    val line = r.readLine() ?: break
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
            }
        }

    override suspend fun stop() = withContext(Dispatchers.IO) {
        runCatching {
            writer?.write("stop\n")
            writer?.flush()
        }
        Unit
    }

    override suspend fun close() = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                writer?.write("quit\n")
                writer?.flush()
            }
            runCatching { process?.destroyForcibly() }
            process = null
            writer = null
            reader = null
            nativeAvailable = false
        }
    }

    private fun configureOptionsLocked(w: BufferedWriter, r: BufferedReader, config: EngineSearchConfig) {
        val multiPv = config.multiPv.coerceIn(1, 10)
        w.write("setoption name MultiPV value $multiPv\n")
        if (config.limitStrengthElo != null) {
            w.write("setoption name UCI_LimitStrength value true\n")
            w.write("setoption name UCI_Elo value ${config.limitStrengthElo.coerceIn(1320, 3190)}\n")
        } else {
            w.write("setoption name UCI_LimitStrength value false\n")
            val skill = (config.skillLevel ?: 20).coerceIn(0, 20)
            w.write("setoption name Skill Level value $skill\n")
        }
        w.write("isready\n")
        w.flush()
        waitForToken(r, "readyok", 5_000L)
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
        return parts.joinToString(" ")
    }

    private fun waitForToken(r: BufferedReader, token: String, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val line = r.readLine() ?: return false
            if (line.trim() == token) return true
        }
        return false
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
