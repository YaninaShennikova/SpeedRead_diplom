package com.example.speedread2.activities;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.speedread2.R;
import com.example.speedread2.dao.TongueTwisterDao;
import com.example.speedread2.database.AppDatabase;
import com.example.speedread2.database.entities.TongueTwister;
import com.example.speedread2.speech.SpeechEngine;
import com.example.speedread2.reading.ReadingSessionController;
import com.example.speedread2.reading.KaraokeReadingView;
import com.example.speedread2.reading.ReadingUiState;
import com.example.speedread2.speech.VoskSpeechEngine;
import com.example.speedread2.utils.BackgroundHelper;

public class TongueTwisterActivity extends AppCompatActivity {

    private static final int PERMISSION_REQUEST_CODE = 100;

    private KaraokeReadingView karaokeView;
    private Button btnMicrophone;
    private Button btnFinish;
    private ImageButton btnBack;

    private ReadingSessionController controller;
    private TongueTwister currentTongueTwister;
    private boolean isReading = false;
    private boolean isFinished = false;
    private boolean isSpeaking = false;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tongue_twister);
        BackgroundHelper.applyBackground(this);

        int tongueTwisterId = getIntent().getIntExtra("tongueTwisterId", -1);

        AppDatabase db = AppDatabase.getInstance(this);
        TongueTwisterDao tongueTwisterDao = db.tongueTwisterDao();
        currentTongueTwister = tongueTwisterDao.getTongueTwisterById(tongueTwisterId);

        if (currentTongueTwister == null || currentTongueTwister.content == null) {
            Toast.makeText(this, "Скороговорка не найдена", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        karaokeView = findViewById(R.id.karaokeView);
        btnMicrophone = findViewById(R.id.btnMicrophone);
        btnFinish = findViewById(R.id.btnForceFinish);
        btnBack = findViewById(R.id.btnBack);

        btnBack.setOnClickListener(v -> finish());

        controller = new ReadingSessionController(new VoskSpeechEngine());
        controller.setTongueTwisterMode(true);
        controller.loadExerciseText(currentTongueTwister.content);

        SpeechEngine.Config config = new SpeechEngine.Config("ru-RU", 16000, "vosk-model-small-ru-0.22");
        controller.initialize(this, config);

        btnMicrophone.setOnClickListener(v -> {
            if (isFinished) return;
            if (!isReading) {
                startReading();
            } else {
                toggleMicrophone();
            }
        });

        btnFinish.setOnClickListener(v -> finishReading());
        btnFinish.setEnabled(true);

        startObserving();
    }

    private void startObserving() {
        handler.post(new Runnable() {
            @Override
            public void run() {
                if (controller != null && controller.getState().getValue() != null && !isFinished) {
                    ReadingUiState state = controller.getState().getValue();
                    updateUI(state);

                    // 🔥 ИСПРАВЛЕНО: используем поле speechDetected, а не метод
                    boolean isCurrentlySpeaking = state.getSpeechDetected();
                    if (isCurrentlySpeaking && !isSpeaking) {
                        isSpeaking = true;
                        controller.onSpeechStarted();
                    } else if (!isCurrentlySpeaking && isSpeaking) {
                        isSpeaking = false;
                        controller.onSpeechEnded();
                    }
                }
                handler.postDelayed(this, 200);
            }
        });
    }

    private void updateUI(ReadingUiState state) {
        karaokeView.updateState(state);

        if (state.isListening() && !isFinished) {
            btnMicrophone.setText("⏹ ОСТАНОВИТЬ");
            btnMicrophone.setBackgroundColor(0xFFE53935);
        } else if (isReading && !isFinished) {
            btnMicrophone.setText("▶ ПРОДОЛЖИТЬ");
            btnMicrophone.setBackgroundColor(0xFF4CAF50);
        } else if (!isFinished) {
            btnMicrophone.setText("🎤 НАЧАТЬ");
            btnMicrophone.setBackgroundColor(0xFF4CAF50);
        }

        if (state.getError() != null && !isFinished) {
            Toast.makeText(this, state.getError(), Toast.LENGTH_SHORT).show();
        }
    }

    private void startReading() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.RECORD_AUDIO},
                    PERMISSION_REQUEST_CODE);
            return;
        }
        isReading = true;
        isSpeaking = false;
        controller.start();
    }

    private void toggleMicrophone() {
        if (controller.getState().getValue().isListening()) {
            controller.stop();
        } else {
            controller.start();
        }
    }

    private void finishReading() {
        if (isFinished) return;

        // 🔥 Проверяем, что прочитано хотя бы 2 слова
        ReadingUiState state = controller.getState().getValue();
        int matchedWordsCount = state.getProgress() != null
                ? state.getProgress().getTotalMatchedWords()
                : 0;

        if (matchedWordsCount < 2) {
            Toast.makeText(this, "Прочитайте хотя бы 2 слова, чтобы завершить", Toast.LENGTH_LONG).show();
            return;
        }

        isFinished = true;
        controller.stop();

        int difficulty = currentTongueTwister != null ? currentTongueTwister.difficulty : 1;
        int rewardCoins;
        switch (difficulty) {
            case 1: rewardCoins = 3; break;
            case 2: rewardCoins = 6; break;
            case 3: rewardCoins = 10; break;
            default: rewardCoins = 3;
        }

        int xpGained = 20;

        Intent intent = new Intent(this, ReadingResultsActivity.class);
        intent.putExtra("textId", currentTongueTwister.id);
        intent.putExtra("literatureId", -1);
        intent.putExtra("readingSpeed", 0);
        intent.putExtra("rewardCoins", rewardCoins);
        intent.putExtra("xpGained", xpGained);
        intent.putExtra("isTongueTwister", true);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (controller != null) controller.release();
        handler.removeCallbacksAndMessages(null);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startReading();
            } else {
                Toast.makeText(this, "Микрофон нужен для чтения", Toast.LENGTH_SHORT).show();
            }
        }
    }
}