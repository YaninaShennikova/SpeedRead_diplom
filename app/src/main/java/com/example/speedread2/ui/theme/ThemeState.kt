package com.example.speedread2.ui.theme

/**
 * Чистая UI-модель состояния темы.
 */
data class ThemeState(
    val id: Int,
    val imageRes: Int,
    val isDark: Boolean
) {
    /**
     * Возвращает true, если выбрана классическая тема (без фонового изображения).
     */
    val isClassic: Boolean get() = imageRes == 0
}
