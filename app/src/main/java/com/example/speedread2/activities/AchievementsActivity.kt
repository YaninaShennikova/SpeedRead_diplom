package com.example.speedread2.activities

import android.content.Context
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.speedread2.R
import com.example.speedread2.adapters.AchievementAdapter
import com.example.speedread2.databinding.ActivityAchievementsBinding
import com.example.speedread2.database.AppDatabase
import com.example.speedread2.ui.theme.ThemeManager
import com.example.speedread2.utils.ThemeHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AchievementsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAchievementsBinding
    private lateinit var db: AppDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAchievementsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = AppDatabase.getInstance(this)

        setupToolbar()
        applyBackground()  // 🔥 Применяем фон из магазина
        loadAchievements()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setTitle("🏆 Достижения")

        val toolbar = binding.toolbar
        val tvTitle = toolbar.findViewById<android.widget.TextView>(androidx.appcompat.R.id.action_bar_title)
        tvTitle?.setTextAlignment(android.view.View.TEXT_ALIGNMENT_CENTER)

        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }

    // 🔥 ПРИМЕНЯЕМ ФОН ИЗ ТЕМЫ (КУПЛЕННЫЙ В МАГАЗИНЕ)
    private fun applyBackground() {
        val theme = ThemeManager.currentTheme.value
        // Применяем фон к корневому контейнеру
        ThemeHelper.applyBackground(binding.root, theme)
    }

    private fun loadAchievements() {
        val prefs = getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        val currentUserId = prefs.getInt("currentUserId", -1)

        lifecycleScope.launch {
            val allAchievements = withContext(Dispatchers.IO) {
                db.achievementDao().getAllAchievements()
            }
            val unlockedAchievements = withContext(Dispatchers.IO) {
                if (currentUserId != -1) {
                    db.achievementDao().getUnlockedAchievementsForUser(currentUserId)
                } else {
                    emptyList()
                }
            }
            val unlockedIds = unlockedAchievements.map { it.id }.toSet()

            binding.rvAchievements.layoutManager = LinearLayoutManager(this@AchievementsActivity)
            binding.rvAchievements.adapter = AchievementAdapter(allAchievements, unlockedIds)
        }
    }
}