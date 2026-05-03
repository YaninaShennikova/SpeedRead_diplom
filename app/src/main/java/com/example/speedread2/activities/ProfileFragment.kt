package com.example.speedread2.activities

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.speedread2.R
import com.example.speedread2.data.SettingsManager
import com.example.speedread2.database.AppDatabase
import com.example.speedread2.database.entities.UserAchievement
import com.example.speedread2.databinding.FragmentProfileBinding
import com.example.speedread2.ui.theme.ThemeManager
import com.example.speedread2.utils.ThemeHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private lateinit var settingsManager: SettingsManager
    private lateinit var db: AppDatabase

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        settingsManager = SettingsManager(requireContext())
        db = AppDatabase.getInstance(requireContext())
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupNavigation()
        setupUsernameEditing()
        observeData()
    }

    private fun setupNavigation() {
        binding.btnGoToShop.setOnClickListener {
            findNavController().navigate(R.id.action_nav_profile_to_shopFragment)
        }

        // Новая кнопка для всех достижений
        binding.btnAllAchievements.setOnClickListener {
            startActivity(Intent(requireContext(), AchievementsActivity::class.java))
        }
    }

    private fun setupUsernameEditing() {
        val etUsername = binding.etUsername
        val ivEdit = binding.ivEditUsername
        val prefs = requireContext().getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        val currentUserId = prefs.getInt("currentUserId", 1)

        // Кнопка редактирования
        ivEdit.setOnClickListener {
            etUsername.isEnabled = true
            etUsername.isFocusable = true
            etUsername.isFocusableInTouchMode = true
            etUsername.requestFocus()

            // Показать клавиатуру
            val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(etUsername, InputMethodManager.SHOW_IMPLICIT)

            // Установить курсор в конец текста
            etUsername.setSelection(etUsername.text.length)
        }

        // Сохранение при нажатии Enter
        etUsername.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                saveUsername(etUsername, currentUserId)
                true
            } else false
        }

        // Сохранение при потере фокуса
        etUsername.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) {
                saveUsername(etUsername, currentUserId)
            }
        }
    }

    private fun saveUsername(editText: EditText, userId: Int) {
        val newUsername = editText.text.toString().trim()

        if (newUsername.isEmpty()) {
            Toast.makeText(requireContext(), "Имя не может быть пустым", Toast.LENGTH_SHORT).show()
            return
        }

        if (newUsername.length < 3) {
            Toast.makeText(requireContext(), "Минимум 3 символа", Toast.LENGTH_SHORT).show()
            return
        }

        // Сохраняем в БД
        lifecycleScope.launch(Dispatchers.IO) {
            val user = db.userDao().getUserById(userId)
            user?.let {
                it.username = newUsername
                db.userDao().updateUser(it)
            }

            withContext(Dispatchers.Main) {
                editText.isEnabled = false
                editText.isFocusable = false
                editText.isFocusableInTouchMode = false
                editText.clearFocus()

                // Скрыть клавиатуру
                val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.hideSoftInputFromWindow(editText.windowToken, 0)

                Toast.makeText(requireContext(), "Имя обновлено", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun observeData() {
        val prefs = requireContext().getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        val currentUserId = prefs.getInt("currentUserId", 1)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {

                // Комбинируем Flow пользователя и Flow аватара
                launch {
                    combine(
                        db.userDao().getUserByIdFlow(currentUserId),
                        settingsManager.selectedAvatarKey
                    ) { user, avatarKey ->
                        user to avatarKey
                    }.collect { (user, avatarKey) ->
                        user?.let {
                            updateUserUI(it, avatarKey)
                        }
                    }
                }

                // Отдельно слушаем изменения темы
                launch {
                    ThemeManager.currentTheme.collect { theme ->
                        applyThemeColors(theme.isDark)
                    }
                }
            }
        }
    }

    private fun updateUserUI(user: com.example.speedread2.database.entities.User, avatarKey: String) {
        binding.etUsername.setText(user.username)
        binding.tvLevelLabel.text = "Уровень ${user.level}"
        binding.tvProfileCoins.text = user.coins.toString()
        binding.ivProfileAvatar.setImageResource(getAvatarResource(avatarKey))

        // Синхронизация прогресс-бара и текста опыта
        val xpToNextLevel = user.level * 100
        binding.pbExperience.max = xpToNextLevel
        binding.pbExperience.progress = user.experience
        binding.tvExperienceValue.text = "${user.experience} / $xpToNextLevel XP до уровня ${user.level + 1}"

        // Загрузка статистики скорости
        viewLifecycleOwner.lifecycleScope.launch {
            val stats = withContext(Dispatchers.IO) {
                db.userStatsDao().getUserStats(user.id)
            }
            stats?.let { s ->
                binding.tvProfileSpeed.text = "${s.readingSpeed} слов/мин"
            }
        }

        // Проверяем достижения по уровню
        viewLifecycleOwner.lifecycleScope.launch {
            checkLevelAchievements(user)
        }
    }

    // Проверка достижений, связанных с уровнем (кроме специальных)
    private suspend fun checkLevelAchievements(user: com.example.speedread2.database.entities.User) {
        val newlyUnlocked = withContext(Dispatchers.IO) {
            db.achievementDao().getNewlyUnlockedAchievements(user.id, user.level)
        }

        newlyUnlocked.forEach { achievement ->
            // Пропускаем "Книжный червь", "Скорость" и "Супер внимательный"
            if (achievement.iconKey == "bookworm" ||
                achievement.iconKey == "speed_demon" ||
                achievement.iconKey == "attentive") {
                return@forEach
            }

            showAchievementDialog(achievement)
            withContext(Dispatchers.IO) {
                val currentUser = db.userDao().getUserById(user.id)
                currentUser?.let {
                    db.userDao().updateCoins(it.id, it.coins + achievement.rewardCoins)
                    withContext(Dispatchers.Main) {
                        binding.tvProfileCoins.text = (it.coins + achievement.rewardCoins).toString()
                    }
                }
                db.achievementDao().insertUserAchievement(
                    UserAchievement(user.id, achievement.id, System.currentTimeMillis())
                )
            }
        }
    }

    private fun showAchievementDialog(achievement: com.example.speedread2.database.entities.Achievement) {
        AlertDialog.Builder(requireContext())
            .setTitle("🏆 Новое достижение!")
            .setMessage("${achievement.title}\n${achievement.description}\n\n+${achievement.rewardCoins} 🪙")
            .setPositiveButton("Отлично!", null)
            .show()
    }

    private fun applyThemeColors(isDark: Boolean) {
        val primaryColor = ThemeHelper.getPrimaryTextColor(binding.root, isDark)
        val secondaryColor = ThemeHelper.getSecondaryTextColor(binding.root, isDark)

        binding.etUsername.setTextColor(primaryColor)
        binding.tvProfileCoins.setTextColor(primaryColor)
        binding.tvLevelLabel.setTextColor(secondaryColor)
        binding.tvExperienceValue.setTextColor(secondaryColor)

        // Цвет карточек
        val cardColor = if (isDark) android.graphics.Color.parseColor("#CC1E1E1E")
        else android.graphics.Color.parseColor("#CCFFFFFF")

        binding.cardLevel.setCardBackgroundColor(cardColor)
        binding.cardCoinsStat.setCardBackgroundColor(cardColor)
        binding.cardSpeed.setCardBackgroundColor(cardColor)
    }

    private fun getAvatarResource(key: String): Int {
        return when (key) {
            "devchonka_1" -> R.drawable.devchonka_1
            "smayl_s_usami" -> R.drawable.smayl_s_usami
            "tipo_kosmonavt" -> R.drawable.tipo_kosmonavt
            else -> R.drawable.stickman_face
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}