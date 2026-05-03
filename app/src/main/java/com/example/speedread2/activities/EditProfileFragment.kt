package com.example.speedread2.activities

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.speedread2.R
import com.example.speedread2.database.AppDatabase
import com.example.speedread2.databinding.FragmentEditProfileBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class EditProfileFragment : Fragment() {

    private var _binding: FragmentEditProfileBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentEditProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        loadCurrentUserData()
        setupUI()
        setupValidationWatchers()
        
        // Скрываем кнопку выхода, так как авторизация убрана
        binding.btnLogout.visibility = View.GONE
    }

    private fun loadCurrentUserData() {
        val prefs = requireContext().getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        val currentUserId = prefs.getInt("currentUserId", 1)
        val db = AppDatabase.getInstance(requireContext())

        viewLifecycleOwner.lifecycleScope.launch {
            val user = withContext(Dispatchers.IO) {
                db.userDao().getUserById(currentUserId)
            }

            user?.let {
                binding.etUsername.setText(it.username)
                
                // Используем ключ из БД для загрузки актуального ресурса
                val avatarRes = getAvatarResource(it.selectedAvatar)
                binding.ivAvatar.setImageResource(avatarRes)
            }
        }
    }

    private fun getAvatarResource(key: String?): Int {
        return when (key) {
            "devchonka_1" -> R.drawable.devchonka_1
            "smayl_s_usami" -> R.drawable.smayl_s_usami
            "tipo_kosmonavt" -> R.drawable.tipo_kosmonavt
            "stickman_face" -> R.drawable.stickman_face
            else -> R.drawable.stickman_face
        }
    }

    private fun setupUI() {
        binding.btnSave.setOnClickListener {
            if (performValidation()) {
                saveData()
            }
        }

        binding.btnChangeAvatar.setOnClickListener {
            Toast.makeText(requireContext(), "Выберите новую аватарку в магазине", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupValidationWatchers() {
        binding.etUsername.doAfterTextChanged { binding.tilUsername.error = null }
    }

    private fun performValidation(): Boolean {
        var isValid = true

        val username = binding.etUsername.text.toString().trim()

        if (username.length < 3) {
            binding.tilUsername.error = "Минимум 3 символа"
            isValid = false
        }

        return isValid
    }

    private fun saveData() {
        val prefs = requireContext().getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        val currentUserId = prefs.getInt("currentUserId", 1)
        val db = AppDatabase.getInstance(requireContext())
        
        val newUsername = binding.etUsername.text.toString().trim()

        binding.btnSave.isEnabled = false
        binding.btnSave.text = "Сохранение..."

        viewLifecycleOwner.lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                val user = db.userDao().getUserById(currentUserId)
                user?.let {
                    it.username = newUsername
                    db.userDao().updateUser(it)
                }
            }

            if (isAdded) {
                Toast.makeText(requireContext(), "Данные обновлены", Toast.LENGTH_SHORT).show()
                parentFragmentManager.popBackStack()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
