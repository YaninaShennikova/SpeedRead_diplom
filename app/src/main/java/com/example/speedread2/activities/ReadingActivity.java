package com.example.speedread2.activities;

import android.Manifest;
import android.animation.AnimatorSet;
import android.animation.Keyframe;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.speedread2.R;
import com.example.speedread2.dao.QuestionDao;
import com.example.speedread2.dao.TextDao;
import com.example.speedread2.database.AppDatabase;
import com.example.speedread2.database.entities.Question;
import com.example.speedread2.database.entities.Text;
import com.example.speedread2.reading.ReadingMode;
import com.example.speedread2.reading.ReadingSessionController;
import com.example.speedread2.reading.ReadingUiState;
import com.example.speedread2.speech.SherpaSpeechEngine;
import com.example.speedread2.speech.SpeechEngine;
import com.example.speedread2.utils.BackgroundHelper;

import java.util.ArrayList;
import java.util.List;

public class ReadingActivity extends AppCompatActivity {

    private static final int PERMISSION_REQUEST_CODE = 100;

    private TextDao textDao;
    private QuestionDao questionDao;
    private Text currentText;

    private String[] lines;
    private String[][] lineWords;
    private int[] lineTokenStarts;

    private int currentLineIndex = 0;

    private TextView tvCurrentLine;
    private ImageView ivCharacter;
    private Button btnMicrophone;
    private ImageButton btnBack;

    private ReadingSessionController controller;
    private boolean isReadingStarted = false;
    private boolean isListening = false;

    private AnimatorSet characterAnimator;
    private View characterTrack;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private Runnable statePollRunnable;

    private long readingStartTime = 0;

