package com.example.speedread2.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.speedread2.database.AppDatabase
import com.example.speedread2.ui.models.MainUiState
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    fun loadUserData(userId: Int) {
        if (userId == -1) return
        
        viewModelScope.launch {
            // Подписываемся на поток данных из БД
            db.userDao().getUserByIdFlow(userId).collect { user ->
                user?.let {
                    _uiState.update { state ->
                        state.copy(
                            username = it.username ?: "Ученик",
                            level = it.level,
                            xpProgress = (it.experience % 100) / 100f,
                            xpText = "${it.experience % 100}/100 XP",
                            coins = it.coins,
                            avatarRes = it.selectedAvatar ?: "stickman_face",
                            motivationText = if (state.motivationText.isEmpty()) getRandomMotivation() else state.motivationText
                        )
                    }
                }
            }
        }
    }

    private fun getRandomMotivation(): String = listOf(
        "Сегодня отличный день для чтения!",
        "Твой мозг скажет тебе спасибо.",
        "Давай побьем вчерашний рекорд?",
        "Скорочтение — это суперсила!",
        "Готов к новой тренировке?",
        "Каждая минута чтения делает тебя умнее."
    ).random()
}
