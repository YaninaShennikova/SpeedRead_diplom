package com.example.speedread2.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageButton;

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

public class PoemsActivity extends AppCompatActivity {

    private AppDatabase database;
    private TextDao textDao;
    private CategoryDao categoryDao;
    private List<Text> poems;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_poems);

        BackgroundHelper.applyBackground(this);

        database = AppDatabase.getInstance(this);
        textDao = database.textDao();
        categoryDao = database.categoryDao();

        ImageButton btnBack = findViewById(R.id.btnBack);
        CardView cardPoem1 = findViewById(R.id.cardPoem1);
        CardView cardPoem2 = findViewById(R.id.cardPoem2);
        CardView cardPoem3 = findViewById(R.id.cardPoem3);

        btnBack.setOnClickListener(v -> finish());

        loadPoems();

        if (poems != null && !poems.isEmpty()) {
            setupCard(cardPoem1, 0);
            setupCard(cardPoem2, 1);
            setupCard(cardPoem3, 2);
        }
    }

    private void setupCard(CardView card, int index) {
        if (card != null && poems.size() > index) {
            Text poem = poems.get(index);
            android.widget.TextView title = card.findViewById(index == 0 ? R.id.textTitle1 : (index == 1 ? R.id.textTitle2 : R.id.textTitle3));
            android.widget.TextView author = card.findViewById(index == 0 ? R.id.textAuthor1 : (index == 1 ? R.id.textAuthor2 : R.id.textAuthor3));

            if (title != null) title.setText(poem.title);
            if (author != null) author.setText(poem.author);

            card.setOnClickListener(v -> {
                Intent intent = new Intent(this, ReadingActivity.class);
                intent.putExtra("textId", poem.id);
                intent.putExtra("textType", "poem");  // 🔥 ДОБАВЛЕНО: тип текста
                startActivity(intent);
            });
        }
    }

    private void loadPoems() {
        Category poemsCategory = categoryDao.getCategoryByName("Стихи");
        if (poemsCategory != null) {
            poems = textDao.getTextsByCategory(poemsCategory.id);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        BackgroundHelper.applyBackground(this);
    }
}