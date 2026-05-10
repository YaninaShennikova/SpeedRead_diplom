package com.example.speedread2.ui.shop

import android.graphics.Rect
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.speedread2.R
import com.example.speedread2.data.SettingsManager
import com.example.speedread2.database.AppDatabase
import com.example.speedread2.databinding.DialogShopConfirmBinding
import com.example.speedread2.databinding.FragmentShopBinding
import com.example.speedread2.repository.ShopRepository
import com.example.speedread2.ui.theme.ThemeManager
import com.example.speedread2.utils.ThemeHelper
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.launch

class ShopFragment : Fragment() {

    private var _binding: FragmentShopBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: ShopViewModel
    private lateinit var adapter: ShopAdapter
    private lateinit var settingsManager: SettingsManager
    private lateinit var db: AppDatabase

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentShopBinding.inflate(inflater, container, false)
        settingsManager = SettingsManager(requireContext())
        db = AppDatabase.getInstance(requireContext())
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val repository = ShopRepository(db, settingsManager)

        val prefs = requireContext().getSharedPreferences("UserPrefs", android.content.Context.MODE_PRIVATE)
        val userId = prefs.getInt("currentUserId", 1)

        viewModel = ViewModelProvider(this, object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return ShopViewModel(repository, settingsManager, userId) as T
            }
        })[ShopViewModel::class.java]

        setupRecyclerView()
        setupTabs()
        observeState()
        observeTheme()
    }

    private fun setupRecyclerView() {
        adapter = ShopAdapter { item ->
            if (item.state == ItemState.BUY) {
                showConfirmPurchaseDialog(item)
            } else if (item.state == ItemState.SELECT) {
                viewModel.onAction(item)
            }
        }
        binding.rvShopItems.apply {
            layoutManager = GridLayoutManager(context, 2)
            adapter = this@ShopFragment.adapter
            addItemDecoration(ShopItemDecoration())
        }
    }

    // 🔥 КРАСИВЫЙ ДИАЛОГ ПОДТВЕРЖДЕНИЯ ПОКУПКИ
    private fun showConfirmPurchaseDialog(item: ShopItemUiModel) {
        val dialogBinding = DialogShopConfirmBinding.inflate(LayoutInflater.from(requireContext()))

        dialogBinding.tvItemName.text = item.name
        dialogBinding.tvPrice.text = "💰 Стоимость: ${item.price} монет"

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogBinding.root)
            .setCancelable(true)
            .create()

        dialogBinding.btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        dialogBinding.btnBuy.setOnClickListener {
            dialog.dismiss()
            viewModel.onAction(item)
        }

        dialog.show()
    }

    inner class ShopItemDecoration : RecyclerView.ItemDecoration() {
        override fun getItemOffsets(
            outRect: Rect,
            view: View,
            parent: RecyclerView,
            state: RecyclerView.State
        ) {
            outRect.left = 10
            outRect.right = 10
            outRect.bottom = 16
            outRect.top = 8
        }
    }

    private fun setupTabs() {
        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                when (tab?.position) {
                    0 -> viewModel.setTab(ShopTab.AVATARS)
                    1 -> viewModel.setTab(ShopTab.THEMES)
                }
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        binding.tvBalance.text = state.coins.toString()
                        adapter.submitList(state.items)
                        binding.progressBar.visibility = if (state.isLoading) View.VISIBLE else View.GONE
                    }
                }

                launch {
                    viewModel.error.collect { message ->
                        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
                    }
                }

                launch {
                    viewModel.purchaseSuccess.collect {
                        Toast.makeText(context, "Покупка успешна! 🎉", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun observeTheme() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                ThemeManager.currentTheme.collect { theme ->
                    val primaryColor = ThemeHelper.getPrimaryTextColor(binding.root, theme.isDark)

                    binding.tvShopTitle.setTextColor(primaryColor)
                    binding.tvBalance.setTextColor(primaryColor)

                    binding.tabLayout.setTabTextColors(
                        primaryColor,
                        ContextCompat.getColor(requireContext(), R.color.primary)
                    )
                    binding.tabLayout.setSelectedTabIndicatorColor(
                        ContextCompat.getColor(requireContext(), R.color.primary)
                    )
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}