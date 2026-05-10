package com.example.speedread2.activities

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.speedread2.R
import com.example.speedread2.database.AppDatabase
import com.example.speedread2.database.entities.TongueTwister
import com.example.speedread2.databinding.ActivityAcademyBinding
import com.example.speedread2.ui.theme.ThemeManager
import com.example.speedread2.utils.ThemeHelper
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

class AcademyFragment : Fragment() {

    private var _binding: ActivityAcademyBinding? = null
    private val binding get() = _binding!!

    private var cachedTongueTwisters: List<TongueTwister>? = null
    private var selectedDifficulty: Int? = null
    private var currentSort: Int = 0
    private var isLoading = false

    private val collator = Collator.getInstance(Locale("ru")).apply {
        strength = Collator.PRIMARY
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = ActivityAcademyBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnBack.visibility = View.GONE
        setupFilters()
        setupSort()

        if (cachedTongueTwisters == null && !isLoading) {
            showLoading()
            loadData()
        } else if (cachedTongueTwisters != null) {
            applyFilterAndSort()
        }

        observeTheme()
    }

    // 🔥 ПОКАЗЫВАЕМ ПРОГРЕСС-БАР
    private fun showLoading() {
        binding.progressBar.visibility = View.VISIBLE
        binding.containerTongueTwisters.visibility = View.GONE
    }

    // 🔥 СКРЫВАЕМ ПРОГРЕСС-БАР И ПОКАЗЫВАЕМ СПИСОК
    private fun hideLoading() {
        binding.progressBar.visibility = View.GONE
        binding.containerTongueTwisters.visibility = View.VISIBLE
    }

    private fun setupFilters() {
        updateFilterChips()

        binding.chipAll.setOnClickListener { selectDifficulty(null) }
        binding.chipEasy.setOnClickListener { selectDifficulty(1) }
        binding.chipMedium.setOnClickListener { selectDifficulty(2) }
        binding.chipHard.setOnClickListener { selectDifficulty(3) }
    }

    private fun updateFilterChips() {
        binding.chipAll.setCompoundDrawablesRelative(null, null, null, null)
        binding.chipEasy.setCompoundDrawablesRelative(null, null, null, null)
        binding.chipMedium.setCompoundDrawablesRelative(null, null, null, null)
        binding.chipHard.setCompoundDrawablesRelative(null, null, null, null)

        binding.chipAll.text = "Все"
        binding.chipEasy.text = "⭐ Лёгкие"
        binding.chipMedium.text = "⭐⭐ Средние"
        binding.chipHard.text = "⭐⭐⭐ Сложные"

        updateChipsTextColor()
    }

    private fun updateChipsTextColor() {
        val easyColor = Color.parseColor("#4CAF50")
        val mediumColor = Color.parseColor("#FFC107")
        val hardColor = Color.parseColor("#F44336")
        val defaultColor = Color.parseColor("#666666")

        binding.chipEasy.setTextColor(easyColor)
        binding.chipMedium.setTextColor(mediumColor)
        binding.chipHard.setTextColor(hardColor)
        binding.chipAll.setTextColor(defaultColor)
    }

    private fun setupSort() {
        binding.btnSort.setOnClickListener {
            showSortDialog()
        }
    }

