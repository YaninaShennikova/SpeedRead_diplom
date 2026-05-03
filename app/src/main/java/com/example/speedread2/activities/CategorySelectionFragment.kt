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
import com.example.speedread2.database.AppDatabase
import com.example.speedread2.database.entities.Category
import com.example.speedread2.database.entities.User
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

        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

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
            
            val user = withContext(Dispatchers.IO) { db.userDao().getUserById(userId) }
            val categories = withContext(Dispatchers.IO) { db.categoryDao().allCategories }

            if (user != null) {
                setupCategoryCard("Стихи", categories, user, binding.cardPoems) {
                    startActivity(Intent(requireContext(), PoemsActivity::class.java))
                }
                
                setupCategoryCard("Басни", categories, user, binding.cardFables) {
                    startActivity(Intent(requireContext(), FablesActivity::class.java))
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

        val lockView = when (name) {
            "Басни" -> binding.lockFables
            "Рассказы" -> binding.lockStories
            else -> null
        }
        val infoView = when (name) {
            "Басни" -> binding.tvFablesLockInfo
            "Рассказы" -> binding.tvStoriesLockInfo
            else -> null
        }
        val chevron = when (name) {
            "Басни" -> binding.ivChevron3
            "Рассказы" -> binding.ivChevron2
            else -> binding.ivChevron1
        }

        if (isUnlocked) {
            lockView?.visibility = View.GONE
            infoView?.visibility = View.GONE
            chevron.visibility = View.VISIBLE
            card.alpha = 1.0f
        } else {
            lockView?.visibility = View.VISIBLE
            infoView?.visibility = View.VISIBLE
            infoView?.text = "Нужен ${category.requiredLevel} ур. или ${category.unlockPrice} монет"
            chevron.visibility = View.GONE
            card.alpha = 0.7f
        }

        card.setOnClickListener {
            if (isUnlocked) {
                onOpen()
            } else {
                showUnlockDialog(user, category)
            }
        }
    }

    private fun showUnlockDialog(user: User, category: Category) {
        val builder = AlertDialog.Builder(requireContext())
        builder.setTitle("Открыть раздел \"${category.name}\"?")
        
        val message = "Этот раздел открывается бесплатно на ${category.requiredLevel} уровне.\n" +
                "У тебя сейчас ${user.level} уровень.\n\n" +
                "Или можно купить доступ за ${category.unlockPrice} монет.\n" +
                "Твой баланс: ${user.coins} монет."
        
        builder.setMessage(message)

        if (user.coins >= category.unlockPrice) {
            builder.setPositiveButton("Купить за ${category.unlockPrice}") { _, _ ->
                unlockCategory(user, category)
            }
        } else {
            builder.setPositiveButton("Недостаточно монет", null)
        }

        builder.setNegativeButton("Отмена", null)
        builder.show()
    }

    private fun unlockCategory(user: User, category: Category) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                // Списываем монеты
                user.coins -= category.unlockPrice
                db.userDao().updateUser(user)
                
                // Помечаем категорию как купленную
                category.isPurchased = true
                db.categoryDao().updateCategory(category)
            }
            Toast.makeText(requireContext(), "Раздел открыт!", Toast.LENGTH_SHORT).show()
            refreshCategories()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
