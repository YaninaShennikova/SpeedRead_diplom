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

import java.util.List;

public class StoriesActivity extends AppCompatActivity {

    private AppDatabase database;
    private TextDao textDao;
    private CategoryDao categoryDao;
    private List<Text> stories;
    private int currentStoryIndex = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_stories);

        BackgroundHelper.applyBackground(this);

        database = AppDatabase.getInstance(this);
        textDao = database.textDao();
        categoryDao = database.categoryDao();

        ImageButton btnBack = findViewById(R.id.btnBack);
        CardView cardStory1 = findViewById(R.id.cardStory1);

        btnBack.setOnClickListener(v -> finish());

        loadStories();
        setupCard(cardStory1);

        // Добавляем возможность листать рассказы
        cardStory1.setOnClickListener(v -> openStory(currentStoryIndex));
    }

    private void setupCard(CardView card) {
        if (stories != null && !stories.isEmpty() && currentStoryIndex < stories.size()) {
            Text story = stories.get(currentStoryIndex);
            TextView title = card.findViewById(R.id.textTitle1);
            TextView author = card.findViewById(R.id.textAuthor1);

            if (title != null) title.setText(story.title);
            if (author != null) author.setText(story.author);
        }
    }

    private void openStory(int index) {
        if (stories != null && index < stories.size()) {
            Text story = stories.get(index);
            Intent intent = new Intent(this, ReadingActivity.class);
            intent.putExtra("textId", story.id);
            intent.putExtra("textType", "story");
            startActivity(intent);
        }
    }

    private void loadStories() {
        Category storiesCategory = categoryDao.getCategoryByName("Рассказы");
        if (storiesCategory != null) {
            stories = textDao.getTextsByCategory(storiesCategory.id);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        BackgroundHelper.applyBackground(this);
    }
}