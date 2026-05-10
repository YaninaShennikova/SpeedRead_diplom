package com.example.speedread2.activities

import android.graphics.Color
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.example.speedread2.R
import com.example.speedread2.databinding.ActivityMainBinding
import com.example.speedread2.database.AppDatabase
import com.example.speedread2.ui.theme.ThemeManager
import com.example.speedread2.utils.ThemeHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        ThemeManager.init(this)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupNavigation()
        observeTheme()

        // 🔥 ПРЕДЗАГРУЗКА ДАННЫХ ДЛЯ АКАДЕМИИ (чтобы при открытии было мгновенно)
        preloadAcademyData()

        if (intent?.getBooleanExtra("navigate_to_academy", false) == true) {
            binding.bottomNavigation.selectedItemId = R.id.nav_academy
        }
    }

    // 🔥 ПРЕДЗАГРУЗКА СКОРОГОВОРОК В ФОНОВОМ ПОТОКЕ
    private fun preloadAcademyData() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                AppDatabase.getInstance(this@MainActivity)
                    .tongueTwisterDao()
                    .getAllTongueTwisters()
                // Данные загрузятся в кэш Room
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun setupNavigation() {
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHostFragment.navController

        binding.bottomNavigation.setupWithNavController(navController)

        // Отслеживаем текущий пункт меню для обработки повторных нажатий
        var currentMenuItemId = R.id.nav_races

        navController.addOnDestinationChangedListener { _, destination, _ ->
            when (destination.id) {
                R.id.nav_races -> {
                    currentMenuItemId = R.id.nav_races
                    binding.bottomNavigation.selectedItemId = R.id.nav_races
                }
                R.id.nav_academy -> {
                    currentMenuItemId = R.id.nav_academy
                    binding.bottomNavigation.selectedItemId = R.id.nav_academy
                }
                R.id.nav_profile -> {
                    currentMenuItemId = R.id.nav_profile
                    binding.bottomNavigation.selectedItemId = R.id.nav_profile
                }
            }
        }

        // Обработка нажатий на нижнюю навигацию
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            val itemId = item.itemId
            if (currentMenuItemId == itemId) {
                // Повторное нажатие — возвращаемся в корень
                when (itemId) {
                    R.id.nav_races -> navController.popBackStack(R.id.nav_races, false)
                    R.id.nav_academy -> navController.popBackStack(R.id.nav_academy, false)
                    R.id.nav_profile -> navController.popBackStack(R.id.nav_profile, false)
                }
                true
            } else {
                // Первое нажатие — стандартное переключение
                navController.navigate(itemId)
                true
            }
        }
    }

    private fun observeTheme() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                ThemeManager.currentTheme.collect { theme ->
                    ThemeHelper.applyBackground(binding.root, theme)
                    updateNavigationTheme(theme.isDark)
                }
            }
        }
    }

    private fun updateNavigationTheme(isDark: Boolean) {
        val colorHex = if (isDark) "#CC000000" else "#CCFFFFFF"
        binding.bottomNavigation.setBackgroundColor(Color.parseColor(colorHex))
        binding.bottomNavigation.elevation = 0f
    }
}