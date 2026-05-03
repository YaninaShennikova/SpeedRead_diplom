package com.example.speedread2.ui.models

data class MainUiState(
    val username: String = "",
    val level: Int = 1,
    val xpProgress: Float = 0f, // 0.0 to 1.0
    val xpText: String = "0/100 XP",
    val coins: Int = 0,
    val avatarRes: String = "stickman_face",
    val motivationText: String = "",
    val isLoading: Boolean = false
)
