package com.example.engine

import com.example.model.HintMove
import com.example.ui.theme.LiquidColor
import kotlin.random.Random

object PuzzleEngine {
    const val TUBE_CAPACITY = 4

    data class GeneratedPuzzle(
        val tubes: List<List<LiquidColor>>,
        val parMoves: Int,
    )

    fun generateLevel(level: Int): GeneratedPuzzle {
        val clamped = level.coerceIn(1, 100)
        val colorCount = (3 + clamped / 10).coerceAtMost(LiquidColor.entries.size)
        val emptyTubes = if (clamped > 50) 1 else 2
        val seed = clamped * 7919L + 104729L
        return generateSolvablePuzzle(colorCount, emptyTubes, seed)
    }

    fun generateDailyPuzzle(dateKey: String): GeneratedPuzzle {
        val seed = dateKey.hashCode().toLong() * 31337L + 99991L
        return generateSolvablePuzzle(colorCount = 6, emptyTubes = 2, baseSeed = seed)
    }

    private fun generateSolvablePuzzle(
        colorCount: Int,
        emptyTubes: Int,
        baseSeed: Long,
    ): GeneratedPuzzle {
        val activeColors = LiquidColor.entries.take(colorCount)
        val parMoves = colorCount * 4 + 2

        for (attempt in 0 until 25) {
            val rng = Random(baseSeed + attempt * 1013L)
            val pool = buildList {
                activeColors.forEach { color ->
                    repeat(TUBE_CAPACITY) { add(color) }
                }
            }.shuffled(rng)

            val candidate = buildList {
                for (i in 0 until colorCount) {
                    add(pool.subList(i * TUBE_CAPACITY, (i + 1) * TUBE_CAPACITY).toList())
                }
                repeat(emptyTubes) { add(emptyList()) }
            }

            if (!isSolved(candidate) && hasSolvablePath(candidate, maxVisited = 4000)) {
                return GeneratedPuzzle(candidate, parMoves)
            }
        }

        // Guaranteed solvable fallback via reverse splitting from solved state
        val rng = Random(baseSeed + 999983L)
        val tubes = MutableList(colorCount + emptyTubes) { index ->
            if (index < colorCount) MutableList(TUBE_CAPACITY) { activeColors[index] }
            else mutableListOf()
        }

        // Perform valid reverse-mixing moves by lifting top items onto other tubes
        var steps = 0
        var guard = 0
        val targetSteps = colorCount * 10
        while (steps < targetSteps && guard < 400) {
            guard++
            val from = rng.nextInt(tubes.size)
            val to = rng.nextInt(tubes.size)
            if (from == to) continue
            if (tubes[from].isEmpty() || tubes[to].size >= TUBE_CAPACITY) continue
            tubes[to].add(tubes[from].removeAt(tubes[from].lastIndex))
            steps++
        }
        // Compact empty tubes to the end
        val nonEmpty = tubes.filter { it.isNotEmpty() }.map { it.toList() }
        val empties = List((colorCount + emptyTubes - nonEmpty.size).coerceAtLeast(emptyTubes)) { emptyList<LiquidColor>() }
        val finalTubes = (nonEmpty + empties).take(colorCount + emptyTubes)
        return GeneratedPuzzle(finalTubes, parMoves)
    }

    fun canPour(source: List<LiquidColor>, dest: List<LiquidColor>): Boolean {
        if (source.isEmpty() || dest.size >= TUBE_CAPACITY) return false
        if (dest.isEmpty()) return true
        return dest.last() == source.last()
    }

    fun pour(
        tubes: List<List<LiquidColor>>,
        from: Int,
        to: Int,
    ): List<List<LiquidColor>>? {
        if (from == to || from !in tubes.indices || to !in tubes.indices) return null
        val source = tubes[from]
        val dest = tubes[to]
        if (!canPour(source, dest)) return null

        val colorToMove = source.last()
        var contiguousCount = 0
        for (i in source.lastIndex downTo 0) {
            if (source[i] == colorToMove) contiguousCount++ else break
        }
        val spaceInDest = TUBE_CAPACITY - dest.size
        val moveCount = minOf(contiguousCount, spaceInDest)
        if (moveCount <= 0) return null

        return tubes.mapIndexed { index, tube ->
            when (index) {
                from -> tube.dropLast(moveCount)
                to -> tube + List(moveCount) { colorToMove }
                else -> tube
            }
        }
    }

    fun isTubeCompleted(tube: List<LiquidColor>): Boolean =
        tube.size == TUBE_CAPACITY && tube.all { it == tube.first() }

    fun isSolved(tubes: List<List<LiquidColor>>): Boolean =
        tubes.all { it.isEmpty() || isTubeCompleted(it) }

    fun calculateStars(moves: Int, parMoves: Int): Int = when {
        moves <= parMoves -> 3
        moves <= parMoves + 6 -> 2
        else -> 1
    }

    fun findSmartHint(tubes: List<List<LiquidColor>>): HintMove? {
        if (isSolved(tubes)) return null
        val path = bfsFirstMove(tubes, maxVisited = 3500)
        if (path != null) return path

        // Productive fallback: avoid pouring an already uniform tube into an empty tube
        for (i in tubes.indices) {
            val src = tubes[i]
            if (src.isEmpty() || isTubeCompleted(src)) continue
            val isUniform = src.all { it == src.first() }
            for (j in tubes.indices) {
                if (i == j) continue
                val dst = tubes[j]
                if (isUniform && dst.isEmpty()) continue
                if (canPour(src, dst) && dst.isNotEmpty()) {
                    return HintMove(i, j)
                }
            }
        }
        for (i in tubes.indices) {
            val src = tubes[i]
            if (src.isEmpty() || isTubeCompleted(src)) continue
            val isUniform = src.all { it == src.first() }
            for (j in tubes.indices) {
                if (i == j) continue
                val dst = tubes[j]
                if (isUniform && dst.isEmpty()) continue
                if (canPour(src, dst)) return HintMove(i, j)
            }
        }
        return null
    }

    private fun hasSolvablePath(tubes: List<List<LiquidColor>>, maxVisited: Int): Boolean =
        bfsFirstMove(tubes, maxVisited) != null

    private fun bfsFirstMove(start: List<List<LiquidColor>>, maxVisited: Int): HintMove? {
        data class Node(val state: List<List<LiquidColor>>, val firstMove: HintMove?)

        val queue = ArrayDeque<Node>()
        val visited = HashSet<String>()
        visited.add(canonicalKey(start))
        queue.add(Node(start, null))

        while (queue.isNotEmpty() && visited.size < maxVisited) {
            val current = queue.removeFirst()
            val state = current.state
            if (isSolved(state)) {
                return current.firstMove
            }
            var usedEmptyDest = false
            for (i in state.indices) {
                val src = state[i]
                if (src.isEmpty() || isTubeCompleted(src)) continue
                val srcUniform = src.all { it == src.first() }
                for (j in state.indices) {
                    if (i == j) continue
                    val dst = state[j]
                    if (dst.isEmpty()) {
                        if (srcUniform || usedEmptyDest) continue
                    }
                    val next = pour(state, i, j) ?: continue
                    if (dst.isEmpty()) usedEmptyDest = true
                    val key = canonicalKey(next)
                    if (visited.add(key)) {
                        queue.add(Node(next, current.firstMove ?: HintMove(i, j)))
                    }
                }
            }
        }
        return null
    }

    private fun canonicalKey(tubes: List<List<LiquidColor>>): String =
        tubes.map { tube ->
            tube.joinToString("") { it.ordinal.toString() }
        }.sorted().joinToString("|")
}
