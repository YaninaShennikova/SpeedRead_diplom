package com.example.speedread2.reading

import com.example.speedread2.speech.TokenUnit
import java.util.Locale

class TextNormalizer {

    private val ruLocale = Locale("ru", "RU")

    // Слова которые полностью игнорируем (знаки препинания в речи)
    private val ignoredWords = setOf(
        "тире", "дефис", "точка", "запятая", "восклицательный", "восклицательныйзнак",
        "вопросительный", "вопросительныйзнак", "скобка", "двоеточие", "многоточие",
        "кавычка", "кавычки", "открытькавычку", "закрытькавычку", "э", "м", "а", "и",
        "ну", "вот", "так", "это", "все", "еще", "потом", "потому", "когда", "тогда",
        "там", "тут", "здесь", "да", "нет", "ой", "ах", "ух", "ээ", "мм", "эээ", "ммм"
    )

    fun normalize(raw: String): String {
        if (raw.isBlank()) return ""

        var text = raw.lowercase(ruLocale)
            .replace('ё', 'е')

        // Удаляем все знаки препинания и цифры
        text = text.replace(Regex("[^а-я\\s]"), " ")

        // Разбиваем на слова и фильтруем игнорируемые
        val words = text.split(Regex("\\s+"))
            .filter { it.isNotEmpty() && !ignoredWords.contains(it) && it.length > 1 }
            .map { word ->
                // Удаляем повторяющиеся буквы (например "привееет" -> "привет")
                reduceRepeatedLetters(word)
            }

        val result = words.joinToString(" ")

        return result
    }

    private fun reduceRepeatedLetters(word: String): String {
        if (word.length < 3) return word

        val result = StringBuilder()
        var lastChar = word[0]
        var repeatCount = 1
        result.append(lastChar)

        for (i in 1 until word.length) {
            val currentChar = word[i]
            if (currentChar == lastChar) {
                repeatCount++
                if (repeatCount <= 2) {
                    result.append(currentChar)
                }
            } else {
                lastChar = currentChar
                repeatCount = 1
                result.append(currentChar)
            }
        }

        return result.toString()
    }

    fun tokenize(rawText: String): List<TokenUnit> {
        if (rawText.isBlank()) return emptyList()

        val tokens = mutableListOf<TokenUnit>()
        var globalIndex = 0

        rawText.lines().forEachIndexed { lineIdx, line ->
            if (line.isBlank()) return@forEachIndexed

            val words = line.trim().split(Regex("\\s+"))
            for (word in words) {
                if (word.isNotBlank()) {
                    tokens.add(
                        TokenUnit(
                            raw = word,
                            normalized = normalize(word),
                            tokenIndex = globalIndex++,
                            lineIndex = lineIdx
                        )
                    )
                }
            }
        }
        return tokens
    }
}