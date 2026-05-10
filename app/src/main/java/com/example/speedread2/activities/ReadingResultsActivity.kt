package com.example.speedread2.activities

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.speedread2.R
import com.example.speedread2.database.AppDatabase
import com.example.speedread2.database.entities.UserAchievement
import com.example.speedread2.databinding.ActivityReadingResultsBinding
import com.example.speedread2.utils.RewardManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ReadingResultsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityReadingResultsBinding
    private lateinit var database: AppDatabase
    private lateinit var rewardManager: RewardManager

    private var textId: Int = -1
    private var literatureId: Int = -1
    private var readingSpeed: Int = 0
    private var rewardCoins: Int = 0
    private var xpGained: Int = 0
    private var hasQuestions: Boolean = false
    private var isTongueTwister: Boolean = false
    private var sourceCategory: String = "Стихи"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityReadingResultsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        database = AppDatabase.getInstance(this)
        rewardManager = RewardManager.getInstance(database.userDao())

        textId = intent.getIntExtra("textId", -1)
        literatureId = intent.getIntExtra("literatureId", -1)
        readingSpeed = intent.getIntExtra("readingSpeed", 0)
        rewardCoins = intent.getIntExtra("rewardCoins", 0)
        xpGained = intent.getIntExtra("xpGained", 0)
        isTongueTwister = intent.getBooleanExtra("isTongueTwister", false)
        sourceCategory = intent.getStringExtra("sourceCategory") ?: "Стихи"

        setupResults()
        processRewards()
        checkQuestions()

        binding.btnFinishResults.setOnClickListener {
            if (hasQuestions && !isTongueTwister) {
                val intent = Intent(this, TestActivity::class.java).apply {
                    putExtra("textId", textId)
                    putExtra("literatureId", literatureId)
                    putExtra("sourceCategory", sourceCategory)
                }
                startActivity(intent)
            } else if (isTongueTwister) {
                val intent = Intent(this, MainActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
                intent.putExtra("navigate_to_academy", true)
                startActivity(intent)
            } else {
                val intent = Intent(this, MainActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
                startActivity(intent)
            }
            finish()
        }
    }

    private fun setupResults() {
        binding.tvCoinsResult.text = "+$rewardCoins"
        binding.tvXpGained.text = "+$xpGained"

        if (isTongueTwister) {
            binding.speedCard.visibility = View.GONE
        } else {
            binding.speedCard.visibility = View.VISIBLE
            binding.tvSpeedResult.text = "$readingSpeed слов/мин"
        }

        binding.coinsContainer.visibility = View.GONE
    }

    private fun checkQuestions() {
        if (isTongueTwister) {
            hasQuestions = false
            binding.btnFinishResults.text = "В АКАДЕМИЮ"
            return
        }

        lifecycleScope.launch {
            val questions = withContext(Dispatchers.IO) {
                if (literatureId != -1) {
                    database.questionDao().getQuestionsByLiteratureId(literatureId)
                } else {
                    database.questionDao().getQuestionsByTextId(textId)
                }
            }
            hasQuestions = questions.isNotEmpty()
            if (hasQuestions) {
                binding.btnFinishResults.text = "ПЕРЕЙТИ К ТЕСТУ"
            } else {
                binding.btnFinishResults.text = "ВЕРНУТЬСЯ В МЕНЮ"
            }
        }
    }

    // 🎉 ПРАЗДНИЧНАЯ АНИМАЦИЯ (текст по центру + звук)
    private fun showAchievementCelebration(emoji: String, title: String, message: String, rewardCoins: Int) {
        // Создаём контейнер
        val container = FrameLayout(this)
        container.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )

        // Инфлейтим разметку
        val celebrationView = LayoutInflater.from(this).inflate(R.layout.achievement_celebration, container, false)
        val tvEmoji = celebrationView.findViewById<TextView>(R.id.tvEmoji)
        val tvTitle = celebrationView.findViewById<TextView>(R.id.tvTitle)
        val tvMessage = celebrationView.findViewById<TextView>(R.id.tvMessage)
        val tvReward = celebrationView.findViewById<TextView>(R.id.tvReward)

        tvEmoji.text = emoji
        tvTitle.text = title
        tvMessage.text = message
        tvReward.text = "+$rewardCoins монет"

        container.addView(celebrationView)

        // Добавляем на экран
        try {
            (window.decorView as ViewGroup).addView(container)
        } catch (e: Exception) {
            e.printStackTrace()
            return
        }

        // Звук монет
        try {
            val mediaPlayer = MediaPlayer.create(this, R.raw.coin_sound)
            mediaPlayer?.start()
            mediaPlayer?.setOnCompletionListener { it.release() }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Анимация появления центрального окна
        celebrationView.alpha = 0f
        celebrationView.scaleX = 0.5f
        celebrationView.scaleY = 0.5f

        celebrationView.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(300)
            .start()

        // Удаляем через 4 секунды
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                celebrationView.animate()
                    .alpha(0f)
                    .scaleX(0.5f)
                    .scaleY(0.5f)
                    .setDuration(300)
                    .withEndAction {
                        try {
                            (container.parent as? ViewGroup)?.removeView(container)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                    .start()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }, 4250)
    }

    private fun processRewards() {
        val prefs = getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        val currentUserId = prefs.getInt("currentUserId", -1)

        if (currentUserId == -1) return

        lifecycleScope.launch {
            rewardManager.grantCoins(currentUserId, rewardCoins)
            val (_, leveledUp) = rewardManager.grantExperience(currentUserId, xpGained)

            withContext(Dispatchers.IO) {
                database.userStatsDao().incrementTextsRead(currentUserId)

                if (!isTongueTwister && readingSpeed > 0) {
                    val currentStats = database.userStatsDao().getUserStats(currentUserId)
                    val currentBestSpeed = currentStats?.readingSpeed ?: 0
                    if (readingSpeed > currentBestSpeed) {
                        database.userStatsDao().updateReadingSpeed(currentUserId, readingSpeed)
                    }
                }
            }

            val updatedUser = withContext(Dispatchers.IO) {
                database.userDao().getUserById(currentUserId)
            }

            // 🎉 ПРОВЕРКА ДОСТИЖЕНИЙ ПО УРОВНЯМ (2, 5, 10)
            if (leveledUp && updatedUser != null) {
                when (updatedUser.level) {
                    2 -> {
                        val achievement = withContext(Dispatchers.IO) {
                            database.achievementDao().getAchievementByKey("novice")
                        }
                        if (achievement != null && !database.achievementDao().isAchievementUnlocked(currentUserId, achievement.id)) {
                            withContext(Dispatchers.IO) {
                                database.userDao().updateCoins(currentUserId, (updatedUser.coins + achievement.rewardCoins))
                                database.achievementDao().insertUserAchievement(
                                    UserAchievement(currentUserId, achievement.id, System.currentTimeMillis())
                                )
                            }
                            withContext(Dispatchers.Main) {
                                showAchievementCelebration("⭐", "Ура! Достижение!", "Вы достигли 2 уровня!", achievement.rewardCoins)
                            }
                        }
                    }
                    5 -> {
                        val achievement = withContext(Dispatchers.IO) {
                            database.achievementDao().getAchievementByKey("curious")
                        }
                        if (achievement != null && !database.achievementDao().isAchievementUnlocked(currentUserId, achievement.id)) {
                            withContext(Dispatchers.IO) {
                                database.userDao().updateCoins(currentUserId, (updatedUser.coins + achievement.rewardCoins))
                                database.achievementDao().insertUserAchievement(
                                    UserAchievement(currentUserId, achievement.id, System.currentTimeMillis())
                                )
                            }
                            withContext(Dispatchers.Main) {
                                showAchievementCelebration("🔍", "Ура! Достижение!", "Вы достигли 5 уровня!", achievement.rewardCoins)
                            }
                        }
                    }
                    10 -> {
                        val achievement = withContext(Dispatchers.IO) {
                            database.achievementDao().getAchievementByKey("master")
                        }
                        if (achievement != null && !database.achievementDao().isAchievementUnlocked(currentUserId, achievement.id)) {
                            withContext(Dispatchers.IO) {
                                database.userDao().updateCoins(currentUserId, (updatedUser.coins + achievement.rewardCoins))
                                database.achievementDao().insertUserAchievement(
                                    UserAchievement(currentUserId, achievement.id, System.currentTimeMillis())
                                )
                            }
                            withContext(Dispatchers.Main) {
                                showAchievementCelebration("🏆", "Ура! Достижение!", "Вы достигли 10 уровня!", achievement.rewardCoins)
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
    }
}