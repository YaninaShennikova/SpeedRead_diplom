package com.example.speedread2.reading

import android.content.Context
import android.graphics.*
import android.text.TextPaint
import android.util.AttributeSet
import android.view.View
import com.example.speedread2.speech.TokenUnit
import com.example.speedread2.speech.PhraseAlignmentState
import com.example.speedread2.ui.theme.ThemeState

class KaraokeReadingView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var tokens: List<TokenUnit> = emptyList()
    private var activeIndex: Int = -1
    private var lastReportedIndex: Int = -1
    private var matchedIndices: Set<Int> = emptySet()

    private var isDarkTheme: Boolean = false

    var onActiveWordLocationChanged: ((RectF) -> Unit)? = null

    private val fontSize = 28f * resources.displayMetrics.scaledDensity
    private val lineSpacingMultiplier = 1.6f
    private val wordSpacing = 32f
    private val horizontalPadding = 64f
    private val verticalPadding = 64f
    private val bottomPadding = 120f  // Добавлен дополнительный отступ снизу

    private fun getColorTextPrimary() = if (isDarkTheme) Color.WHITE else Color.parseColor("#0F172A")
    private fun getColorTextSecondary() = if (isDarkTheme) Color.LTGRAY else Color.parseColor("#94A3B8")
    private val colorSuccess = Color.parseColor("#059669")
    private val colorActive = Color.parseColor("#4F46E5")

    private fun getColorActiveBg() = if (isDarkTheme) Color.parseColor("#312E81") else Color.parseColor("#EEF2FF")
    private fun getColorSuccessBg() = if (isDarkTheme) Color.parseColor("#064E3B") else Color.parseColor("#ECFDF5")

    private val paintNormal = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = fontSize
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }

    private val paintMatched = TextPaint(paintNormal).apply {
        color = colorSuccess
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private val paintActive = TextPaint(paintNormal).apply {
        color = colorActive
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    fun setTheme(theme: ThemeState) {
        if (this.isDarkTheme != theme.isDark) {
            this.isDarkTheme = theme.isDark
            invalidate()
        }
    }

    fun updateState(state: ReadingUiState) {
        val tokensChanged = this.tokens != state.tokens
        val indexChanged = this.activeIndex != state.currentWordIndex
        val matchesChanged = this.matchedIndices != state.progress?.matchedTokenIndices

        if (tokensChanged || indexChanged || matchesChanged) {
            this.tokens = state.tokens
            this.activeIndex = state.currentWordIndex
            this.matchedIndices = state.progress?.matchedTokenIndices ?: emptySet()

            if (tokensChanged) {
                requestLayout()
            }
            invalidate()

            if (indexChanged && activeIndex != -1 && activeIndex != lastReportedIndex) {
                lastReportedIndex = activeIndex
                post { reportActiveWordLocation() }
            }
        }
    }

    fun forceComplete() {
        if (tokens.isEmpty()) return
        matchedIndices = tokens.indices.toSet()
        activeIndex = tokens.size - 1
        invalidate()
        post { reportActiveWordLocation() }
    }

    private fun reportActiveWordLocation() {
        if (activeIndex < 0 || activeIndex >= tokens.size || width == 0) return

        var xCursor = horizontalPadding
        var yCursor = fontSize + verticalPadding
        val lineHeight = fontSize * lineSpacingMultiplier
        val widthLimit = width.toFloat()

        for (i in 0..activeIndex) {
            val token = tokens[i]
            val wordText = token.raw

            val textWidth = paintNormal.measureText(wordText)

            if (xCursor + textWidth > widthLimit - horizontalPadding) {
                xCursor = horizontalPadding
                yCursor += lineHeight
            }

            if (i == activeIndex) {
                val rectPaddingH = 16f
                val rectPaddingV = 8f
                val bgRect = RectF(
                    xCursor - rectPaddingH,
                    yCursor - fontSize * 0.85f - rectPaddingV,
                    xCursor + textWidth + rectPaddingH,
                    yCursor + fontSize * 0.25f + rectPaddingV
                )
                onActiveWordLocationChanged?.invoke(bgRect)
                break
            }
            xCursor += textWidth + wordSpacing
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        if (tokens.isEmpty()) {
            setMeasuredDimension(width, 0)
            return
        }

        var xCursor = horizontalPadding
        var yCursor = fontSize + verticalPadding
        val lineHeight = fontSize * lineSpacingMultiplier
        val widthLimit = width.toFloat()
        var maxHeight = yCursor + bottomPadding  // Учитываем дополнительный отступ снизу

        for (token in tokens) {
            val wordText = token.raw
            if (wordText == "\n") {
                xCursor = horizontalPadding
                yCursor += lineHeight
                maxHeight = yCursor + bottomPadding
                continue
            }

            val textWidth = paintNormal.measureText(wordText)
            if (xCursor + textWidth > widthLimit - horizontalPadding) {
                xCursor = horizontalPadding
                yCursor += lineHeight
                maxHeight = yCursor + bottomPadding
            }
            xCursor += textWidth + wordSpacing
        }

        // Добавляем дополнительный отступ для последней строки
        val finalHeight = (maxHeight + bottomPadding).toInt()
        setMeasuredDimension(width, finalHeight)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (tokens.isEmpty()) return

        var xCursor = horizontalPadding
        var yCursor = fontSize + verticalPadding
        val lineHeight = fontSize * lineSpacingMultiplier

        paintNormal.color = getColorTextPrimary()

        for (index in tokens.indices) {
            val token = tokens[index]
            val wordText = token.raw

            if (wordText == "\n") {
                xCursor = horizontalPadding
                yCursor += lineHeight
                continue
            }

            val isMatched = matchedIndices.contains(index)
            val isActive = index == activeIndex

            val paint = when {
                isActive -> paintActive
                isMatched -> paintMatched
                else -> paintNormal
            }

            val textWidth = paint.measureText(wordText)
            if (xCursor + textWidth > width - horizontalPadding) {
                xCursor = horizontalPadding
                yCursor += lineHeight
            }

            if (isActive || isMatched) {
                bgPaint.color = if (isActive) getColorActiveBg() else getColorSuccessBg()
                val rectPaddingH = 16f
                val rectPaddingV = 8f
                val bgRect = RectF(
                    xCursor - rectPaddingH,
                    yCursor - fontSize * 0.85f - rectPaddingV,
                    xCursor + textWidth + rectPaddingH,
                    yCursor + fontSize * 0.25f + rectPaddingV
                )

                canvas.drawRoundRect(bgRect, 24f, 24f, bgPaint)

                if (isActive) {
                    bgPaint.style = Paint.Style.STROKE
                    bgPaint.color = colorActive
                    bgPaint.strokeWidth = 2f
                    canvas.drawRoundRect(bgRect, 24f, 24f, bgPaint)
                    bgPaint.style = Paint.Style.FILL
                }
            }

            canvas.drawText(wordText, xCursor, yCursor, paint)
            xCursor += textWidth + wordSpacing
        }
    }
}