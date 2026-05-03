package com.example.speedread2.repository

import com.example.speedread2.dao.ShopDao
import com.example.speedread2.data.SettingsManager
import com.example.speedread2.ui.theme.ThemeState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

class ThemeRepository(
    private val settingsManager: SettingsManager,
    private val shopDao: ShopDao
) {
    /**
     * Поток данных о текущей теме.
     * Политика Fallback: если запись в БД отсутствует (null), возвращается 
     * стандартная "Классическая" тема (id темы, без картинки, светлая).
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val currentTheme: Flow<ThemeState> = settingsManager.selectedThemeId
        .flatMapLatest { id ->
            shopDao.getItemByIdFlow(id).map { item ->
                ThemeState(
                    id = id,
                    imageRes = item?.imageRes ?: 0,
                    isDark = (item?.isDark ?: 0) == 1
                )
            }
        }
}
