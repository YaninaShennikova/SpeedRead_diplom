package com.example.speedread2.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.speedread2.R
import com.example.speedread2.databinding.ItemAchievementBinding
import com.example.speedread2.database.entities.Achievement

class AchievementAdapter(
    private val achievements: List<Achievement>,
    private val unlockedIds: Set<Int>
) : RecyclerView.Adapter<AchievementAdapter.ViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemAchievementBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(achievements[position], unlockedIds.contains(achievements[position].id))
    }

    override fun getItemCount() = achievements.size

    class ViewHolder(private val binding: ItemAchievementBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(achievement: Achievement, isUnlocked: Boolean) {
            binding.tvAchievementTitle.text = achievement.title
            binding.tvAchievementDesc.text = achievement.description

            val iconRes = when (achievement.iconKey) {
                "level_2" -> R.drawable.ic_achievement_level_2
                "level_5" -> R.drawable.ic_achievement_level_5
                "level_10" -> R.drawable.ic_achievement_level_10
                "speed_demon" -> R.drawable.ic_achievement_speed_demon
                "bookworm" -> R.drawable.ic_achievement_bookworm
                "attentive" -> R.drawable.ic_achievement_attentive
                else -> R.drawable.ic_achievement_default
            }

            if (isUnlocked) {
                binding.ivAchievementIcon.setImageResource(iconRes)
                binding.ivLockOverlay.visibility = android.view.View.GONE
                binding.tvReward.text = "+${achievement.rewardCoins} 🪙"
                binding.cardAchievement.alpha = 1.0f
            } else {
                binding.ivAchievementIcon.setImageResource(iconRes)
                binding.ivLockOverlay.visibility = android.view.View.VISIBLE
                binding.tvReward.text = "🔒 Не разблокировано"
                binding.cardAchievement.alpha = 0.6f
            }
        }
    }
}