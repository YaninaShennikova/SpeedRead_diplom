package com.example.speedread2.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import com.example.speedread2.R;
import com.example.speedread2.utils.BackgroundHelper;
import com.example.speedread2.database.AppDatabase;
import com.example.speedread2.dao.CategoryDao;
import com.example.speedread2.dao.TextDao;
import com.example.speedread2.database.entities.Category;
import com.example.speedread2.database.entities.Text;
import com.example.speedread2.ui.theme.ThemeManager;
import com.example.speedread2.utils.ThemeHelper;

import java.util.List;

public class LongPoemsActivity extends AppCompatActivity {

    private AppDatabase database;
    private TextDao textDao;
    private CategoryDao categoryDao;
    private List<Text> longPoems;
    private boolean isDarkTheme = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_long_poems);

        // Получаем текущую тему
        isDarkTheme = ThemeManager.INSTANCE.getCurrentTheme().getValue().isDark();

        BackgroundHelper.applyBackground(this);

        database = AppDatabase.getInstance(this);
        textDao = database.textDao();
        categoryDao = database.categoryDao();

        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        loadLongPoems();
        applyThemeColors();
    }

    private void applyThemeColors() {
        TextView titleHeader = findViewById(R.id.tvTitleHeader);
        if (titleHeader != null) {
            ThemeHelper.setTextColor(titleHeader, isDarkTheme);
        }
        updateCardsColors();
    }

    private void updateCardsColors() {
        if (longPoems == null) return;

        int[] cardIds = {R.id.cardPoem1, R.id.cardPoem2, R.id.cardPoem3, R.id.cardPoem4};
        int[] titleIds = {R.id.textTitle1, R.id.textTitle2, R.id.textTitle3, R.id.textTitle4};
        int[] authorIds = {R.id.textAuthor1, R.id.textAuthor2, R.id.textAuthor3, R.id.textAuthor4};

        int cardColor = isDarkTheme ? getColor(R.color.card_dark_bg) : getColor(R.color.white);

        for (int i = 0; i < longPoems.size() && i < cardIds.length; i++) {
            CardView card = findViewById(cardIds[i]);
            TextView title = findViewById(titleIds[i]);
            TextView author = findViewById(authorIds[i]);

            if (title != null) ThemeHelper.setTextColor(title, isDarkTheme);
            if (author != null) ThemeHelper.setTextColor(author, isDarkTheme);
            if (card != null) card.setCardBackgroundColor(cardColor);
        }
    }

    private void loadLongPoems() {
        Category category = categoryDao.getCategoryByName("Стихи: больше слов");
        if (category != null) {
            longPoems = textDao.getTextsByCategory(category.id);
            setupCards();
        }
    }

    private void setupCards() {
        if (longPoems == null) return;

        int[] cardIds = {R.id.cardPoem1, R.id.cardPoem2, R.id.cardPoem3, R.id.cardPoem4};
        int[] titleIds = {R.id.textTitle1, R.id.textTitle2, R.id.textTitle3, R.id.textTitle4};
        int[] authorIds = {R.id.textAuthor1, R.id.textAuthor2, R.id.textAuthor3, R.id.textAuthor4};

        for (int i = 0; i < longPoems.size() && i < cardIds.length; i++) {
            final Text poem = longPoems.get(i);
            CardView card = findViewById(cardIds[i]);
            TextView title = findViewById(titleIds[i]);
            TextView author = findViewById(authorIds[i]);

            if (title != null) title.setText(poem.title);
            if (author != null) author.setText(poem.author);

            if (card != null) {
                card.setOnClickListener(v -> {
                    Intent intent = new Intent(this, ReadingActivity.class);
                    intent.putExtra("textId", poem.id);
                    intent.putExtra("textType", "poem");
                    intent.putExtra("sourceCategory", "Стихи: больше слов");
                    startActivity(intent);
                });
            }
        }
        updateCardsColors();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Проверяем, не изменилась ли тема
        boolean newDarkTheme = ThemeManager.INSTANCE.getCurrentTheme().getValue().isDark();
        if (isDarkTheme != newDarkTheme) {
            isDarkTheme = newDarkTheme;
            applyThemeColors();
        }
        BackgroundHelper.applyBackground(this);
    }
}