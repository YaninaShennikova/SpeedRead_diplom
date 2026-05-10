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
import android.widget.ImageView
import android.widget.Toast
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

    private var isEditing = false
    private var originalUsername = ""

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
        binding.btnLogout.visibility = View.GONE
    }

    private fun setupNavigation() {
        binding.btnGoToShop.setOnClickListener {
            findNavController().navigate(R.id.action_nav_profile_to_shopFragment)
        }

        binding.btnAllAchievements.setOnClickListener {
            startActivity(Intent(requireContext(), AchievementsActivity::class.java))
        }
    }

    private fun setupUsernameEditing() {
        val etUsername = binding.etUsername
        val ivEdit = binding.ivEditUsername
        val btnSave = binding.btnSaveUsername
        val btnCancel = binding.btnCancelUsername
        val editButtonsLayout = binding.usernameEditButtons

        val prefs = requireContext().getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        val currentUserId = prefs.getInt("currentUserId", 1)

        // Изначально кнопки сохранения/отмены скрыты
        editButtonsLayout.visibility = View.GONE

        // Кнопка редактирования (карандаш)
        ivEdit.setOnClickListener {
            if (isEditing) return@setOnClickListener

            isEditing = true
            originalUsername = etUsername.text.toString()

            etUsername.isEnabled = true
            etUsername.isFocusable = true
            etUsername.isFocusableInTouchMode = true
            etUsername.requestFocus()
            etUsername.setSelection(etUsername.text.length)

            // Показать клавиатуру
            val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(etUsername, InputMethodManager.SHOW_IMPLICIT)

            // Скрыть кнопку редактирования, показать кнопки сохранения/отмены
            ivEdit.visibility = View.GONE
            editButtonsLayout.visibility = View.VISIBLE
        }

        // Кнопка сохранения (✅)
        btnSave.setOnClickListener {
            saveUsername(etUsername, currentUserId)
        }

        // Кнопка отмены (❌)
        btnCancel.setOnClickListener {
            etUsername.setText(originalUsername)
            exitEditingMode(etUsername, ivEdit, editButtonsLayout)
            Toast.makeText(requireContext(), "Изменения отменены", Toast.LENGTH_SHORT).show()
        }

        // Сохранение при нажатии Enter
        etUsername.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE && isEditing) {
                saveUsername(etUsername, currentUserId)
                true
            } else false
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

        lifecycleScope.launch(Dispatchers.IO) {
            val user = db.userDao().getUserById(userId)
            user?.let {
                it.username = newUsername
                db.userDao().updateUser(it)
            }

            withContext(Dispatchers.Main) {
                exitEditingMode(editText, binding.ivEditUsername, binding.usernameEditButtons)
                Toast.makeText(requireContext(), "Имя обновлено", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun exitEditingMode(editText: EditText, ivEdit: ImageView, editButtonsLayout: View) {
        isEditing = false

        editText.isEnabled = false
        editText.isFocusable = false
        editText.isFocusableInTouchMode = false
        editText.clearFocus()

        // Скрыть клавиатуру
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(editText.windowToken, 0)

        // Показать кнопку редактирования, скрыть кнопки сохранения/отмены
        ivEdit.visibility = View.VISIBLE
        editButtonsLayout.visibility = View.GONE
    }

    private fun observeData() {
        val prefs = requireContext().getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        val currentUserId = prefs.getInt("currentUserId", 1)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {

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

                launch {
                    ThemeManager.currentTheme.collect { theme ->
                        applyThemeColors(theme.isDark)
                    }
                }
            }
        }
    }

    private fun updateUserUI(user: com.example.speedread2.database.entities.User, avatarKey: String) {
        if (!isEditing) {
            binding.etUsername.setText(user.username)
        }
        binding.tvLevelLabel.text = "Уровень ${user.level}"
        binding.tvProfileCoins.text = user.coins.toString()
        binding.ivProfileAvatar.setImageResource(getAvatarResource(avatarKey))

        val xpToNextLevel = user.level * 100
        binding.pbExperience.max = xpToNextLevel
        binding.pbExperience.progress = user.experience
        binding.tvExperienceValue.text = "${user.experience} / $xpToNextLevel XP до уровня ${user.level + 1}"

        viewLifecycleOwner.lifecycleScope.launch {
            val stats = withContext(Dispatchers.IO) {
                db.userStatsDao().getUserStats(user.id)
            }
            stats?.let { s ->
                binding.tvProfileSpeed.text = "${s.readingSpeed} слов/мин"
            }
        }
    }

    private fun applyThemeColors(isDark: Boolean) {
        val primaryColor = ThemeHelper.getPrimaryTextColor(binding.root, isDark)
        val secondaryColor = ThemeHelper.getSecondaryTextColor(binding.root, isDark)

        binding.tvProfileCoins.setTextColor(primaryColor)
        binding.tvLevelLabel.setTextColor(secondaryColor)
        binding.tvExperienceValue.setTextColor(secondaryColor)
        binding.tvSpeedLabel.setTextColor(secondaryColor)
        binding.tvProfileSpeed.setTextColor(primaryColor)

        val cardColor = if (isDark) android.graphics.Color.parseColor("#1E1E1E")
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