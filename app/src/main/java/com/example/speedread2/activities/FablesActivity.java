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

public class FablesActivity extends AppCompatActivity {

    private AppDatabase database;
    private TextDao textDao;
    private CategoryDao categoryDao;
    private List<Text> fables;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fables);

        BackgroundHelper.applyBackground(this);

        database = AppDatabase.getInstance(this);
        textDao = database.textDao();
        categoryDao = database.categoryDao();

        ImageButton btnBack = findViewById(R.id.btnBack);
        CardView cardFable1 = findViewById(R.id.cardFable1);
        CardView cardFable2 = findViewById(R.id.cardFable2);

        btnBack.setOnClickListener(v -> finish());

        loadFables();

        if (fables != null && !fables.isEmpty()) {
            setupCard(cardFable1, 0);
            setupCard(cardFable2, 1);
        }
    }

    private void setupCard(CardView card, int index) {
        if (card != null && fables.size() > index) {
            Text fable = fables.get(index);
            android.widget.TextView title = card.findViewById(index == 0 ? R.id.textTitle1 : R.id.textTitle2);
            android.widget.TextView author = card.findViewById(index == 0 ? R.id.textAuthor1 : R.id.textAuthor2);

            if (title != null) title.setText(fable.title);
            if (author != null) author.setText(fable.author);

            card.setOnClickListener(v -> {
                Intent intent = new Intent(this, ReadingActivity.class);
                intent.putExtra("textId", fable.id);
                intent.putExtra("textType", "fable");  // 🔥 ДОБАВЛЕНО: тип текста
                startActivity(intent);
            });
        }
    }

    private void loadFables() {
        Category fablesCategory = categoryDao.getCategoryByName("Басни");
        if (fablesCategory != null) {
            fables = textDao.getTextsByCategory(fablesCategory.id);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        BackgroundHelper.applyBackground(this);
    }
}