package com.example.speedread2.ui.shop

data class ShopUiState(
    val coins: Int = 0,
    val items: List<ShopItemUiModel> = emptyList(),
    val currentTab: ShopTab = ShopTab.AVATARS,
    val isLoading: Boolean = false,
    val error: String? = null,
    val purchaseSuccess: Boolean = false
)

enum class ShopTab { AVATARS, THEMES }

data class ShopItemUiModel(
    val id: Int,
    val name: String,
    val description: String,
    val price: Int,
    val imageRes: Int,
    val resourceKey: String,
    val state: ItemState,
    val isDark: Boolean = false
)

enum class ItemState { BUY, SELECT, SELECTED }
