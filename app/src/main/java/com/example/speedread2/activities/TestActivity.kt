package com.example.speedread2.activities

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.speedread2.R
import com.example.speedread2.database.AppDatabase
import com.example.speedread2.database.entities.Question
import com.example.speedread2.databinding.ActivityTestBinding
import com.example.speedread2.utils.RewardManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TestActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTestBinding
    private var questions: List<Question> = emptyList()
    private var currentIdx = 0
    private var correctCount = 0
    private var textId = -1
    private var literatureId = -1
    private var sourceCategory: String = "Стихи"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTestBinding.inflate(layoutInflater)
        setContentView(binding.root)

        textId = intent.getIntExtra("textId", -1)
        literatureId = intent.getIntExtra("literatureId", -1)
        sourceCategory = intent.getStringExtra("sourceCategory") ?: "Стихи"

        if (textId == -1 && literatureId == -1) {
            Toast.makeText(this, "Ошибка: ID не передан", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        loadTestData()
    }

    private fun loadTestData() {
        lifecycleScope.launch(Dispatchers.IO) {
            val db = AppDatabase.getInstance(this@TestActivity)
            questions = if (literatureId != -1) {
                db.questionDao().getQuestionsByLiteratureId(literatureId)
            } else {
                db.questionDao().getQuestionsByTextId(textId)
            }

            withContext(Dispatchers.Main) {
                if (questions.isEmpty()) {
                    Toast.makeText(this@TestActivity, "Тесты для этого произведения пока не добавлены", Toast.LENGTH_SHORT).show()
                    finish()
                } else {
                    showQuestion()
                }
            }
        }
    }

    private fun showQuestion() {
        if (currentIdx >= questions.size) {
            showResultsDialog()
            return
        }

        val q = questions[currentIdx]
        binding.testProgressBar.progress = ((currentIdx.toFloat() / questions.size) * 100).toInt()
        binding.tvQuestion.text = q.questionText

        val options = mutableListOf(q.correctAnswer, q.option1, q.option2, q.option3)
            .filter { !it.isNullOrBlank() }
            .shuffled()

        binding.answersContainer.removeAllViews()
        options.forEach { option ->
            val btn = createStyledButton(option)
            btn.setOnClickListener {
                checkAnswer(option == q.correctAnswer)
            }
            binding.answersContainer.addView(btn)
        }
    }

    private fun createStyledButton(text: String): Button {
        return Button(this).apply {
            this.text = text
            textSize = 16f
            setPadding(24, 16, 24, 16)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 0, 0, 12)
            }

            val gradientDrawable = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 24f
                setColor(Color.WHITE)
                setStroke(2, ContextCompat.getColor(context, R.color.primary))
            }

            background = gradientDrawable
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        }
    }

    private fun checkAnswer(isCorrect: Boolean) {
        if (isCorrect) correctCount++
        currentIdx++
        showQuestion()
    }

    private fun saveResultsToProfile() {
        val prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE)
        val userId = prefs.getInt("currentUserId", -1)
        if (userId == -1) return

        val errors = questions.size - correctCount
        val coins = when (errors) {
            0 -> 10
            1 -> 5
            else -> 0
        }
        val xp = 15

        lifecycleScope.launch(Dispatchers.IO) {
            val db = AppDatabase.getInstance(this@TestActivity)
            val rewardManager = RewardManager.getInstance(db.userDao())

            rewardManager.grantCoins(userId, coins)
            rewardManager.grantExperience(userId, xp)
            db.userStatsDao().incrementTestsPassed(userId)
        }
    }

    private fun showResultsDialog() {
        saveResultsToProfile()

        // 🔥 Рассчитываем монеты за тест для отображения в диалоге
        val errors = questions.size - correctCount
        val testCoins = when (errors) {
            0 -> 10
            1 -> 5
            else -> 0
        }

        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_test_result, null)
        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        val tvScore = dialogView.findViewById<TextView>(R.id.tvScore)
        val tvMessage = dialogView.findViewById<TextView>(R.id.tvMessage)
        val tvResultEmoji = dialogView.findViewById<TextView>(R.id.tvResultEmoji)
        val tvTestCoins = dialogView.findViewById<TextView>(R.id.tvTestCoins)
        val btnFinish = dialogView.findViewById<Button>(R.id.btnFinish)

        tvScore.text = "$correctCount/${questions.size}"

        // 🔥 Устанавливаем количество полученных монет
        tvTestCoins.text = testCoins.toString()

        val (emoji, messageText, messageColorRes) = when {
            correctCount == questions.size && questions.size > 0 -> {
                Triple("🏆", "Молодец! 🎉\nТы ответил на все вопросы правильно!", R.color.accent_success)
            }
            correctCount >= questions.size / 2 -> {
                Triple("👍", "Так держать!\nЧуть-чуть не хватило до идеала.", R.color.accent_warning)
            }
            else -> {
                Triple("📚", "Неплохо, но ты можешь лучше!\nПрочитай текст ещё раз и попробуй снова.", R.color.accent_info)
            }
        }

        tvResultEmoji.text = emoji
        tvMessage.text = messageText
        tvMessage.setTextColor(ContextCompat.getColor(this, messageColorRes))

        btnFinish.setOnClickListener {
            dialog.dismiss()

            val intent = when (sourceCategory) {
                "Стихи" -> Intent(this, PoemsActivity::class.java)
                "Стихи: больше слов" -> Intent(this, LongPoemsActivity::class.java)
                "Рассказы" -> Intent(this, StoriesActivity::class.java)
                else -> Intent(this, PoemsActivity::class.java)
            }
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(intent)
            finish()
        }

        dialog.show()
    }
}