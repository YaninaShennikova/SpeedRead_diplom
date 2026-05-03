package com.example.speedread2.activities

import android.content.Context
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.speedread2.adapters.AchievementAdapter
import com.example.speedread2.databinding.ActivityAchievementsBinding
import com.example.speedread2.database.AppDatabase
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
        loadAchievements()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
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

            binding.rvAchievements.adapter = AchievementAdapter(allAchievements, unlockedIds)
        }
    }
}