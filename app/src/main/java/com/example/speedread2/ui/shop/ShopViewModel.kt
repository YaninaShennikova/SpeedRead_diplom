package com.example.speedread2.ui.shop

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.speedread2.data.SettingsManager
import com.example.speedread2.repository.ShopRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class ShopViewModel(
    private val repository: ShopRepository,
    private val settingsManager: SettingsManager,
    private val userId: Int
) : ViewModel() {

    private val _currentTab = MutableStateFlow(ShopTab.AVATARS)
    
    private val _error = MutableSharedFlow<String>()
    val error = _error.asSharedFlow()

    private val _purchaseSuccess = MutableSharedFlow<Unit>()
    val purchaseSuccess = _purchaseSuccess.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<ShopUiState> = combine(
        _currentTab,
        settingsManager.selectedThemeId,
        settingsManager.selectedAvatarKey
    ) { tab, selectedThemeId, selectedAvatarKey ->
        Triple(tab, selectedThemeId, selectedAvatarKey)
    }.flatMapLatest { (tab, themeId, avatarKey) ->
        val type = if (tab == ShopTab.AVATARS) "avatar" else "background"
        repository.getItems(userId, type).map { itemsWithStatus ->
            itemsWithStatus.map { wrapper ->
                val item = wrapper.item
                val isOwned = wrapper.isOwned

                val isSelected = if (tab == ShopTab.AVATARS) {
                    item.resourceKey == avatarKey
                } else {
                    item.id == themeId
                }

                val state = when {
                    isSelected -> ItemState.SELECTED
                    isOwned -> ItemState.SELECT
                    else -> ItemState.BUY
                }

                ShopItemUiModel(
                    id = item.id,
                    name = item.name ?: "",
                    description = item.description ?: "",
                    price = item.price,
                    imageRes = item.imageRes,
                    resourceKey = item.resourceKey ?: "",
                    state = state,
                    isDark = item.isDark == 1
                )
            } to tab
        }
    }.combine(repository.getUserFlow(userId)) { (items, tab), user ->
        ShopUiState(
            coins = user?.coins ?: 0,
            items = items,
            currentTab = tab,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ShopUiState(isLoading = true)
    )

    fun setTab(tab: ShopTab) {
        _currentTab.value = tab
    }

    fun onAction(item: ShopItemUiModel) {
        viewModelScope.launch {
            when (item.state) {
                ItemState.BUY -> {
                    repository.purchaseItem(userId, item.id)
                        .onSuccess { _purchaseSuccess.emit(Unit) }
                        .onFailure { _error.emit(it.message ?: "Ошибка при покупке") }
                }
                ItemState.SELECT -> {
                    // ИСПРАВЛЕНО: Теперь обновляем и в БД через репозиторий
                    if (_currentTab.value == ShopTab.AVATARS) {
                        repository.selectAvatar(userId, item.resourceKey)
                    } else {
                        repository.selectTheme(userId, item.id)
                    }
                }
                ItemState.SELECTED -> {}
            }
        }
    }
}
