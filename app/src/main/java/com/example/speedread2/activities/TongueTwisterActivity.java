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
import android.util.Log;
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
import com.example.speedread2.speech.SherpaSpeechEngine;
import com.example.speedread2.speech.SpeechEngine;
import com.example.speedread2.utils.BackgroundHelper;

import java.util.Locale;

public class TongueTwisterActivity extends AppCompatActivity {

    private static final int PERMISSION_REQUEST_CODE = 100;

    private TongueTwisterDao tongueTwisterDao;
    private UserDao userDao;
    private TongueTwister currentTongueTwister;
    private String[] words;

    private TextView tvCurrentLine;
    private Button btnMicrophone;
    private ImageButton btnBack;

    private SherpaSpeechEngine sherpaSpeechEngine;
    private boolean isModelReady = false;
    private boolean isListening = false;
    private boolean isReadingStarted = false;
    private boolean isCompleted = false;
    private boolean isRewardGiven = false;

    private final Handler speechHandler = new Handler(Looper.getMainLooper());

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
        resetTextColor();

        btnBack.setOnClickListener(v -> finish());
        initializeSherpa();

        btnMicrophone.setOnClickListener(v -> {
            if (!isReadingStarted) {
                startReading();
            } else {
                toggleMicrophone();
            }
        });
    }

    private void initializeSherpa() {
        try {
            if (sherpaSpeechEngine != null) {
                sherpaSpeechEngine.release();
            }
            sherpaSpeechEngine = new SherpaSpeechEngine();
            sherpaSpeechEngine.initialize(this, new SpeechEngine.Callback() {
                @Override
                public void onPartialText(String text) {
                    runOnUiThread(() -> highlightWordsInLine(text, false));
                }

                @Override
                public void onFinalText(String text) {
                    runOnUiThread(() -> {
                        int matchQuality = calculateMatchQuality(text, currentTongueTwister.content);
                        highlightWordsInLine(text, true);
                        if (matchQuality >= 70) {
                            handleSuccessfulReading();
                        } else if (isReadingStarted && !isCompleted) {
                            scheduleRestart(1000);
                        }
                    });
                }

                @Override
                public void onError(String error) {
                    Log.e("TongueTwisterActivity", "Sherpa error: " + error);
                    runOnUiThread(() -> {
                        if (!isModelReady) {
                            btnMicrophone.setEnabled(false);
                        } else {
                            highlightAllWordsRed();
                            scheduleRestart(1200);
                        }
                    });
                }
            }, new SpeechEngine.Config("ru-RU", 16000, "sherpa/asr"));

            isModelReady = sherpaSpeechEngine.isReady();
            btnMicrophone.setEnabled(isModelReady);
            if (!isModelReady) {
                Toast.makeText(this, "Sherpa модель не готова", Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Log.e("TongueTwisterActivity", "Ошибка инициализации Sherpa", e);
            Toast.makeText(this, "Ошибка инициализации Sherpa", Toast.LENGTH_SHORT).show();
            btnMicrophone.setEnabled(false);
            isModelReady = false;
        }
    }

    private void scheduleRestart(long delayMs) {
        speechHandler.postDelayed(() -> {
            if (isReadingStarted && !isCompleted) {
                startListening();
            }
        }, delayMs);
    }

    private int calculateMatchQuality(String recognized, String expected) {
        if (recognized == null || expected == null) return 0;

        recognized = recognized.replaceAll("[^\\p{L}\\p{N}\\s]", "").trim();
        expected = expected.replaceAll("[^\\p{L}\\p{N}\\s]", "").trim();

        if (expected.isEmpty()) return 0;
        if (recognized.equals(expected)) return 100;

        String[] recognizedWords = recognized.split("\\s+");
        String[] expectedWords = expected.split("\\s+");

        int matchedWords = 0;
        for (String expectedWord : expectedWords) {
            for (String recognizedWord : recognizedWords) {
                if (recognizedWord.equals(expectedWord)
                        || recognizedWord.contains(expectedWord)
                        || expectedWord.contains(recognizedWord)) {
                    matchedWords++;
                    break;
                }
            }
        }

        return expectedWords.length > 0 ? (matchedWords * 100) / expectedWords.length : 0;
    }

    private void highlightWordsInLine(String recognizedText, boolean isFinalResult) {
        if (tvCurrentLine == null || currentTongueTwister == null) return;

        String cleanRecognized = recognizedText
                .replaceAll("[^\\p{L}\\p{N}\\s]", "")
                .toLowerCase(new Locale("ru", "RU"))
                .trim();
        String[] recognizedWords = cleanRecognized.split("\\s+");

        SpannableString spannable = new SpannableString(currentTongueTwister.content);
        boolean[] usedRecognized = new boolean[recognizedWords.length];

        int currentPos = 0;
        for (int i = 0; i < words.length; i++) {
            String expectedWord = words[i].replaceAll("[^\\p{L}\\p{N}]", "").toLowerCase(new Locale("ru", "RU"));
            if (expectedWord.isEmpty()) continue;

            int wordColor = COLOR_RED;
            boolean wordMatched = false;

            for (int j = 0; j < recognizedWords.length; j++) {
                if (usedRecognized[j]) continue;

                String recognizedWord = recognizedWords[j];
                if (recognizedWord.isEmpty()) continue;

                if (recognizedWord.equals(expectedWord)) {
                    wordMatched = true;
                    wordColor = COLOR_GREEN;
                    usedRecognized[j] = true;
                    break;
                }

                if (recognizedWord.contains(expectedWord) || expectedWord.contains(recognizedWord)) {
                    int minLen = Math.min(recognizedWord.length(), expectedWord.length());
                    if (minLen >= 3) {
                        wordMatched = true;
                        wordColor = COLOR_GREEN;
                        usedRecognized[j] = true;
                        break;
                    }
                }

                if (expectedWord.length() >= 3 && recognizedWord.length() >= 3) {
                    String expStart = expectedWord.substring(0, Math.min(3, expectedWord.length()));
                    String recStart = recognizedWord.substring(0, Math.min(3, recognizedWord.length()));
                    if (expStart.equals(recStart) && Math.abs(expectedWord.length() - recognizedWord.length()) <= 2) {
                        wordMatched = true;
                        wordColor = COLOR_YELLOW;
                        usedRecognized[j] = true;
                        break;
                    }
                }
            }

            if (!wordMatched && !isFinalResult && i < recognizedWords.length && !recognizedWords[i].isEmpty()) {
                wordColor = COLOR_YELLOW;
            }

            int wordStart = currentTongueTwister.content.indexOf(words[i], currentPos);
            if (wordStart >= 0) {
                int wordEnd = wordStart + words[i].length();
                spannable.setSpan(new ForegroundColorSpan(wordColor), wordStart, wordEnd, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                currentPos = wordEnd;
            }
        }

        runOnUiThread(() -> tvCurrentLine.setText(spannable));
    }

    private void highlightAllWordsRed() {
        if (tvCurrentLine == null || currentTongueTwister == null) return;

        SpannableString spannable = new SpannableString(currentTongueTwister.content);
        int currentPos = 0;

        for (String word : words) {
            int wordStart = currentTongueTwister.content.indexOf(word, currentPos);
            if (wordStart >= 0) {
                int wordEnd = wordStart + word.length();
                spannable.setSpan(new ForegroundColorSpan(COLOR_RED), wordStart, wordEnd, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                currentPos = wordEnd;
            }
        }

        runOnUiThread(() -> tvCurrentLine.setText(spannable));
    }

    private void resetTextColor() {
        if (tvCurrentLine != null) {
            tvCurrentLine.setTextColor(Color.parseColor("#000000"));
        }
    }

    private void startReading() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, PERMISSION_REQUEST_CODE);
            return;
        }
        if (!isModelReady || sherpaSpeechEngine == null) {
            Toast.makeText(this, "Sherpa модель еще инициализируется", Toast.LENGTH_SHORT).show();
            initializeSherpa();
            return;
        }

        isReadingStarted = true;
        btnMicrophone.setText("Остановить");
        resetTextColor();
        startListening();
    }

    private void startListening() {
        if (sherpaSpeechEngine == null || !isReadingStarted || isCompleted) return;
        try {
            isListening = true;
            sherpaSpeechEngine.startListening();
        } catch (Exception e) {
            Log.e("TongueTwisterActivity", "Ошибка при запуске прослушивания", e);
            Toast.makeText(this, "Ошибка запуска микрофона", Toast.LENGTH_SHORT).show();
        }
    }

    private void toggleMicrophone() {
        if (isListening) {
            stopListening();
            btnMicrophone.setText("Продолжить чтение");
        } else {
            startListening();
            btnMicrophone.setText("Остановить");
        }
    }

    private void stopListening() {
        if (sherpaSpeechEngine != null && isListening) {
            try {
                sherpaSpeechEngine.stopListening();
            } catch (Exception e) {
                Log.e("TongueTwisterActivity", "Ошибка при остановке прослушивания", e);
            }
        }
        isListening = false;
    }

    private void handleSuccessfulReading() {
        if (isCompleted) return;

        isCompleted = true;
        isReadingStarted = false;
        stopListening();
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
        if (sherpaSpeechEngine != null) {
            sherpaSpeechEngine.release();
            sherpaSpeechEngine = null;
        }
        speechHandler.removeCallbacksAndMessages(null);
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopListening();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isReadingStarted && !isListening && !isCompleted) {
            startListening();
        }
    }
}
