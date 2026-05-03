package com.example.speedread2.activities

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.speedread2.R
import com.example.speedread2.databinding.FragmentRacesBinding
import com.example.speedread2.ui.theme.ThemeManager
import com.example.speedread2.ui.viewmodels.MainViewModel
import com.example.speedread2.utils.ThemeHelper
import kotlinx.coroutines.launch

class RacesFragment : Fragment() {

    private var _binding: FragmentRacesBinding? = null
    private val binding get() = _binding!!
    
    private val viewModel: MainViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRacesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupObservers()
        setupListeners()
        
        val prefs = requireContext().getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        val currentUserId = prefs.getInt("currentUserId", -1)
        viewModel.loadUserData(currentUserId)
    }

    private fun setupObservers() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        updateUI(state)
                    }
                }
                launch {
                    ThemeManager.currentTheme.collect { theme ->
                        applyTheme(theme.isDark)
                    }
                }
            }
        }
    }

    private fun applyTheme(isDark: Boolean) {
        val primaryColor = ThemeHelper.getPrimaryTextColor(binding.root, isDark)
        val secondaryColor = ThemeHelper.getSecondaryTextColor(binding.root, isDark)

        binding.tvGreeting.setTextColor(primaryColor)
        binding.labelNextLevel.setTextColor(secondaryColor)
        binding.tvMotivation.setTextColor(primaryColor)
        binding.tvPlaySubtext.setTextColor(secondaryColor)
        
        val cardColor = if (isDark) "#CC1E1E1E" else "#CCFFFFFF"
        val parsedColor = android.graphics.Color.parseColor(cardColor)
        binding.cardProgress.setCardBackgroundColor(parsedColor)
        binding.cardMotivation.setCardBackgroundColor(parsedColor)
    }

    private fun updateUI(state: com.example.speedread2.ui.models.MainUiState) {
        with(binding) {
            tvGreeting.text = "Привет, ${state.username}!"
            tvUserLevelHeader.text = "Уровень ${state.level}"
            tvBalance.text = state.coins.toString()
            tvXpValues.text = state.xpText
            progressLevel.setProgress((state.xpProgress * 100).toInt(), true)
            tvMotivation.text = state.motivationText
            
            // ИСПРАВЛЕННАЯ ЛОГИКА АВАТАРА
            val avatarRes = getAvatarResource(state.avatarRes)
            ivUserAvatar.setImageResource(avatarRes)
            ivMainMascot.setImageResource(avatarRes)
        }
    }

    // Тот же метод маппинга, что и в EditProfileFragment для консистентности
    private fun getAvatarResource(key: String?): Int {
        return when (key) {
            "devchonka_1" -> R.drawable.devchonka_1
            "smayl_s_usami" -> R.drawable.smayl_s_usami
            "tipo_kosmonavt" -> R.drawable.tipo_kosmonavt
            "stickman_face" -> R.drawable.stickman_face
            else -> R.drawable.stickman_face
        }
    }

    private fun setupListeners() {
        binding.btnPlay.setOnClickListener {
            findNavController().navigate(R.id.action_nav_races_to_categorySelection)
        }
        
        binding.cardCoins.setOnClickListener {
            findNavController().navigate(R.id.action_nav_races_to_shopFragment)
        }

        binding.ivUserAvatar.setOnClickListener {
            // Переход в профиль, если нужно
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
