package com.example.speedread2.activities

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.speedread2.R
import com.example.speedread2.database.AppDatabase
import com.example.speedread2.database.entities.Category
import com.example.speedread2.database.entities.User
import com.example.speedread2.databinding.DialogUnlockCategoryBinding
import com.example.speedread2.databinding.FragmentCategorySelectionBinding
import com.example.speedread2.ui.theme.ThemeManager
import com.example.speedread2.utils.ThemeHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CategorySelectionFragment : Fragment() {

    private var _binding: FragmentCategorySelectionBinding? = null
    private val binding get() = _binding!!
    private lateinit var db: AppDatabase
    private var currentUser: User? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCategorySelectionBinding.inflate(inflater, container, false)
        db = AppDatabase.getInstance(requireContext())
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        observeTheme()
        refreshCategories()
    }

    private fun observeTheme() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                ThemeManager.currentTheme.collect { theme ->
                    ThemeHelper.applyBackground(binding.root, theme)
                }
            }
        }
    }

    private fun refreshCategories() {
        lifecycleScope.launch {
            val userId = requireContext().getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
                .getInt("currentUserId", -1)

            currentUser = withContext(Dispatchers.IO) { db.userDao().getUserById(userId) }
            val categories = withContext(Dispatchers.IO) { db.categoryDao().allCategories }

            val user = currentUser
            if (user != null) {
                setupCategoryCard("Стихи", categories, user, binding.cardPoems) {
                    startActivity(Intent(requireContext(), PoemsActivity::class.java))
                }

                setupCategoryCard("Стихи: больше слов", categories, user, binding.cardLongPoems) {
                    startActivity(Intent(requireContext(), LongPoemsActivity::class.java))
                }

                setupCategoryCard("Рассказы", categories, user, binding.cardStories) {
                    startActivity(Intent(requireContext(), StoriesActivity::class.java))
                }
            }
        }
    }

    private fun setupCategoryCard(
        name: String,
        categories: List<Category>,
        user: User,
        card: View,
        onOpen: () -> Unit
    ) {
        val category = categories.find { it.name == name } ?: return

        val isLevelMet = user.level >= category.requiredLevel
        val isUnlocked = category.isPurchased || isLevelMet || category.requiredLevel <= 1

        // 🔥 УПРОЩАЕМ: убираем lockView, infoView, chevron — используем только альфу и клик
        if (isUnlocked) {
            card.alpha = 1.0f
        } else {
            card.alpha = 0.7f
        }

        card.setOnClickListener {
            if (isUnlocked) {
                onOpen()
            } else {
                showUnlockDialog(category)
            }
        }
    }

    private fun showUnlockDialog(category: Category) {
        lifecycleScope.launch {
            val userId = requireContext().getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
                .getInt("currentUserId", -1)

            val currentUser = withContext(Dispatchers.IO) {
                db.userDao().getUserById(userId)
            }

            if (currentUser == null) {
                Toast.makeText(requireContext(), "Ошибка: пользователь не найден", Toast.LENGTH_SHORT).show()
                return@launch
            }

            val dialogBinding = DialogUnlockCategoryBinding.inflate(LayoutInflater.from(requireContext()))

            dialogBinding.dialogTitle.text = "Открыть раздел \"${category.name}\"?"
            dialogBinding.tvLevelInfo.text = "🎯 Требуется уровень: ${category.requiredLevel} (у тебя ${currentUser.level})"
            dialogBinding.tvCoinsInfo.text = "💰 Стоимость: ${category.unlockPrice} монет"
            dialogBinding.tvUserBalance.text = "${currentUser.coins} монет"

            val dialog = AlertDialog.Builder(requireContext())
                .setView(dialogBinding.root)
                .setCancelable(true)
                .create()

            dialogBinding.btnCancel.setOnClickListener {
                dialog.dismiss()
            }

            dialogBinding.btnBuy.setOnClickListener {
                dialog.dismiss()
                if (currentUser.coins >= category.unlockPrice) {
                    unlockCategory(currentUser, category)
                } else {
                    Toast.makeText(requireContext(), "❌ Не хватает монет!", Toast.LENGTH_LONG).show()
                }
            }

            dialog.show()
        }
    }

    private fun unlockCategory(user: User, category: Category) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                val userId = user.id
                val freshUser = db.userDao().getUserById(userId)

                if (freshUser == null || freshUser.coins < category.unlockPrice) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(requireContext(), "Недостаточно монет для покупки!", Toast.LENGTH_SHORT).show()
                    }
                    return@withContext
                }

                freshUser.coins -= category.unlockPrice
                db.userDao().updateUser(freshUser)

                category.isPurchased = true
                db.categoryDao().updateCategory(category)

                currentUser = freshUser
            }

            Toast.makeText(requireContext(), "✅ Раздел открыт! Осталось монет: ${currentUser?.coins}", Toast.LENGTH_LONG).show()
            refreshCategories()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}