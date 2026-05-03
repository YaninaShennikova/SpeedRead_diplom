package com.example.speedread2.ui.shop

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.speedread2.R
import com.example.speedread2.databinding.ItemShopCardBinding

class ShopAdapter(
    private val onActionClick: (ShopItemUiModel) -> Unit
) : ListAdapter<ShopItemUiModel, ShopAdapter.ShopViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ShopViewHolder {
        val binding = ItemShopCardBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ShopViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ShopViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ShopViewHolder(private val binding: ItemShopCardBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: ShopItemUiModel) {
            binding.tvName.text = item.name
            binding.tvDescription.text = item.description
            
            val context = binding.root.context
            
            // Сбрасываем всё перед установкой, чтобы избежать глюков при переиспользовании View
            binding.ivPreview.setImageDrawable(null)
            binding.ivPreview.background = null
            binding.ivPreview.setPadding(0, 0, 0, 0)
            
            if (item.imageRes == 0) {
                // КЛАССИКА: Чисто белый фон
                binding.ivPreview.setBackgroundColor(Color.WHITE)
            } else {
                val isAvatar = item.resourceKey.contains("avatar") || item.resourceKey.contains("face")
                
                if (isAvatar) {
                    // АВАТАРЫ: используем FIT_CENTER вместо CENTER_INSIDE, чтобы они не были точками
                    binding.ivPreview.scaleType = ImageView.ScaleType.FIT_CENTER
                    // Уменьшаем паддинг с 24 до 12, чтобы иконка была крупнее
                    val padding = (12 * binding.root.resources.displayMetrics.density).toInt()
                    binding.ivPreview.setPadding(padding, padding, padding, padding)
                    binding.ivPreview.setImageResource(item.imageRes)
                    // Мягкий фон для аватара
                    binding.ivPreview.setBackgroundColor(ContextCompat.getColor(context, R.color.primary_soft))
                } else {
                    // ФОНЫ
                    binding.ivPreview.scaleType = ImageView.ScaleType.CENTER_CROP
                    binding.ivPreview.setImageResource(item.imageRes)
                }
            }
            
            // Настройка кнопок
            when (item.state) {
                ItemState.BUY -> {
                    binding.btnAction.text = "Купить ${item.price}"
                    binding.btnAction.isEnabled = true
                    binding.cardView.strokeWidth = 0
                }
                ItemState.SELECT -> {
                    binding.btnAction.text = "Выбрать"
                    binding.btnAction.isEnabled = true
                    binding.cardView.strokeWidth = 0
                }
                ItemState.SELECTED -> {
                    binding.btnAction.text = "Выбрано"
                    binding.btnAction.isEnabled = false
                    binding.cardView.strokeWidth = 4
                    binding.cardView.strokeColor = ContextCompat.getColor(context, R.color.primary)
                }
            }

            binding.btnAction.setOnClickListener { onActionClick(item) }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<ShopItemUiModel>() {
        override fun areItemsTheSame(oldItem: ShopItemUiModel, newItem: ShopItemUiModel): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: ShopItemUiModel, newItem: ShopItemUiModel): Boolean {
            return oldItem == newItem
        }
    }
}
