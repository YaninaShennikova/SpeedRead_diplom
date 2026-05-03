package com.example.speedread2.ui.theme

import android.content.Context
import com.example.speedread2.data.SettingsManager
import com.example.speedread2.database.AppDatabase
import com.example.speedread2.repository.ThemeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * Глобальный менеджер темы приложения.
 * Обеспечивает централизованный доступ к состоянию темы через StateFlow.
 */
object ThemeManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    
    private var _currentTheme: StateFlow<ThemeState>? = null
    
    /**
     * Поток текущего состояния темы. 
     * Доступен для подписки или мгновенного получения значения через .value.
     * @throws IllegalStateException если вызвать до [init].
     */
    val currentTheme: StateFlow<ThemeState>
        get() = _currentTheme ?: throw IllegalStateException("ThemeManager must be initialized before use")

    /**
     * Инициализация менеджера. 
     * Рекомендуется вызывать в onCreate первой запускаемой Activity.
     * Использует applicationContext для предотвращения утечек памяти.
     */
    fun init(context: Context) {
        if (_currentTheme != null) return

        val appContext = context.applicationContext
        val settingsManager = SettingsManager(appContext)
        val shopDao = AppDatabase.getInstance(appContext).shopDao()
        val repository = ThemeRepository(settingsManager, shopDao)

        _currentTheme = repository.currentTheme.stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = ThemeState(id = -1, imageRes = 0, isDark = false)
        )
    }
}
