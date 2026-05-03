package com.example.speedread2.activities

import android.graphics.Color
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.example.speedread2.R
import com.example.speedread2.databinding.ActivityMainBinding
import com.example.speedread2.ui.theme.ThemeManager
import com.example.speedread2.utils.ThemeHelper
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        ThemeManager.init(this)
        
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupNavigation()
        observeTheme()
    }

    private fun setupNavigation() {
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val navController = navHostFragment.navController

        // Стандартная привязка навигации
        binding.bottomNavigation.setupWithNavController(navController)
        
        // Обработка повторного нажатия на иконку в меню
        binding.bottomNavigation.setOnItemReselectedListener { item ->
            // Если пользователь нажал на ту же вкладку, где он сейчас (например, Профиль),
            // мы "откатываем" все открытые под-экраны (Магазин, Редактирование) назад.
            navController.popBackStack(item.itemId, false)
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
