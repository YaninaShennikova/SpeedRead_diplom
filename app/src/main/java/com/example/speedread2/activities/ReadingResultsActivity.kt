package com.example.speedread2.activities

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.speedread2.R
import com.example.speedread2.database.AppDatabase
import com.example.speedread2.database.entities.UserAchievement
import com.example.speedread2.databinding.ActivityReadingResultsBinding
import com.example.speedread2.utils.RewardManager
import com.google.android.material.snackbar.Snackbar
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

        setupResults()
        processRewards()
        checkQuestions()

        binding.btnFinishResults.setOnClickListener {
            if (hasQuestions && !isTongueTwister) {
                val intent = Intent(this, TestActivity::class.java).apply {
                    putExtra("textId", textId)
                    putExtra("literatureId", literatureId)
                }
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
        binding.tvSpeedResult.text = "$readingSpeed слов/мин"
        binding.tvCoinsResult.text = "+$rewardCoins"
        binding.tvXpGained.text = "+$xpGained XP"
        binding.coinsContainer.visibility = android.view.View.GONE
    }

    private fun checkQuestions() {
        if (isTongueTwister) {
            hasQuestions = false
            binding.btnFinishResults.text = "ВЕРНУТЬСЯ В МЕНЮ"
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

    private fun processRewards() {
        val prefs = getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        val currentUserId = prefs.getInt("currentUserId", -1)

        if (currentUserId == -1) return

        lifecycleScope.launch {
            // Начисляем монеты
            rewardManager.grantCoins(currentUserId, rewardCoins)

            // Начисляем опыт
            val (_, leveledUp) = rewardManager.grantExperience(currentUserId, xpGained)

            // Обновляем статистику
            withContext(Dispatchers.IO) {
                database.userStatsDao().incrementTextsRead(currentUserId)
                database.userStatsDao().updateReadingSpeed(currentUserId, readingSpeed)
            }

            // Проверка достижений
            val stats = withContext(Dispatchers.IO) {
                database.userStatsDao().getUserStats(currentUserId)
            }

            // Достижение "Книжный червь" (30 текстов)
            val bookwormAchievement = withContext(Dispatchers.IO) {
                database.achievementDao().getAchievementByKey("bookworm")
            }

            if (bookwormAchievement != null && stats != null) {
                val alreadyUnlocked = withContext(Dispatchers.IO) {
                    database.achievementDao().isAchievementUnlocked(currentUserId, bookwormAchievement.id)
                }

                if (stats.totalTextsRead >= 30 && !alreadyUnlocked) {
                    withContext(Dispatchers.IO) {
                        val user = database.userDao().getUserById(currentUserId)
                        user?.let {
                            database.userDao().updateCoins(currentUserId, it.coins + bookwormAchievement.rewardCoins)
                        }
                        database.achievementDao().insertUserAchievement(
                            UserAchievement(currentUserId, bookwormAchievement.id, System.currentTimeMillis())
                        )
                    }
                    withContext(Dispatchers.Main) {
                        showAchievementDialog(bookwormAchievement)
                    }
                }
            }

            // Достижение "Скорость" (110 слов/мин)
            val speedAchievement = withContext(Dispatchers.IO) {
                database.achievementDao().getAchievementByKey("speed_demon")
            }

            if (speedAchievement != null && stats != null) {
                val alreadyUnlocked = withContext(Dispatchers.IO) {
                    database.achievementDao().isAchievementUnlocked(currentUserId, speedAchievement.id)
                }

                if (readingSpeed >= 110 && !alreadyUnlocked) {
                    withContext(Dispatchers.IO) {
                        val user = database.userDao().getUserById(currentUserId)
                        user?.let {
                            database.userDao().updateCoins(currentUserId, it.coins + speedAchievement.rewardCoins)
                        }
                        database.achievementDao().insertUserAchievement(
                            UserAchievement(currentUserId, speedAchievement.id, System.currentTimeMillis())
                        )
                    }
                    withContext(Dispatchers.Main) {
                        showAchievementDialog(speedAchievement)
                    }
                }
            }

            // Достижения за уровень
            val updatedUser = withContext(Dispatchers.IO) {
                database.userDao().getUserById(currentUserId)
            }

            if (leveledUp && updatedUser != null) {
                val newlyUnlocked = withContext(Dispatchers.IO) {
                    database.achievementDao().getNewlyUnlockedAchievements(currentUserId, updatedUser.level)
                }

                newlyUnlocked.forEach { achievement ->
                    if (achievement.iconKey == "bookworm" ||
                        achievement.iconKey == "speed_demon" ||
                        achievement.iconKey == "attentive") {
                        return@forEach
                    }

                    val alreadyUnlocked = withContext(Dispatchers.IO) {
                        database.achievementDao().isAchievementUnlocked(currentUserId, achievement.id)
                    }

                    if (!alreadyUnlocked) {
                        withContext(Dispatchers.IO) {
                            val user = database.userDao().getUserById(currentUserId)
                            user?.let {
                                database.userDao().updateCoins(currentUserId, it.coins + achievement.rewardCoins)
                            }
                            database.achievementDao().insertUserAchievement(
                                UserAchievement(currentUserId, achievement.id, System.currentTimeMillis())
                            )
                        }
                        withContext(Dispatchers.Main) {
                            showAchievementDialog(achievement)
                        }
                    }
                }
            }

            if (leveledUp) {
                val message = "УРОВЕНЬ ПОВЫШЕН! +${RewardManager.LEVEL_UP_COIN_BONUS} монет!"
                val snackbar = Snackbar.make(binding.root, message, Snackbar.LENGTH_INDEFINITE)
                    .setAction("ОТЛИЧНО") { }
                    .setBackgroundTint(ContextCompat.getColor(this@ReadingResultsActivity, R.color.accent_purple))
                    .setActionTextColor(ContextCompat.getColor(this@ReadingResultsActivity, R.color.coin_gold))
                snackbar.show()
            }
        }
    }

    private fun showAchievementDialog(achievement: com.example.speedread2.database.entities.Achievement) {
        AlertDialog.Builder(this)
            .setTitle("🏆 НОВОЕ ДОСТИЖЕНИЕ!")
            .setMessage("${achievement.title}\n${achievement.description}\n\n+${achievement.rewardCoins} монет!")
            .setPositiveButton("Отлично!") { _, _ -> }
            .create()
            .show()
    }
}