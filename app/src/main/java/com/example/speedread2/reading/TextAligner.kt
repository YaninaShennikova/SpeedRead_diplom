package com.example.speedread2.reading

import kotlin.math.max
import kotlin.math.min

class TextAligner(
    private val expectedTokens: List<TokenUnit>,
    private val normalizer: TextNormalizer = TextNormalizer(),
    private val mode: ReadingMode = ReadingMode.STORY
) {

    data class AlignmentState(
        val currentTokenIndex: Int,
        val currentLineIndex: Int,
        val coveragePercent: Int,
        val isCompleted: Boolean,
        val matchedTokenIndices: Set<Int>,
        val activeTokenIndex: Int,
        val lastStableIndex: Int,
        val matchedWords: Int,
        val skippedWords: Int,
        val weakMatches: Int
    )

    private var currentIndex: Int = 0
    private var lastStableIndex: Int = 0
    private var matchedWords: Int = 0
    private var skippedWords: Int = 0
    private var weakMatches: Int = 0
    private val matchedIndices = linkedSetOf<Int>()
    private var pendingJumpIndex: Int = -1
    private var pendingJumpHits: Int = 0

    private val profile = mode.profile

    fun onRecognizedChunk(rawText: String): AlignmentState {
        if (expectedTokens.isEmpty()) return buildState()

        val recognizedTokens = normalizer.tokenize(rawText).map { it.normalized }
        if (recognizedTokens.isEmpty()) return buildState()

        recognizedTokens.forEach { recognized ->
            val searchStart = max(0, currentIndex - profile.windowBack)
            val searchEnd = min(expectedTokens.lastIndex, currentIndex + profile.windowForward)

            var bestIndex = -1
            var bestScore = Int.MIN_VALUE
            var bestWeak = false

            for (i in searchStart..searchEnd) {
                if (profile.strictLineRespect) {
                    val currentLine = expectedTokens[currentIndex.coerceIn(0, expectedTokens.lastIndex)].lineIndex
                    if (expectedTokens[i].lineIndex < currentLine - 1 || expectedTokens[i].lineIndex > currentLine + 1) {
                        continue
                    }
                }

                val expected = expectedTokens[i].normalized
                val (score, weak) = scoreMatch(expected, recognized, i)
                if (score > bestScore) {
                    bestScore = score
                    bestIndex = i
                    bestWeak = weak
                }
            }

            if (bestIndex == -1 || bestScore < profile.minAcceptScore) return@forEach

            // Repetition is not critical.
            if (matchedIndices.contains(bestIndex)) {
                currentIndex = max(currentIndex, bestIndex)
                return@forEach
            }

            val gap = bestIndex - currentIndex
            if (gap > 8 && bestScore < 88) {
                // Large jumps need confirmation in consecutive partials.
                if (pendingJumpIndex == bestIndex) {
                    pendingJumpHits += 1
                } else {
                    pendingJumpIndex = bestIndex
                    pendingJumpHits = 1
                }
                if (pendingJumpHits < 2) return@forEach
            } else {
                pendingJumpIndex = -1
                pendingJumpHits = 0
            }

            if (gap > 1) {
                val effectiveSkip = max(0, gap - 1 - profile.allowedSoftSkips)
                skippedWords += effectiveSkip
            }

            matchedIndices += bestIndex
            matchedWords += 1
            if (bestWeak) weakMatches += 1

            currentIndex = min(expectedTokens.lastIndex, bestIndex + 1)
            lastStableIndex = max(lastStableIndex, bestIndex)
        }

        return buildState()
    }

    fun currentState(): AlignmentState = buildState()

    private fun buildState(): AlignmentState {
        val total = expectedTokens.size.coerceAtLeast(1)
        val coverage = ((matchedIndices.size * 100.0) / total).toInt().coerceIn(0, 100)
        val activeIndex = currentIndex.coerceIn(0, expectedTokens.lastIndex.coerceAtLeast(0))
        val lineIndex = if (expectedTokens.isEmpty()) 0 else expectedTokens[activeIndex].lineIndex

        return AlignmentState(
            currentTokenIndex = currentIndex,
            currentLineIndex = lineIndex,
            coveragePercent = coverage,
            isCompleted = matchedIndices.size >= expectedTokens.size && expectedTokens.isNotEmpty(),
            matchedTokenIndices = matchedIndices.toSet(),
            activeTokenIndex = activeIndex,
            lastStableIndex = lastStableIndex,
            matchedWords = matchedWords,
            skippedWords = skippedWords,
            weakMatches = weakMatches
        )
    }

    private fun scoreMatch(expected: String, recognized: String, index: Int): Pair<Int, Boolean> {
        if (expected == recognized) {
            val bonus = if (expected.length >= 8) 4 else 0
            return (100 + bonus) to false
        }

        val distance = levenshtein(expected, recognized)
        val maxLen = max(expected.length, recognized.length).coerceAtLeast(1)
        val similarity = 1.0 - (distance.toDouble() / maxLen)
        val lcsRatio = lcsRatio(expected, recognized)
        val overlap = tokenOverlap(expected, recognized)
        val rareBonus = if (expected.length >= 8) 0.04 else 0.0
        val blended = similarity * 0.55 + lcsRatio * 0.30 + overlap * 0.15 + rareBonus
        val baseScore = (blended * 100).toInt()
        val forwardPenalty = if (index - currentIndex > 6) 6 else 0
        val finalScore = (baseScore - forwardPenalty).coerceAtLeast(0)

        return when {
            finalScore >= 85 -> finalScore to false
            finalScore >= 70 -> finalScore to true
            similarity >= profile.weakSimilarityThresholdHigh -> 72 to true
            similarity >= profile.weakSimilarityThresholdLow -> 48 to true
            else -> 0 to false
        }
    }

    private fun tokenOverlap(a: String, b: String): Double {
        if (a.isBlank() || b.isBlank()) return 0.0
        val sa = a.toSet()
        val sb = b.toSet()
        val intersection = sa.intersect(sb).size.toDouble()
        val union = sa.union(sb).size.toDouble().coerceAtLeast(1.0)
        return intersection / union
    }

    private fun lcsRatio(a: String, b: String): Double {
        if (a.isBlank() || b.isBlank()) return 0.0
        val lcs = longestCommonSubsequence(a, b)
        return lcs.toDouble() / max(a.length, b.length).coerceAtLeast(1)
    }

    private fun longestCommonSubsequence(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                dp[i][j] = if (a[i - 1] == b[j - 1]) {
                    dp[i - 1][j - 1] + 1
                } else {
                    max(dp[i - 1][j], dp[i][j - 1])
                }
            }
        }
        return dp[a.length][b.length]
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length

        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)

        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(
                    curr[j - 1] + 1,
                    prev[j] + 1,
                    prev[j - 1] + cost
                )
            }
            for (j in prev.indices) prev[j] = curr[j]
        }

        return prev[b.length]
    }
}
