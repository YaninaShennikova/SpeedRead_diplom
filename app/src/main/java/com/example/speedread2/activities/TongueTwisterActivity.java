package com.example.speedread2.activities;

import android.Manifest;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.speedread2.R;
import com.example.speedread2.dao.TongueTwisterDao;
import com.example.speedread2.dao.UserDao;
import com.example.speedread2.database.AppDatabase;
import com.example.speedread2.database.entities.TongueTwister;
import com.example.speedread2.reading.ReadingMode;
import com.example.speedread2.reading.ReadingSessionController;
import com.example.speedread2.reading.ReadingUiState;
import com.example.speedread2.speech.SherpaSpeechEngine;
import com.example.speedread2.speech.SpeechEngine;
import com.example.speedread2.utils.BackgroundHelper;

public class TongueTwisterActivity extends AppCompatActivity {

    private static final int PERMISSION_REQUEST_CODE = 100;

    private TongueTwisterDao tongueTwisterDao;
    private UserDao userDao;
    private TongueTwister currentTongueTwister;
    private String[] words;

    private TextView tvCurrentLine;
    private Button btnMicrophone;
    private ImageButton btnBack;

    private ReadingSessionController controller;
    private boolean isListening = false;
    private boolean isReadingStarted = false;
    private boolean isCompleted = false;
    private boolean isRewardGiven = false;

    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private Runnable statePollRunnable;

    private static final int COLOR_GREEN = Color.parseColor("#4CAF50");
    private static final int COLOR_YELLOW = Color.parseColor("#FFC107");
    private static final int COLOR_RED = Color.parseColor("#F44336");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tongue_twister);
        BackgroundHelper.applyBackground(this);

        AppDatabase database = AppDatabase.getInstance(this);
        tongueTwisterDao = database.tongueTwisterDao();
        userDao = database.userDao();

        int tongueTwisterId = getIntent().getIntExtra("tongueTwisterId", -1);
        if (tongueTwisterId == -1) {
            Toast.makeText(this, "Ошибка: скороговорка не найдена", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        currentTongueTwister = tongueTwisterDao.getTongueTwisterById(tongueTwisterId);
        if (currentTongueTwister == null || currentTongueTwister.content == null) {
            Toast.makeText(this, "Скороговорка не найдена", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        words = currentTongueTwister.content.split("\\s+");

        tvCurrentLine = findViewById(R.id.tvCurrentLine);
        btnMicrophone = findViewById(R.id.btnMicrophone);
        btnBack = findViewById(R.id.btnBack);

        tvCurrentLine.setText(currentTongueTwister.content);
        btnBack.setOnClickListener(v -> finish());

        controller = new ReadingSessionController(new SherpaSpeechEngine());
        controller.setMode(ReadingMode.TONGUE_TWISTER);
        controller.loadExerciseText(currentTongueTwister.content);
        controller.initialize(this, new SpeechEngine.Config("ru-RU", 16000, "sherpa/asr"));

        startStatePolling();

        btnMicrophone.setOnClickListener(v -> {
            if (!isReadingStarted) {
                startReading();
            } else {
                toggleMicrophone();
            }
        });
    }

    private void startStatePolling() {
        statePollRunnable = new Runnable() {
            @Override
            public void run() {
                if (controller != null) {
                    ReadingUiState state = controller.getState().getValue();
                    renderState(state);
                }
                uiHandler.postDelayed(this, 120);
            }
        };
        uiHandler.post(statePollRunnable);
    }

    private void renderState(ReadingUiState state) {
        if (state == null) return;

        isListening = state.isListening();
        highlightWordsByProgress(state.getCurrentWordIndex(), state.getHighlightedRange().getFirst(), state.getHighlightedRange().getLast());

        if (!isCompleted && state.getProgress() != null && state.getProgress().isCompleted()) {
            handleSuccessfulReading();
        }
    }

    private void highlightWordsByProgress(int currentWord, int rangeStart, int rangeEnd) {
        SpannableString spannable = new SpannableString(currentTongueTwister.content);
        int currentPos = 0;

        for (int i = 0; i < words.length; i++) {
            int color = COLOR_RED;
            if (i <= currentWord) color = COLOR_GREEN;
            if (i >= rangeStart && i <= rangeEnd) color = COLOR_YELLOW;

            int wordStart = currentTongueTwister.content.indexOf(words[i], currentPos);
            if (wordStart >= 0) {
                int wordEnd = wordStart + words[i].length();
                spannable.setSpan(new ForegroundColorSpan(color), wordStart, wordEnd, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                currentPos = wordEnd;
            }
        }

        tvCurrentLine.setText(spannable);
    }

    private void startReading() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, PERMISSION_REQUEST_CODE);
            return;
        }

        isReadingStarted = true;
        btnMicrophone.setText("Остановить");
        controller.start();
    }

    private void toggleMicrophone() {
        if (isListening) {
            controller.stop();
            btnMicrophone.setText("Продолжить чтение");
        } else {
            controller.start();
            btnMicrophone.setText("Остановить");
        }
    }

    private void handleSuccessfulReading() {
        if (isCompleted) return;

        isCompleted = true;
        isReadingStarted = false;
        controller.stop();
        btnMicrophone.setEnabled(false);
        btnMicrophone.setText("Прочитано");

        int rewardCoins = getRewardByDifficulty(currentTongueTwister.difficulty);
        if (!isRewardGiven) {
            SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);
            int currentUserId = prefs.getInt("currentUserId", -1);
            if (currentUserId != -1) {
                var user = userDao.getUserById(currentUserId);
                if (user != null) {
                    userDao.updateCoins(currentUserId, user.coins + rewardCoins);
                }
            }
            isRewardGiven = true;
        }

        Toast.makeText(this, "Скороговорка успешно прочитана! +" + rewardCoins + " монет", Toast.LENGTH_LONG).show();
    }

    private int getRewardByDifficulty(int difficulty) {
        switch (difficulty) {
            case 1:
                return 3;
            case 2:
                return 6;
            default:
                return 10;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startReading();
            } else {
                Toast.makeText(this, "Разрешение на микрофон необходимо для работы приложения", Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (controller != null) {
            controller.release();
        }
        if (statePollRunnable != null) {
            uiHandler.removeCallbacks(statePollRunnable);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (controller != null && isListening) {
            controller.stop();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (controller != null && isReadingStarted && !isCompleted && !isListening) {
            controller.start();
        }
    }
}
