package com.example.speedread2.activities;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.speedread2.R;
import com.example.speedread2.database.AppDatabase;
import com.example.speedread2.dao.UserDao;
import com.example.speedread2.database.entities.User;
import com.example.speedread2.utils.BackgroundHelper;
import com.google.android.material.textfield.TextInputEditText;

public class ProfileActivity extends AppCompatActivity {

    private TextView tvUsername, tvUserLevel;
    private TextView tvBestSpeed, tvBestClarity, tvBestUnderstanding;
    private TextInputEditText etUsernameEdit;
    private ImageButton btnShop, btnBack;
    private ImageButton btnEditUsername, btnSaveUsername, btnCancelUsername;
    private ImageView ivUserAvatar;
    private Button btnLogout;
    private String originalUsername;

    // База данных
    private AppDatabase database;
    private UserDao userDao;
    private int currentUserId;
    private User currentUser;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        // Применяем фон
        BackgroundHelper.applyBackground(this);

        // Инициализация базы данных
        database = AppDatabase.getInstance(this);
        userDao = database.userDao();

        // Получаем ID текущего пользователя
        SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);
        currentUserId = prefs.getInt("currentUserId", -1);

        initViews();
        setupClickListeners();
        loadUserData();
    }

    private void initViews() {
        tvUsername = findViewById(R.id.tvUsername);
        tvUserLevel = findViewById(R.id.tvUserLevel);

        tvBestClarity = findViewById(R.id.tvBestClarity);
        tvBestSpeed = findViewById(R.id.tvBestSpeed);
        tvBestUnderstanding = findViewById(R.id.tvBestUnderstanding);

        etUsernameEdit = findViewById(R.id.etUsernameEdit);

        btnShop = findViewById(R.id.btnShop);
        btnBack = findViewById(R.id.btnBack);
        btnLogout = findViewById(R.id.btnLogout);

        // Скрываем кнопку выхода
        if (btnLogout != null) {
            btnLogout.setVisibility(View.GONE);
        }

        btnEditUsername = findViewById(R.id.btnEditUsername);
        btnSaveUsername = findViewById(R.id.btnSaveUsername);
        btnCancelUsername = findViewById(R.id.btnCancelUsername);

        ivUserAvatar = findViewById(R.id.ivUserAvatar);
    }

    private void setupClickListeners() {
        btnBack.setOnClickListener(v -> finish());
        btnShop.setOnClickListener(v -> {
            Intent intent = new Intent(this, ShopActivity.class);
            startActivity(intent);
        });

        btnEditUsername.setOnClickListener(v -> startEditingUsername());
        btnSaveUsername.setOnClickListener(v -> saveUsername());
        btnCancelUsername.setOnClickListener(v -> cancelEditingUsername());
    }

    private void loadUserData() {
        if (currentUserId == -1) return;

        currentUser = userDao.getUserById(currentUserId);

        if (currentUser != null) {
            tvUsername.setText(currentUser.username);
            tvUserLevel.setText("Уровень читателя • " + currentUser.level);

            // Загрузка аватара
            if ("Кот".equals(currentUser.getSelectedAvatar())) {
                ivUserAvatar.setImageResource(R.drawable.ic_profile_avatar);
            } else {
                ivUserAvatar.setImageResource(R.drawable.stickman_face);
            }

            // Загрузка статистики
            var stats = database.userStatsDao().getUserStats(currentUserId);
            if (stats != null) {
                tvBestSpeed.setText(String.valueOf(stats.readingSpeed));
                tvBestClarity.setText(stats.clarity + "%");
                tvBestUnderstanding.setText(stats.expression + "%");
            }
        }
    }

    private void startEditingUsername() {
        originalUsername = tvUsername.getText().toString();
        tvUsername.setVisibility(View.GONE);
        etUsernameEdit.setVisibility(View.VISIBLE);
        etUsernameEdit.setText(originalUsername);
        btnEditUsername.setVisibility(View.GONE);
        btnSaveUsername.setVisibility(View.VISIBLE);
        btnCancelUsername.setVisibility(View.VISIBLE);
    }

    private void saveUsername() {
        String newUsername = etUsernameEdit.getText().toString().trim();
        if (TextUtils.isEmpty(newUsername)) {
            Toast.makeText(this, "Имя не может быть пустым", Toast.LENGTH_SHORT).show();
            return;
        }
        if (currentUser != null) {
            currentUser.username = newUsername;
            userDao.updateUser(currentUser);
            tvUsername.setText(newUsername);
            cancelEditingUsername();
            Toast.makeText(this, "Имя обновлено", Toast.LENGTH_SHORT).show();
        }
    }

    private void cancelEditingUsername() {
        tvUsername.setVisibility(View.VISIBLE);
        etUsernameEdit.setVisibility(View.GONE);
        btnEditUsername.setVisibility(View.VISIBLE);
        btnSaveUsername.setVisibility(View.GONE);
        btnCancelUsername.setVisibility(View.GONE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        BackgroundHelper.applyBackground(this);
        loadUserData();
    }
}