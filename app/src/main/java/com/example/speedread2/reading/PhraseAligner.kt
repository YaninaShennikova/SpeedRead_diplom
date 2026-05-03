package com.example.speedread2.reading

import com.example.speedread2.speech.PhraseUnit
import com.example.speedread2.speech.PhraseAlignmentState

class PhraseAligner(
    private val phrases: List<PhraseUnit>
) {
    private val expectedWords = phrases.flatMap { it.tokens.map { token -> token.raw.lowercase() } }
    private val matchedWords = mutableSetOf<Int>()
    private var currentPos = 0

    // Предлоги и короткие слова, которые пропускаем автоматически
    private val skipWords = setOf(
        "в", "во", "на", "с", "со", "к", "ко", "у", "о", "об", "под", "подо",
        "над", "за", "перед", "передо", "через", "чрез", "для", "без", "безо",
        "до", "по", "при", "про", "ради", "из", "изо", "от", "ото", "между",
        "и", "а", "но", "да", "или", "либо", "же", "бы", "ведь", "вот", "вон",
        "там", "тут", "здесь", "так", "ещё", "уже", "есть", "был", "была",
        "было", "были", "это", "эта", "этот", "эти", "этом", "том", "том"
    )

    fun resetStream() {
        matchedWords.clear()
        currentPos = 0
    }

    fun onRecognizedChunk(text: String): PhraseAlignmentState {
        val spoken = text.lowercase().trim()

        // Автоматически пропускаем предлоги
        while (currentPos < expectedWords.size && isSkipWord(expectedWords[currentPos])) {
            matchedWords.add(currentPos)
            currentPos++
        }

        if (spoken.isEmpty()) return buildState()

        val words = spoken.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return buildState()

        // Берем последнее слово (самое свежее распознавание)
        val lastWord = words.last()
        if (lastWord.length < 2 && !isSkipWord(lastWord)) return buildState()

        if (currentPos < expectedWords.size) {
            val expectedWord = expectedWords[currentPos]

            // Проверяем совпадение
            if (isWordMatch(lastWord, expectedWord)) {
                matchedWords.add(currentPos)
                currentPos++

                // После закрашивания проверяем, не нужно ли пропустить следующие предлоги
                while (currentPos < expectedWords.size && isSkipWord(expectedWords[currentPos])) {
                    matchedWords.add(currentPos)
                    currentPos++
                }
            }
        }

        return buildState()
    }

    private fun isSkipWord(word: String): Boolean {
        return skipWords.contains(word) || word.length <= 2
    }

    private fun isWordMatch(spoken: String, expected: String): Boolean {
        if (spoken == expected) return true

        // Для предлогов и коротких слов - всегда true (они уже пропущены выше)
        if (isSkipWord(spoken) || isSkipWord(expected)) return true

        // Одно слово содержится в другом
        if (expected.contains(spoken) || spoken.contains(expected)) {
            return true
        }

        // Удаляем окончания для длинных слов
        if (spoken.length > 3 && expected.length > 3) {
            val spokenStem = removeEndings(spoken)
            val expectedStem = removeEndings(expected)
            if (spokenStem.isNotEmpty() && expectedStem.isNotEmpty() && spokenStem == expectedStem) {
                return true
            }
        }

        // Проверка на похожесть для слов одинаковой длины
        if (spoken.length == expected.length && spoken.length <= 6) {
            var matches = 0
            for (i in spoken.indices) {
                if (spoken[i] == expected[i]) matches++
            }
            if (matches >= spoken.length - 1) return true
        }

        return false
    }

    private fun removeEndings(word: String): String {
        if (word.length < 4) return word

        val endings = listOf(
            "ая", "яя", "ое", "ее", "ые", "ие", "ой", "ей",
            "ую", "юю", "ого", "его", "ому", "ему", "ым", "им",
            "ом", "ем", "у", "ю", "е", "ё", "и", "ы", "о", "а", "я",
            "ть", "ти", "сь", "ся", "ла", "ли", "ло", "ли"
        )

        for (ending in endings) {
            if (word.endsWith(ending)) {
                val stem = word.substring(0, word.length - ending.length)
                if (stem.length >= 3) {
                    return stem
                }
            }
        }
        return word
    }

    fun buildState(): PhraseAlignmentState {
        val total = expectedWords.size
        val matched = matchedWords.size
        val completed = matched >= total

        return PhraseAlignmentState(
            currentPhraseIndex = 0,
            matchedTokenIndices = matchedWords.toSet(),
            isCompleted = completed,
            currentPhraseCoverage = if (total > 0) matched.toFloat() / total else 0f,
            coveragePercent = if (total > 0) (matched * 100 / total) else 0,
            lastMatchedIndexInPhrase = -1,
            lastMatchedGlobalIndex = if (matchedWords.isNotEmpty()) matchedWords.max() else -1,
            isLastTokenMatched = completed,
            totalMatchedWords = matched
        )
    }
}