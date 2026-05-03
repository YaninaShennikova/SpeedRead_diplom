package com.example.speedread2.utils

import android.view.View
import androidx.core.content.ContextCompat
import com.example.speedread2.R
import com.example.speedread2.ui.theme.ThemeState

object ThemeHelper {
    
    /**
     * Устанавливает фон: либо ресурс изображения, либо стандартный цвет.
     */
    fun applyBackground(view: View, theme: ThemeState) {
        if (theme.isClassic) {
            view.setBackgroundResource(0) // Убираем картинку
            view.setBackgroundColor(ContextCompat.getColor(view.context, R.color.background))
        } else {
            view.setBackgroundResource(theme.imageRes)
        }
    }

    /**
     * Возвращает основной цвет текста (белый или темно-серый).
     */
    fun getPrimaryTextColor(view: View, isDark: Boolean): Int {
        val colorRes = if (isDark) R.color.white else R.color.text_primary
        return ContextCompat.getColor(view.context, colorRes)
    }

    /**
     * Возвращает вторичный цвет текста для описаний.
     */
    fun getSecondaryTextColor(view: View, isDark: Boolean): Int {
        val colorRes = if (isDark) R.color.stroke_soft else R.color.text_secondary
        return ContextCompat.getColor(view.context, colorRes)
    }
}
