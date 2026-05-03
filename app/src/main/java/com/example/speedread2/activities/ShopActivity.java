package com.example.speedread2.activities;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.speedread2.R;
import com.example.speedread2.data.SettingsManager;
import com.example.speedread2.database.AppDatabase;
import com.example.speedread2.dao.ShopItemDao;
import com.example.speedread2.dao.UserDao;
import com.example.speedread2.database.entities.ShopItem;
import com.example.speedread2.database.entities.User;
import com.example.speedread2.utils.BackgroundHelper;

import java.util.List;

import kotlinx.coroutines.BuildersKt;
import kotlinx.coroutines.Dispatchers;

public class ShopActivity extends AppCompatActivity {

    private ImageView ivCharacter;
    private TextView tvCoins;
    private TextView tvCategoryBackground, tvCategoryAvatar;
    
    private final TextView[] itemTexts = new TextView[4];
    private final ImageView[] itemImages = new ImageView[4];
    private final View[] itemCards = new View[4];
    
    private ShopItemDao shopItemDao;
    private UserDao userDao;
    private int currentUserId;
    private User currentUser;
    
    private String currentCategory = "theme";
    private List<ShopItem> currentItems;
    private SettingsManager settingsManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_shop);

        settingsManager = new SettingsManager(this);
        BackgroundHelper.applyBackground(this);

        AppDatabase database = AppDatabase.getInstance(this);
        shopItemDao = database.shopItemDao();
        userDao = database.userDao();
        
        SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);
        currentUserId = prefs.getInt("currentUserId", -1);

        initViews();
        loadUserData();
        switchCategory("theme");
    }

    private void initViews() {
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        tvCoins = findViewById(R.id.tvCoins);
        ivCharacter = findViewById(R.id.ivCharacter);
        tvCategoryBackground = findViewById(R.id.tvCategoryBackground);
        tvCategoryAvatar = findViewById(R.id.tvCategoryAvatar);

        itemTexts[0] = findViewById(R.id.tvItem1);
        itemTexts[1] = findViewById(R.id.tvItem2);
        itemTexts[2] = findViewById(R.id.tvItem3);
        itemTexts[3] = findViewById(R.id.tvItem4);

        itemImages[0] = findViewById(R.id.ivItemImg1);
        itemImages[1] = findViewById(R.id.ivItemImg2);
        itemImages[2] = findViewById(R.id.ivItemImg3);
        itemImages[3] = findViewById(R.id.ivItemImg4);

        itemCards[0] = findViewById(R.id.cardItem1);
        itemCards[1] = findViewById(R.id.cardItem2);
        itemCards[2] = findViewById(R.id.cardItem3);
        itemCards[3] = findViewById(R.id.cardItem4);

        tvCategoryBackground.setOnClickListener(v -> switchCategory("theme"));
        tvCategoryAvatar.setOnClickListener(v -> switchCategory("avatar"));

        for (int i = 0; i < 4; i++) {
            final int index = i;
            itemCards[i].setOnClickListener(v -> onItemClicked(index));
        }
    }

    private void loadUserData() {
        new Thread(() -> {
            if (currentUserId != -1) {
                currentUser = userDao.getUserById(currentUserId);
                if (currentUser != null) {
                    runOnUiThread(() -> {
                        tvCoins.setText(String.valueOf(currentUser.coins));
                        updateCharacterPreview();
                    });
                }
            }
        }).start();
    }

    private void updateCharacterPreview() {
        if (currentUser == null) return;
        
        String avatarName = currentUser.getSelectedAvatar();
        if ("Кот".equals(avatarName)) {
            ivCharacter.setImageResource(R.drawable.ic_profile_avatar);
        } else {
            ivCharacter.setImageResource(R.drawable.stickman_face);
        }
    }

    private void switchCategory(String category) {
        currentCategory = category;
        
        if (category.equals("theme")) {
            tvCategoryBackground.setAlpha(1.0f);
            tvCategoryAvatar.setAlpha(0.6f);
        } else {
            tvCategoryBackground.setAlpha(0.6f);
            tvCategoryAvatar.setAlpha(1.0f);
        }
        
        new Thread(() -> {
            currentItems = shopItemDao.getShopItemsByType(category);
            runOnUiThread(this::updateItemDisplay);
        }).start();
    }
    
    private void updateItemDisplay() {
        if (currentItems == null) return;
        
        SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);
        String selectedBackground = prefs.getString("selectedBackground", "Классика");
        String selectedAvatar = (currentUser != null) ? currentUser.getSelectedAvatar() : "";

        for (int i = 0; i < 4; i++) {
            if (i < currentItems.size()) {
                ShopItem item = currentItems.get(i);
                itemCards[i].setVisibility(View.VISIBLE);
                itemImages[i].setImageResource(item.imageRes);
                
                String status;
                if (item.isPurchased == 1) {
                    boolean isSelected = currentCategory.equals("theme") ? 
                        item.name.equals(selectedBackground) : item.name.equals(selectedAvatar);
                    status = isSelected ? "Выбрано" : "Куплено";
                } else {
                    status = item.price + " монет";
                }
                
                itemTexts[i].setText(String.format("%s\n%s", item.name, status));
            } else {
                itemCards[i].setVisibility(View.INVISIBLE);
            }
        }
    }

    private void onItemClicked(int index) {
        if (currentItems == null || index >= currentItems.size()) return;
        ShopItem item = currentItems.get(index);

        if (item.isPurchased == 1) {
            applyItem(item);
        } else {
            if (currentUser != null && currentUser.coins >= item.price) {
                showPurchaseDialog(item);
            } else {
                Toast.makeText(this, "Недостаточно монет!", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void applyItem(ShopItem item) {
        if (item.type.equals("theme")) {
            SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);
            prefs.edit().putString("selectedBackground", item.name).apply();
            
            new Thread(() -> {
                try {
                    BuildersKt.runBlocking(Dispatchers.getIO(), (scope, continuation) -> {
                        return settingsManager.setSelectedTheme(item.id, continuation);
                    });
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }).start();

            BackgroundHelper.applyBackground(this);
            Toast.makeText(this, "Фон изменен", Toast.LENGTH_SHORT).show();
        } else {
            new Thread(() -> {
                currentUser.setSelectedAvatar(item.name);
                userDao.updateUser(currentUser);
                
                try {
                    BuildersKt.runBlocking(Dispatchers.getIO(), (scope, continuation) -> {
                        String key = item.resourceKey != null ? item.resourceKey : item.name;
                        return settingsManager.setSelectedAvatar(key, continuation);
                    });
                } catch (Exception e) {
                    e.printStackTrace();
                }
                
                runOnUiThread(() -> {
                    updateCharacterPreview();
                    Toast.makeText(ShopActivity.this, "Аватар изменен", Toast.LENGTH_SHORT).show();
                    updateItemDisplay();
                });
            }).start();
        }
        updateItemDisplay();
    }

    private void showPurchaseDialog(ShopItem item) {
        new AlertDialog.Builder(this)
            .setTitle("Покупка")
            .setMessage("Купить " + item.name + " за " + item.price + " монет?")
            .setPositiveButton("Да", (dialog, which) -> {
                new Thread(() -> {
                    currentUser.coins -= item.price;
                    userDao.updateCoins(currentUserId, currentUser.coins);
                    
                    item.setIsPurchased(1);
                    shopItemDao.updateShopItem(item);
                    
                    runOnUiThread(() -> {
                        tvCoins.setText(String.valueOf(currentUser.coins));
                        applyItem(item);
                    });
                }).start();
            })
            .setNegativeButton("Отмена", null)
            .show();
    }
}
