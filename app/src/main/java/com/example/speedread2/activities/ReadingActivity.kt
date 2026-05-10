package com.example.speedread2.activities

import android.Manifest
import android.animation.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.speedread2.R
import com.example.speedread2.database.AppDatabase
import com.example.speedread2.databinding.ActivityReadingBinding
import com.example.speedread2.reading.ReadingSessionController
import com.example.speedread2.reading.ReadingUiState
import com.example.speedread2.speech.VoskSpeechEngine
import com.example.speedread2.ui.theme.ThemeManager
import com.example.speedread2.utils.ThemeHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ReadingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityReadingBinding
    private lateinit var controller: ReadingSessionController
    private var textId: Int = -1
    private var literatureId: Int = -1
    private var textType: String = "story"
    private var readingStartTime: Long = 0
    private var isReadingStarted = false
    private var isCompleted = false
    private var isRewardGiven = false
    private var characterAnimator: AnimatorSet? = null
    private var lastScrollTime = 0L
    private var lastRecognizedTime = System.currentTimeMillis()
    private lateinit var btnSkipWord: Button
    private val mainHandler = Handler(Looper.getMainLooper())
    private var skipButtonRunnable: Runnable? = null
    private var isSpeaking = false
    private var previousMatchedCount = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        ThemeManager.init(this)

        binding = ActivityReadingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        textId = intent.getIntExtra("textId", -1)
        literatureId = intent.getIntExtra("literatureId", -1)
        textType = intent.getStringExtra("textType") ?: "story"

        createSkipButton()
        loadContentAndStart()
        loadUserAvatar()
        observeTheme()

        binding.btnForceFinish.setOnClickListener {
            forceFinishReading()
        }
    }

    private fun createSkipButton() {
        btnSkipWord = Button(this).apply {
            text = "⏩ ПРОПУСТИТЬ СЛОВО"
            setBackgroundColor(Color.parseColor("#FF9800"))
            setTextColor(Color.WHITE)
            visibility = View.GONE
            setOnClickListener {
                skipCurrentWord()
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 100
                leftMargin = 50
                rightMargin = 50
            }
        }
        (binding.root as? FrameLayout)?.addView(btnSkipWord)
    }

    private fun skipCurrentWord() {
        controller.skipCurrentWord()
        hideSkipButton()
        lastRecognizedTime = System.currentTimeMillis()
        startSkipButtonTimer()
    }

    private fun showSkipButton() {
        btnSkipWord.visibility = View.VISIBLE
    }

    private fun hideSkipButton() {
        btnSkipWord.visibility = View.GONE
    }

    private fun startSkipButtonTimer() {
        skipButtonRunnable?.let { mainHandler.removeCallbacks(it) }

        skipButtonRunnable = Runnable {
            val state = controller.state.value
            val progress = state.progress
            if (isReadingStarted && !isCompleted && progress != null &&
                progress.totalMatchedWords < state.tokens.size) {
                showSkipButton()
            }
        }

        skipButtonRunnable?.let {
            mainHandler.postDelayed(it, 4000)
        }
    }

    private fun cancelSkipButtonTimer() {
        skipButtonRunnable?.let { mainHandler.removeCallbacks(it) }
        hideSkipButton()
    }

    private fun loadUserAvatar() {
        val prefs = getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        val currentUserId = prefs.getInt("currentUserId", 1)
        val db = AppDatabase.getInstance(this)

        lifecycleScope.launch {
            val user = withContext(Dispatchers.IO) {
                db.userDao().getUserById(currentUserId)
            }
            user?.let {
                binding.ivCharacter.setImageResource(getAvatarResource(it.selectedAvatar))
            }
        }
    }

    private fun getAvatarResource(key: String?): Int {
        return when (key) {
            "devchonka_1" -> R.drawable.devchonka_1
            "smayl_s_usami" -> R.drawable.smayl_s_usami
            "tipo_kosmonavt" -> R.drawable.tipo_kosmonavt
            "stickman_face" -> R.drawable.stickman_face
            else -> R.drawable.stickman_face
        }
    }

    private fun observeTheme() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                ThemeManager.currentTheme.collect { theme ->
                    ThemeHelper.applyBackground(binding.root, theme)

                    val primaryColor = ThemeHelper.getPrimaryTextColor(binding.root, theme.isDark)
                    val secondaryColor = if (theme.isDark) {
                        ContextCompat.getColor(this@ReadingActivity, R.color.stroke_soft)
                    } else {
                        ContextCompat.getColor(this@ReadingActivity, R.color.text_secondary)
                    }

                    binding.tvProgressSteps.setTextColor(secondaryColor)
                    binding.tvHint.setTextColor(primaryColor)
                    binding.btnBack.setColorFilter(secondaryColor)
                }
            }
        }
    }

    private fun loadContentAndStart() {
        lifecycleScope.launch {
            val text = withContext(Dispatchers.IO) {
                AppDatabase.getInstance(this@ReadingActivity).textDao().getTextById(textId)
            }

            if (text == null) {
                Toast.makeText(this@ReadingActivity, "Текст не найден", Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }

            val fullText = text.content ?: text.lines ?: ""

            setupController(fullText)
            setupUi()
            observeState()
        }
    }

    private fun setupController(fullText: String) {
        controller = ReadingSessionController(VoskSpeechEngine())
        controller.loadExerciseText(fullText)
        controller.initialize(this)

        binding.karaokeView.onActiveWordLocationChanged = { localRect ->
            val now = System.currentTimeMillis()
            if (now - lastScrollTime >= 250) {
                val locationInScroll = IntArray(2)
                binding.karaokeView.getLocationInWindow(locationInScroll)
                val scrollLocation = IntArray(2)
                binding.readingScrollView.getLocationInWindow(scrollLocation)

                val relativeWordTop = localRect.top + (locationInScroll[1] - scrollLocation[1])
                val relativeWordBottom = localRect.bottom + (locationInScroll[1] - scrollLocation[1])

                val currentScrollY = binding.readingScrollView.scrollY
                val scrollHeight = binding.readingScrollView.height

                if (relativeWordBottom > currentScrollY + scrollHeight * 0.6) {
                    val targetScrollY = (relativeWordTop - scrollHeight * 0.3).toInt().coerceAtLeast(0)
                    binding.readingScrollView.smoothScrollTo(0, targetScrollY)
                    lastScrollTime = now
                }
            }
        }
    }

    private fun setupUi() {
        binding.btnBack.setOnClickListener { finish() }
        binding.btnMicrophone.setOnClickListener {
            if (!isReadingStarted) {
                startReading()
            } else {
                toggleMicrophone()
            }
        }
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                controller.state.collect { state ->
                    render(state)

                    val isCurrentlySpeaking = state.speechDetected
                    if (isCurrentlySpeaking && !isSpeaking) {
                        isSpeaking = true
                        controller.onSpeechStarted()
                    } else if (!isCurrentlySpeaking && isSpeaking) {
                        isSpeaking = false
                        controller.onSpeechEnded()
                    }

                }
            }
        }
    }

    private fun render(state: ReadingUiState) {
        val progress = state.progress
        if (progress != null) {
            val targetProgress = progress.coveragePercent
            ObjectAnimator.ofInt(binding.readingProgressBar, "progress", binding.readingProgressBar.progress, targetProgress).apply {
                duration = 500
                interpolator = AccelerateDecelerateInterpolator()
                start()
            }

            val totalWords = state.tokens.size
            val currentWord = if (state.currentWordIndex < totalWords) state.currentWordIndex + 1 else totalWords
            binding.tvProgressSteps.text = getString(R.string.word_progress_format, currentWord, totalWords)

            if (progress.totalMatchedWords < totalWords) {
                val nextWord = state.tokens[progress.totalMatchedWords].raw
                binding.tvHint.text = "🎤 Скажите: \"$nextWord\""
            }
        }

        binding.btnMicrophone.isEnabled = state.isReady
        binding.karaokeView.updateState(state)

        if (state.isListening) {
            binding.btnMicrophone.text = "ОСТАНОВИТЬ"
            binding.btnMicrophone.setIconResource(R.drawable.ic_mic)
            binding.ivMicStatus.alpha = 1.0f
            startCharacterAnimation()

            val matchedCount = state.progress?.matchedTokenIndices?.size ?: 0
            if (matchedCount > 0) {
                binding.btnForceFinish.visibility = View.VISIBLE
            } else {
                binding.btnForceFinish.visibility = View.GONE
            }

            if (state.speechDetected) {
                lastRecognizedTime = System.currentTimeMillis()
                cancelSkipButtonTimer()
                startSkipButtonTimer()
            }
        } else if (isReadingStarted) {
            binding.btnMicrophone.text = "ПРОДОЛЖИТЬ"
            binding.btnMicrophone.setIconResource(R.drawable.ic_mic)
            binding.tvHint.text = "Пауза. Нажмите, чтобы продолжить"
            binding.ivMicStatus.alpha = 0.2f
            stopCharacterAnimation()
            cancelSkipButtonTimer()
        }

        state.error?.let {
            Toast.makeText(this, it, Toast.LENGTH_SHORT).show()
        }

        if (state.progress?.isCompleted == true && isReadingStarted && !isCompleted) {
            handleSuccessfulReading(state)
        }
    }

    private fun forceFinishReading() {
        if (isCompleted) return

        val state = controller.state.value
        val matchedWordsCount = state.progress?.matchedTokenIndices?.size ?: 0

        if (matchedWordsCount < 2) {
            Toast.makeText(this, "Прочитайте хотя бы 2 слова, чтобы завершить чтение", Toast.LENGTH_LONG).show()
            return
        }

        controller.stop()
        isCompleted = true
        isReadingStarted = false

        binding.btnMicrophone.isEnabled = false
        binding.btnMicrophone.text = "ГОТОВО!"
        binding.btnMicrophone.setBackgroundColor(Color.parseColor("#58CC02"))
        binding.btnForceFinish.visibility = View.GONE
        cancelSkipButtonTimer()
        stopCharacterAnimation()

        binding.karaokeView.forceComplete()

        if (!isRewardGiven) {
            isRewardGiven = true
            showResults()
        }
    }

    private fun startReading() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 100)
            return
        }
        isReadingStarted = true
        readingStartTime = System.currentTimeMillis()
        lastRecognizedTime = System.currentTimeMillis()
        isSpeaking = false
        previousMatchedCount = 0
        controller.start()
        startSkipButtonTimer()
    }

    private fun toggleMicrophone() {
        if (controller.state.value.isListening) {
            controller.stop()
            cancelSkipButtonTimer()
        } else {
            controller.start()
            startSkipButtonTimer()
        }
    }

    private fun handleSuccessfulReading(state: ReadingUiState) {
        if (isCompleted) return

        isCompleted = true
        isReadingStarted = false
        controller.stop()

        binding.btnMicrophone.isEnabled = false
        binding.btnMicrophone.text = "ОТЛИЧНО!"
        binding.btnMicrophone.setBackgroundColor(Color.parseColor("#58CC02"))
        binding.btnForceFinish.visibility = View.GONE
        cancelSkipButtonTimer()

        if (!isRewardGiven) {
            isRewardGiven = true
            showResults()
        }
    }

    private fun showResults() {
        if (!isFinishing) {
            val state = controller.state.value
            val readingSpeed = state.score?.wpm ?: 0

            val rewardCoins = when (textType) {
                "poem" -> 15
                "fable" -> 30
                else -> 45
            }

            val xpGained = when (textType) {
                "poem" -> 30
                "fable" -> 40
                else -> 50
            }

            val intent = Intent(this, ReadingResultsActivity::class.java).apply {
                putExtra("textId", textId)
                putExtra("literatureId", literatureId)
                putExtra("readingSpeed", readingSpeed)
                putExtra("rewardCoins", rewardCoins)
                putExtra("xpGained", xpGained)
            }
            startActivity(intent)
            finish()
        }
    }

    private fun startCharacterAnimation() {
        if (characterAnimator != null) return
        binding.ivCharacter.visibility = View.VISIBLE

        val moveY = ObjectAnimator.ofFloat(binding.ivCharacter, "translationY", 0f, -10f).apply {
            duration = 500
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
        }
        characterAnimator = AnimatorSet().apply {
            play(moveY)
            start()
        }
    }

    private fun stopCharacterAnimation() {
        characterAnimator?.cancel()
        characterAnimator = null
        binding.ivCharacter.translationY = 0f
    }

    override fun onDestroy() {
        super.onDestroy()
        cancelSkipButtonTimer()
        if (::controller.isInitialized) {
            controller.release()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startReading()
            } else {
                Toast.makeText(this, "Микрофон нужен для чтения", Toast.LENGTH_SHORT).show()
            }
        }
    }
}