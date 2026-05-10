package com.example.speedread2.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.speedread2.R
import com.example.speedread2.database.entities.Achievement

class AchievementAdapter(
    private val achievements: List<Achievement>,
    private val unlockedIds: Set<Int>
) : RecyclerView.Adapter<AchievementAdapter.AchievementViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AchievementViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_achievement, parent, false)
        return AchievementViewHolder(view)
    }

    override fun onBindViewHolder(holder: AchievementViewHolder, position: Int) {
        holder.bind(achievements[position], unlockedIds)
    }

    override fun getItemCount(): Int = achievements.size

    class AchievementViewHolder(itemView: android.view.View) : RecyclerView.ViewHolder(itemView) {
        private val tvIcon: TextView = itemView.findViewById(R.id.tvIcon)
        private val tvTitle: TextView = itemView.findViewById(R.id.tvTitle)
        private val tvDescription: TextView = itemView.findViewById(R.id.tvDescription)
        private val tvReward: TextView = itemView.findViewById(R.id.tvReward)
        private val tvStatus: TextView = itemView.findViewById(R.id.tvStatus)

        fun bind(achievement: Achievement, unlockedIds: Set<Int>) {
            val isUnlocked = unlockedIds.contains(achievement.id)

            val icon = when (achievement.iconKey) {
                "bookworm" -> "📚"
                "attentive" -> "👁️"
                "master" -> "🏆"
                "curious" -> "🔍"
                "novice" -> "⭐"
                else -> "🏆"
            }
            tvIcon.text = icon
            tvTitle.text = achievement.title
            tvDescription.text = achievement.description
            tvReward.text = "+${achievement.rewardCoins} монет"

            if (isUnlocked) {
                tvStatus.text = "✓"
                tvStatus.setTextColor(ContextCompat.getColor(itemView.context, R.color.accent_success))
                itemView.alpha = 1f
            } else {
                tvStatus.text = "🔒"
                tvStatus.setTextColor(ContextCompat.getColor(itemView.context, R.color.text_tertiary))
                itemView.alpha = 0.6f
            }
        }
    }
}