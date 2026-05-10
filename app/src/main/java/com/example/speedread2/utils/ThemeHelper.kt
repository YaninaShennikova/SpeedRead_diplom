package com.example.speedread2.utils

import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.speedread2.R
import com.example.speedread2.ui.theme.ThemeState

object ThemeHelper {

    fun applyBackground(view: View, theme: ThemeState) {
        if (theme.isClassic) {
            view.setBackgroundResource(0)
            view.setBackgroundColor(ContextCompat.getColor(view.context, R.color.background))
        } else {
            view.setBackgroundResource(theme.imageRes)
        }
    }

    fun getPrimaryTextColor(view: View, isDark: Boolean): Int {
        val colorRes = if (isDark) R.color.white else R.color.text_primary
        return ContextCompat.getColor(view.context, colorRes)
    }

    fun getSecondaryTextColor(view: View, isDark: Boolean): Int {
        val colorRes = if (isDark) R.color.text_on_dark_secondary else R.color.text_secondary
        return ContextCompat.getColor(view.context, colorRes)
    }

    // 🔥 СТАТИЧЕСКИЙ МЕТОД для установки цвета текста
    @JvmStatic
    fun setTextColor(textView: TextView, isDark: Boolean) {
        val colorRes = if (isDark) R.color.white else R.color.text_primary
        textView.setTextColor(ContextCompat.getColor(textView.context, colorRes))
    }
}