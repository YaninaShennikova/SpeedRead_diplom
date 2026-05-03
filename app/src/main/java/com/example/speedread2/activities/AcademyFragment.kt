package com.example.speedread2.activities

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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

    private var selectedDifficulty: Int? = null
    private var currentSort: Int = 0 // 0: default, 1: A-Z, 2: Z-A, 3: Diff Asc, 4: Diff Desc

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
        loadData()
        observeTheme()
    }

    private fun setupFilters() {
        binding.chipAll.setOnClickListener { selectDifficulty(null) }
        binding.chipEasy.setOnClickListener { selectDifficulty(1) }
        binding.chipMedium.setOnClickListener { selectDifficulty(2) }
        binding.chipHard.setOnClickListener { selectDifficulty(3) }

        updateChipsUi()
    }

    private fun setupSort() {
        binding.btnSort.setOnClickListener {
            showSortDialog()
        }
    }

    /**
     * Показывает диалог выбора сортировки посередине экрана
     */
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
                when (which) {
                    0 -> currentSort = 0
                    1 -> currentSort = 1
                    2 -> currentSort = 2
                    3 -> currentSort = 3
                    4 -> currentSort = 4
                }
                Log.d("AcademyFragment", "Sort changed to: $currentSort")
                loadData()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun selectDifficulty(difficulty: Int?) {
        selectedDifficulty = difficulty
        updateChipsUi()
        loadData()
    }

    private fun updateChipsUi() {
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

        val cardColor = if (isDark) Color.parseColor("#CC1E1E1E") else Color.parseColor("#CCFFFFFF")

        for (i in 0 until binding.containerTongueTwisters.childCount) {
            val itemView = binding.containerTongueTwisters.getChildAt(i)
            updateItemTheme(itemView, isDark, primaryColor, secondaryColor, cardColor)
        }
    }

    private fun updateItemTheme(view: View, isDark: Boolean, primary: Int, secondary: Int, cardColor: Int) {
        val tvTitle = view.findViewById<TextView>(R.id.tvTitle)
        val tvContent = view.findViewById<TextView>(R.id.tvContent)
        val tvSounds = view.findViewById<TextView>(R.id.tvSounds)
        val card = view as? MaterialCardView

        tvTitle?.setTextColor(primary)
        tvContent?.setTextColor(secondary)
        tvSounds?.setTextColor(secondary)
        card?.setCardBackgroundColor(cardColor)
        card?.strokeColor = if (isDark) Color.TRANSPARENT else ContextCompat.getColor(requireContext(), R.color.stroke_soft)
    }

    private fun loadData() {
        updateStatusText()
        val db = AppDatabase.getInstance(requireContext())
        viewLifecycleOwner.lifecycleScope.launch {
            val list = withContext(Dispatchers.IO) {
                val rawList = db.tongueTwisterDao().getAllTongueTwisters()

                // Фильтрация
                var filtered = if (selectedDifficulty == null) {
                    rawList
                } else {
                    rawList.filter { it.difficulty == selectedDifficulty }
                }

                // Сортировка в коде (надежно для кириллицы)
                if (currentSort != 0) {
                    val collator = Collator.getInstance(Locale("ru"))
                    collator.strength = Collator.PRIMARY

                    filtered = when(currentSort) {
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
                }
                filtered
            }
            renderTongueTwisters(list)
        }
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
        val cardColor = if (theme.isDark) Color.parseColor("#CC1E1E1E") else Color.parseColor("#CCFFFFFF")

        for (item in list) {
            val itemView = inflater.inflate(R.layout.item_tongue_twister, binding.containerTongueTwisters, false)
            itemView.findViewById<TextView>(R.id.tvTitle).text = item.title
            itemView.findViewById<TextView>(R.id.tvContent).text = item.content
            itemView.findViewById<TextView>(R.id.tvSounds).text = "Звуки: ${item.sounds ?: ""}"

            updateItemTheme(itemView, theme.isDark, primaryColor, secondaryColor, cardColor)

            val tvDiff = itemView.findViewById<TextView>(R.id.tvDifficulty)
            when(item.difficulty) {
                1 -> { tvDiff.text = "Легко"; tvDiff.setBackgroundResource(R.drawable.bg_chip_easy) }
                2 -> { tvDiff.text = "Средне"; tvDiff.setBackgroundResource(R.drawable.bg_chip_medium) }
                3 -> { tvDiff.text = "Сложно"; tvDiff.setBackgroundResource(R.drawable.bg_chip_hard) }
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