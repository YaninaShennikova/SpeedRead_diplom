package com.example.speedread2.activities

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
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
import com.example.speedread2.database.entities.UserAchievement
import com.example.speedread2.databinding.ActivityTestBinding
import com.example.speedread2.utils.RewardManager
import com.google.android.material.snackbar.Snackbar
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTestBinding.inflate(layoutInflater)
        setContentView(binding.root)

        textId = intent.getIntExtra("textId", -1)
        literatureId = intent.getIntExtra("literatureId", -1)

        if (textId == -1 && literatureId == -1) {
            Toast.makeText(this, "Ошибка: ID не передан", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        loadTestData()

        binding.btnFinishTest.setOnClickListener {
            finish()
        }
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
            finishTest()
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

    private fun finishTest() {
        binding.testProgressBar.progress = 100
        binding.tvQuestion.visibility = View.GONE
        binding.answersContainer.visibility = View.GONE

        binding.tvResult.visibility = View.VISIBLE
        binding.tvResult.text = "Результат: $correctCount из ${questions.size}"

        binding.btnFinishTest.visibility = View.VISIBLE

        saveResultsToProfile()
    }

    private fun saveResultsToProfile() {
        val prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE)
        val userId = prefs.getInt("currentUserId", -1)
        if (userId == -1) return

        val errors = questions.size - correctCount

        lifecycleScope.launch(Dispatchers.IO) {
            val db = AppDatabase.getInstance(this@TestActivity)
            val rewardManager = RewardManager.getInstance(db.userDao())

            // 🔥 НАЧИСЛЕНИЕ МОНЕТ ПО ПРАВИЛАМ ТЕСТА
            val coins = when (errors) {
                0 -> 10      // Все верно
                1 -> 5       // Одна ошибка
                else -> 0    // Больше одной ошибки
            }

            val xp = 15  // Опыт за тест

            rewardManager.grantCoins(userId, coins)
            val (_, leveledUp) = rewardManager.grantExperience(userId, xp)

            db.userStatsDao().incrementTestsPassed(userId)

            // Код для достижения "Супер внимательный"
            db.userStatsDao().incrementTestsCorrect(userId)
            val stats = db.userStatsDao().getUserStats(userId)

            val attentiveAchievement = db.achievementDao().getAchievementByKey("attentive")
            val attentiveAchievementId = attentiveAchievement?.id

            var alreadyUnlocked = false
            if (attentiveAchievementId != null) {
                alreadyUnlocked = db.achievementDao().isAchievementUnlocked(userId, attentiveAchievementId)
            }

            if (stats != null && stats.getTotalTestsCorrect() == 3 && !alreadyUnlocked && attentiveAchievementId != null) {
                val user = db.userDao().getUserById(userId)
                if (user != null) {
                    db.userDao().updateCoins(userId, user.coins + 100)
                }

                db.achievementDao().insertUserAchievement(
                    UserAchievement(userId, attentiveAchievementId, System.currentTimeMillis())
                )

                withContext(Dispatchers.Main) {
                    showAchievementDialog()
                }
            }

            withContext(Dispatchers.Main) {
                var message = "Тест пройден! +$coins монет и +$xp XP"
                if (leveledUp) {
                    message += "\nНовый уровень!"
                }

                val snackbar = Snackbar.make(binding.root, message, Snackbar.LENGTH_INDEFINITE)
                    .setAction("ОТЛИЧНО") { }
                    .setBackgroundTint(ContextCompat.getColor(this@TestActivity, R.color.accent_purple))
                    .setActionTextColor(ContextCompat.getColor(this@TestActivity, R.color.coin_gold))

                val textView = snackbar.view.findViewById<TextView>(com.google.android.material.R.id.snackbar_text)
                textView.textSize = 20f
                textView.maxLines = 3
                textView.setTextColor(ContextCompat.getColor(this@TestActivity, R.color.white))
                textView.setTypeface(null, android.graphics.Typeface.BOLD)

                snackbar.show()
            }
        }
    }

    private fun showAchievementDialog() {
        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle("🏆 НОВОЕ ДОСТИЖЕНИЕ!")
            .setMessage("Супер внимательный\nПравильно пройдено 3 теста\n\n+100 монет!")
            .setPositiveButton("Отлично!") { _, _ -> }
            .create()
        dialog.show()
    }
}