    private static final int COLOR_GREEN = Color.parseColor("#4CAF50");
    private static final int COLOR_YELLOW = Color.parseColor("#FFC107");
    private static final int COLOR_RED = Color.parseColor("#F44336");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reading);
        BackgroundHelper.applyBackground(this);

        AppDatabase database = AppDatabase.getInstance(this);
        textDao = database.textDao();
        questionDao = database.questionDao();

        int textId = getIntent().getIntExtra("textId", -1);
        if (textId == -1) {
            Toast.makeText(this, "Ошибка: текст не найден", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        currentText = textDao.getTextById(textId);
        if (currentText == null) {
            Toast.makeText(this, "Текст не найден", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        String textToSplit = (currentText.content != null && !currentText.content.isEmpty())
                ? currentText.content
                : (currentText.lines != null ? currentText.lines : "");

        if (textToSplit.isEmpty()) {
            Toast.makeText(this, "Текст пуст", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        lines = splitTextIntoLines(textToSplit);
        lineWords = new String[lines.length][];
        lineTokenStarts = new int[lines.length];

        int tokenCounter = 0;
        for (int i = 0; i < lines.length; i++) {
            lineWords[i] = lines[i].split("\\s+");
            lineTokenStarts[i] = tokenCounter;
            tokenCounter += lineWords[i].length;
        }

        tvCurrentLine = findViewById(R.id.tvCurrentLine);
        characterTrack = findViewById(R.id.characterTrack);
        ivCharacter = findViewById(R.id.ivCharacter);
        btnMicrophone = findViewById(R.id.btnMicrophone);
        btnBack = findViewById(R.id.btnBack);

        if (lines.length > 0) {
            tvCurrentLine.setText(lines[0]);
        }

        btnBack.setOnClickListener(v -> finish());
        btnMicrophone.setOnClickListener(v -> {
            if (!isReadingStarted) {
                startReading();
            } else {
                toggleMicrophone();
            }
        });

        initializeController(textToSplit);
        startStatePolling();
    }

    private String[] splitTextIntoLines(String text) {
        if (text == null || text.trim().isEmpty()) return new String[0];
        String[] paragraphs = text.split("\\n");
        ArrayList<String> out = new ArrayList<>();
        for (String paragraph : paragraphs) {
            if (paragraph.trim().isEmpty()) continue;
            String[] sentences = paragraph.split("(?<=[.!?])\\s+");
            for (String sentence : sentences) {
                sentence = sentence.trim();
                if (sentence.isEmpty()) continue;
                if (sentence.length() > 80) {
                    String[] phrases = sentence.split("(?<=[,;])\\s+");
                    for (String phrase : phrases) {
                        phrase = phrase.trim();
                        if (!phrase.isEmpty()) out.add(phrase);
                    }
                } else {
                    out.add(sentence);
                }
            }
        }
        return out.toArray(new String[0]);
    }

    private void initializeController(String fullText) {
        controller = new ReadingSessionController(new SherpaSpeechEngine());
        controller.setMode(ReadingMode.STORY);
        controller.loadExerciseText(fullText);
        controller.initialize(this, new SpeechEngine.Config("ru-RU", 16000, "sherpa/asr"));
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
        if (state == null || state.getProgress() == null || lines.length == 0) return;

        int globalWordIndex = state.getCurrentWordIndex();
        int lineIndex = lineIndexForToken(globalWordIndex);
        if (lineIndex != currentLineIndex) {
            currentLineIndex = lineIndex;
            tvCurrentLine.setText(lines[currentLineIndex]);
        }

        highlightLineFromState(lineIndex, state.getHighlightedRange().getFirst(), state.getHighlightedRange().getLast(), globalWordIndex);

        boolean completed = state.getProgress().isCompleted();
        isListening = state.isListening();
        if (completed && isReadingStarted) {
            isReadingStarted = false;
            stopCharacterAnimation();
            showReadingResults(globalWordIndex, state.getConfidence());
        }
    }

    private int lineIndexForToken(int tokenIndex) {
        for (int i = lineTokenStarts.length - 1; i >= 0; i--) {
            if (tokenIndex >= lineTokenStarts[i]) return i;
        }
        return 0;
    }

    private void highlightLineFromState(int lineIndex, int rangeStart, int rangeEnd, int globalWordIndex) {
        if (lineIndex < 0 || lineIndex >= lines.length) return;
        SpannableString spannable = new SpannableString(lines[lineIndex]);
        String[] words = lineWords[lineIndex];
        int lineStartToken = lineTokenStarts[lineIndex];
        int currentPos = 0;

        for (int i = 0; i < words.length; i++) {
            int token = lineStartToken + i;
            int color = COLOR_RED;
            if (token <= globalWordIndex) color = COLOR_GREEN;
            if (token >= rangeStart && token <= rangeEnd) color = COLOR_YELLOW;

            int wordStart = lines[lineIndex].indexOf(words[i], currentPos);
            if (wordStart >= 0) {
                int wordEnd = wordStart + words[i].length();
                spannable.setSpan(new ForegroundColorSpan(color), wordStart, wordEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                currentPos = wordEnd;
            }
        }
        tvCurrentLine.setText(spannable);
    }

    private void startReading() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.RECORD_AUDIO},
                    PERMISSION_REQUEST_CODE);
            return;
        }

        isReadingStarted = true;
        readingStartTime = System.currentTimeMillis();
        btnMicrophone.setText("Остановить");
        startCharacterAnimation();
        controller.start();
    }

    private void toggleMicrophone() {
        if (isListening) {
            controller.stop();
            stopCharacterAnimation();
            btnMicrophone.setText("Продолжить");
        } else {
            controller.start();
            btnMicrophone.setText("Остановить");
            startCharacterAnimation();
        }
    }

    private void showReadingResults(int currentWordIndex, float confidence) {
        long readingTime = (System.currentTimeMillis() - readingStartTime) / 1000;
        int totalWords = 0;
        for (String[] lw : lineWords) totalWords += lw.length;
        int readingSpeed = readingTime > 0 ? (int) ((totalWords * 60L) / readingTime) : 0;
        int clarity = Math.max(0, Math.min(100, (int) (confidence * 100)));

        List<Question> questions = questionDao.getQuestionsByTextId(currentText.id);

        Intent intent = new Intent(this, ReadingResultsActivity.class);
        intent.putExtra("textId", currentText.id);
        intent.putExtra("readingSpeed", readingSpeed);
        intent.putExtra("clarity", clarity);
        intent.putExtra("totalWords", totalWords);
        intent.putExtra("correctWords", Math.max(0, Math.min(totalWords, currentWordIndex + 1)));
        intent.putExtra("unclearWords", 0);
        intent.putExtra("incorrectWords", Math.max(0, totalWords - (currentWordIndex + 1)));
        startActivity(intent);
        finish();
    }

    private void startCharacterAnimation() {
        if (ivCharacter == null || characterTrack == null || characterAnimator != null) return;

        ivCharacter.setVisibility(View.VISIBLE);
        characterTrack.post(() -> {
            if (characterAnimator != null) return;

            float maxX = Math.max(120f, characterTrack.getWidth() - ivCharacter.getWidth() - 24f);
            float laneCenter = Math.max(0f, (characterTrack.getHeight() - ivCharacter.getHeight()) / 2f);
            float laneTop = Math.max(0f, laneCenter - 55f);
            ObjectAnimator moveX = ObjectAnimator.ofFloat(ivCharacter, "translationX", 0f, maxX);
            moveX.setDuration(4200);
            moveX.setRepeatCount(ValueAnimator.INFINITE);
            moveX.setRepeatMode(ValueAnimator.RESTART);
            moveX.setInterpolator(new LinearInterpolator());

            PropertyValuesHolder pvhY = PropertyValuesHolder.ofKeyframe(
                    "translationY",
                    Keyframe.ofFloat(0f, laneCenter),
                    Keyframe.ofFloat(0.18f, laneTop),
                    Keyframe.ofFloat(0.36f, laneTop),
                    Keyframe.ofFloat(0.52f, laneCenter),
                    Keyframe.ofFloat(0.70f, laneTop),
                    Keyframe.ofFloat(0.88f, laneCenter),
                    Keyframe.ofFloat(1f, laneCenter)
            );
            ObjectAnimator moveY = ObjectAnimator.ofPropertyValuesHolder(ivCharacter, pvhY);
            moveY.setDuration(4200);
            moveY.setRepeatCount(ValueAnimator.INFINITE);
            moveY.setRepeatMode(ValueAnimator.RESTART);
            moveY.setInterpolator(new LinearInterpolator());

            characterAnimator = new AnimatorSet();
            characterAnimator.playTogether(moveX, moveY);
            characterAnimator.start();
        });
    }

    private void stopCharacterAnimation() {
        if (characterAnimator != null) {
            characterAnimator.cancel();
            characterAnimator = null;
        }
        if (ivCharacter != null) {
            ivCharacter.setTranslationX(0f);
            ivCharacter.setTranslationY(0f);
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
        stopCharacterAnimation();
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
        if (controller != null && isReadingStarted && !isListening) {
            controller.start();
        }
    }
}
