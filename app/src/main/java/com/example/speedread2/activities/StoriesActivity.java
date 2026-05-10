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

public class StoriesActivity extends AppCompatActivity {

    private AppDatabase database;
    private TextDao textDao;
    private CategoryDao categoryDao;
    private List<Text> stories;
    private boolean isDarkTheme = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_stories);

        isDarkTheme = ThemeManager.INSTANCE.getCurrentTheme().getValue().isDark();

        BackgroundHelper.applyBackground(this);

        database = AppDatabase.getInstance(this);
        textDao = database.textDao();
        categoryDao = database.categoryDao();

        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        loadStories();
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
        if (stories == null) return;

        int[] cardIds = {R.id.cardStory1, R.id.cardStory2, R.id.cardStory3};
        int[] titleIds = {R.id.textTitle1, R.id.textTitle2, R.id.textTitle3};
        int[] authorIds = {R.id.textAuthor1, R.id.textAuthor2, R.id.textAuthor3};

        int cardColor = isDarkTheme ? getColor(R.color.card_dark_bg) : getColor(R.color.white);

        for (int i = 0; i < stories.size() && i < cardIds.length; i++) {
            CardView card = findViewById(cardIds[i]);
            TextView title = findViewById(titleIds[i]);
            TextView author = findViewById(authorIds[i]);

            if (title != null) ThemeHelper.setTextColor(title, isDarkTheme);
            if (author != null) ThemeHelper.setTextColor(author, isDarkTheme);
            if (card != null) card.setCardBackgroundColor(cardColor);
        }
    }

    private void loadStories() {
        Category storiesCategory = categoryDao.getCategoryByName("Рассказы");
        if (storiesCategory != null) {
            stories = textDao.getTextsByCategory(storiesCategory.id);
            setupCards();
        }
    }

    private void setupCards() {
        if (stories == null) return;

        int[] cardIds = {R.id.cardStory1, R.id.cardStory2, R.id.cardStory3};
        int[] titleIds = {R.id.textTitle1, R.id.textTitle2, R.id.textTitle3};
        int[] authorIds = {R.id.textAuthor1, R.id.textAuthor2, R.id.textAuthor3};

        for (int i = 0; i < stories.size() && i < cardIds.length; i++) {
            final Text story = stories.get(i);
            CardView card = findViewById(cardIds[i]);
            TextView title = findViewById(titleIds[i]);
            TextView author = findViewById(authorIds[i]);

            if (title != null) title.setText(story.title);
            if (author != null) author.setText(story.author);

            if (card != null) {
                card.setOnClickListener(v -> {
                    Intent intent = new Intent(this, ReadingActivity.class);
                    intent.putExtra("textId", story.id);
                    intent.putExtra("textType", "story");
                    intent.putExtra("sourceCategory", "Рассказы");
                    startActivity(intent);
                });
            }
        }
        updateCardsColors();
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean newDarkTheme = ThemeManager.INSTANCE.getCurrentTheme().getValue().isDark();
        if (isDarkTheme != newDarkTheme) {
            isDarkTheme = newDarkTheme;
            applyThemeColors();
        }
        BackgroundHelper.applyBackground(this);
    }
}