    private fun showSortDialog() {
        val sortItems = arrayOf(
            "По умолчанию",
            "По названию (А → Я)",
            "По названию (Я → А)",
            "По сложности (сначала лёгкие)",
            "По сложности (сначала сложные)"
        )

        AlertDialog.Builder(requireContext())
            .setTitle("Выберите сортировку")
            .setItems(sortItems) { _, which ->
                currentSort = which
                applyFilterAndSort()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun selectDifficulty(difficulty: Int?) {
        selectedDifficulty = difficulty
        updateChipsBackground()
        applyFilterAndSort()
    }

    private fun updateChipsBackground() {
        val activeBg = R.drawable.bg_chip_filter_active
        val inactiveBg = R.drawable.bg_chip_filter

        binding.chipAll.setBackgroundResource(if (selectedDifficulty == null) activeBg else inactiveBg)
        binding.chipEasy.setBackgroundResource(if (selectedDifficulty == 1) activeBg else inactiveBg)
        binding.chipMedium.setBackgroundResource(if (selectedDifficulty == 2) activeBg else inactiveBg)
        binding.chipHard.setBackgroundResource(if (selectedDifficulty == 3) activeBg else inactiveBg)
    }

    private fun updateStatusText() {
        val filter = when(selectedDifficulty) {
            1 -> "лёгкие"
            2 -> "средние"
            3 -> "сложные"
            else -> "все"
        }
        val sort = when(currentSort) {
            1 -> "А → Я"
            2 -> "Я → А"
            3 -> "Сложность ↑"
            4 -> "Сложность ↓"
            else -> "по умолчанию"
        }
        binding.tvFilterStatus.text = "Фильтр: $filter • Сортировка: $sort"
    }

    private fun observeTheme() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                ThemeManager.currentTheme.collect { theme ->
                    ThemeHelper.applyBackground(binding.root, theme)
                    applyTheme(theme.isDark)
                }
            }
        }
    }

    private fun applyTheme(isDark: Boolean) {
        val primaryColor = ThemeHelper.getPrimaryTextColor(binding.root, isDark)
        val secondaryColor = ThemeHelper.getSecondaryTextColor(binding.root, isDark)

        binding.tvFilterStatus.setTextColor(secondaryColor)

        for (i in 0 until binding.containerTongueTwisters.childCount) {
            val itemView = binding.containerTongueTwisters.getChildAt(i)
            updateItemTheme(itemView, isDark, primaryColor, secondaryColor)
        }
    }

    private fun updateItemTheme(view: View, isDark: Boolean, primary: Int, secondary: Int) {
        val tvTitle = view.findViewById<TextView>(R.id.tvTitle)
        val tvContent = view.findViewById<TextView>(R.id.tvContent)
        val tvSounds = view.findViewById<TextView>(R.id.tvSounds)

        tvTitle?.setTextColor(primary)
        tvContent?.setTextColor(secondary)
        tvSounds?.setTextColor(secondary)
    }

    private fun loadData() {
        if (isLoading) return
        isLoading = true

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            cachedTongueTwisters = AppDatabase.getInstance(requireContext())
                .tongueTwisterDao()
                .getAllTongueTwisters()

            withContext(Dispatchers.Main) {
                isLoading = false
                hideLoading()
                applyFilterAndSort()
            }
        }
    }

    private fun applyFilterAndSort() {
        val rawList = cachedTongueTwisters ?: return

        updateStatusText()

        var filtered = if (selectedDifficulty == null) {
            rawList
        } else {
            rawList.filter { it.difficulty == selectedDifficulty }
        }

        filtered = when (currentSort) {
            1 -> filtered.sortedWith { o1, o2 -> collator.compare(o1.title, o2.title) }
            2 -> filtered.sortedWith { o1, o2 -> collator.compare(o2.title, o1.title) }
            3 -> filtered.sortedWith { o1, o2 ->
                val d = o1.difficulty.compareTo(o2.difficulty)
                if (d != 0) d else collator.compare(o1.title, o2.title)
            }
            4 -> filtered.sortedWith { o1, o2 ->
                val d = o2.difficulty.compareTo(o1.difficulty)
                if (d != 0) d else collator.compare(o1.title, o2.title)
            }
            else -> filtered
        }

        renderTongueTwisters(filtered)
    }

    private fun renderTongueTwisters(list: List<TongueTwister>) {
        binding.containerTongueTwisters.removeAllViews()
        val inflater = LayoutInflater.from(requireContext())

        if (list.isEmpty()) {
            val emptyTv = TextView(requireContext()).apply {
                text = "Ничего не найдено"
                setPadding(32, 32, 32, 32)
                val isDark = ThemeManager.currentTheme.value.isDark
                setTextColor(ThemeHelper.getPrimaryTextColor(this, isDark))
            }
            binding.containerTongueTwisters.addView(emptyTv)
            return
        }

        val theme = ThemeManager.currentTheme.value
        val primaryColor = ThemeHelper.getPrimaryTextColor(binding.root, theme.isDark)
        val secondaryColor = ThemeHelper.getSecondaryTextColor(binding.root, theme.isDark)

        for (item in list) {
            val itemView = inflater.inflate(R.layout.item_tongue_twister, binding.containerTongueTwisters, false)
            itemView.findViewById<TextView>(R.id.tvTitle).text = item.title
            itemView.findViewById<TextView>(R.id.tvContent).text = item.content
            itemView.findViewById<TextView>(R.id.tvSounds).text = "Звуки: ${item.sounds ?: ""}"

            updateItemTheme(itemView, theme.isDark, primaryColor, secondaryColor)

            val card = itemView as? MaterialCardView
            val strokeColor = when(item.difficulty) {
                1 -> Color.parseColor("#4CAF50")
                2 -> Color.parseColor("#FFC107")
                3 -> Color.parseColor("#F44336")
                else -> Color.parseColor("#CCCCCC")
            }
            card?.strokeColor = strokeColor
            card?.strokeWidth = 4

            val difficultyContainer = itemView.findViewById<LinearLayout>(R.id.difficultyContainer)
            difficultyContainer.removeAllViews()

            val iconCount = when(item.difficulty) {
                1 -> 1
                2 -> 2
                3 -> 3
                else -> 1
            }

            val iconColor = when(item.difficulty) {
                1 -> Color.parseColor("#4CAF50")
                2 -> Color.parseColor("#FFC107")
                3 -> Color.parseColor("#F44336")
                else -> Color.parseColor("#4CAF50")
            }

            for (i in 0 until iconCount) {
                val icon = ImageView(requireContext()).apply {
                    layoutParams = LinearLayout.LayoutParams(48, 48).apply {
                        marginEnd = 6
                    }
                    setImageResource(android.R.drawable.star_on)
                    setColorFilter(iconColor)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }
                difficultyContainer.addView(icon)
            }

            itemView.setOnClickListener {
                val intent = Intent(requireContext(), TongueTwisterActivity::class.java)
                intent.putExtra("tongueTwisterId", item.id)
                startActivity(intent)
            }
            binding.containerTongueTwisters.addView(itemView)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}