package com.example.speedread2.database;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import com.example.speedread2.R;
import com.example.speedread2.dao.CategoryDao;
import com.example.speedread2.dao.QuestionDao;
import com.example.speedread2.dao.ShopItemDao;
import com.example.speedread2.dao.TextDao;
import com.example.speedread2.dao.TongueTwisterDao;
import com.example.speedread2.dao.UserDao;
import com.example.speedread2.dao.UserStatsDao;
import com.example.speedread2.database.entities.Category;
import com.example.speedread2.database.entities.Question;
import com.example.speedread2.database.entities.ShopItem;
import com.example.speedread2.database.entities.Text;
import com.example.speedread2.database.entities.TongueTwister;
import com.example.speedread2.database.entities.User;
import com.example.speedread2.database.entities.UserStats;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class DatabaseInitializer {
    private static final String TAG = "DatabaseInitializer";

    public static void initializeDatabase(Context context) {
        AppDatabase database = AppDatabase.getInstance(context);

        initializeDefaultUser(context, database.userDao(), database.userStatsDao());
        initializeCategories(database.categoryDao());
        List<Text> texts = initializeTexts(database.textDao(), database.categoryDao());
        initializeQuestions(database.questionDao(), texts);
        initializeTongueTwisters(context, database.tongueTwisterDao());
        initializeShopItems(database.shopItemDao());
    }

    private static void initializeDefaultUser(Context context, UserDao userDao, UserStatsDao userStatsDao) {
        try {
            User existingUser = userDao.getAnyUser();
            int userId;
            if (existingUser == null) {
                User defaultUser = new User("Пользователь");
                defaultUser.coins = 100;
                defaultUser.level = 1;
                defaultUser.experience = 0;
                defaultUser.selectedAvatar = "stickman_face";
                defaultUser.selectedThemeId = 1;

                userId = (int) userDao.insertUser(defaultUser);

                UserStats stats = new UserStats(userId);
                stats.lastUpdated = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date());
                userStatsDao.insertUserStats(stats);

                Log.d(TAG, "Default user created with ID: " + userId);
            } else {
                userId = existingUser.id;
                Log.d(TAG, "Existing user found with ID: " + userId);

                if (userStatsDao.getUserStats(userId) == null) {
                    UserStats stats = new UserStats(userId);
                    stats.lastUpdated = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date());
                    userStatsDao.insertUserStats(stats);
                    Log.d(TAG, "Stats created for existing user");
                }
            }

            SharedPreferences prefs = context.getSharedPreferences("UserPrefs", Context.MODE_PRIVATE);
            prefs.edit()
                    .putInt("currentUserId", userId)
                    .apply();

        } catch (Exception e) {
            Log.e(TAG, "Error initializing default user", e);
        }
    }

    private static void initializeCategories(CategoryDao categoryDao) {
        try {
            if (categoryDao.getAllCategories().isEmpty()) {
                List<Category> categories = new ArrayList<>();
                categories.add(new Category("Стихи", "Коллекция стихотворений для тренировки чтения", android.R.drawable.ic_menu_edit, 1, 0));
                categories.add(new Category("Басни", "Басни для отработки выразительности чтения", android.R.drawable.ic_menu_agenda, 3, 300));
                categories.add(new Category("Рассказы", "Короткие рассказы для развития скорости чтения", android.R.drawable.ic_menu_view, 5, 500));

                categoryDao.insertCategories(categories);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static List<Text> initializeTexts(TextDao textDao, CategoryDao categoryDao) {
        List<Text> texts = new ArrayList<>();
        try {
            List<Category> categories = categoryDao.getAllCategories();
            int poemsCategoryId = 0, storiesCategoryId = 0, fablesCategoryId = 0;

            for (Category cat : categories) {
                if ("Стихи".equals(cat.name)) poemsCategoryId = cat.id;
                else if ("Рассказы".equals(cat.name)) storiesCategoryId = cat.id;
                else if ("Басни".equals(cat.name)) fablesCategoryId = cat.id;
            }

            List<Text> existingTexts = textDao.getAllTexts();

            // ===== ЛЕГКИЕ КОРОТКИЕ СТИХИ (УРОВЕНЬ 1) - ПРОСТЫЕ ДЛЯ РАСПОЗНАВАНИЯ =====

            autoAddText(textDao, existingTexts, poemsCategoryId, "Мишка",
                    "Уронили мишку на пол,\nОторвали мишке лапу.\nВсё равно его не брошу —\nПотому что он хороший.",
                    "А. Барто", 1, 20, 10);

            autoAddText(textDao, existingTexts, poemsCategoryId, "Зайка",
                    "Зайку бросила хозяйка —\nПод дождём остался зайка.\nСо скамейки слезть не мог,\nВесь до ниточки промок.",
                    "А. Барто", 1, 25, 10);

            autoAddText(textDao, existingTexts, poemsCategoryId, "Бычок",
                    "Идёт бычок, качается,\nВздыхает на ходу:\n«Ох, досточка кончается,\nСейчас я упаду!»",
                    "А. Барто", 1, 18, 10);

            autoAddText(textDao, existingTexts, poemsCategoryId, "Слон",
                    "Спать пора! Уснул бычок,\nЛёг в коробку на бочок.\nСонный мишка лёг в кровать,\nТолько слон не хочет спать.\nГоловой кивает слон,\nОн слонихе шлёт поклон.",
                    "А. Барто", 1, 35, 12);

            // ===== СТИХИ ПОСЛОЖНЕЕ (УРОВЕНЬ 2) =====

            autoAddText(textDao, existingTexts, poemsCategoryId, "Мячик",
                    "Наша Таня громко плачет:\nУронила в речку мячик.\nТише, Танечка, не плачь,\nНе утонет в речке мяч.",
                    "А. Барто", 2, 25, 15);

            autoAddText(textDao, existingTexts, poemsCategoryId, "Флажок",
                    "Горит на солнышке\nФлажок,\nСловно я\nОгонь зажёг.",
                    "А. Барто", 2, 15, 15);

            // ===== КОРОТКИЕ РАССКАЗЫ (ЛЕГКИЕ) =====

            autoAddText(textDao, existingTexts, storiesCategoryId, "Котёнок",
                    "Был у нас котёнок Васька. Он был маленький и пушистый. Васька любил играть с клубком ниток. Клубок катился, а котёнок бегал за ним. Весь день он играл, а вечером ложился спать на мою подушку. Я очень люблю своего котёнка!",
                    "Народная", 2, 60, 20);

            autoAddText(textDao, existingTexts, storiesCategoryId, "Лиса и Волк",
                    "Жили-были лиса и волк. Лиса была хитрая, а волк глупый. Однажды лиса сказала волку: «Иди на речку, опусти хвост в прорубь и лови рыбу». Волк так и сделал. Хвост примерз, и волк еле убежал. Вот так обманула лиса глупого волка.",
                    "Народная", 2, 70, 20);

            // ===== БАСНИ =====

            autoAddText(textDao, existingTexts, fablesCategoryId, "Лебедь, Рак и Щука",
                    "Когда в товарищах согласья нет,\nНа лад их дело не пойдет,\nИ выйдет из него не дело, только мука.\n\nОднажды Лебедь, Рак да Щука\nВезти с поклажей воз взялись,\nИ вместе трое все в него впряглись;\nИз кожи лезут вон, а возу всё нет ходу.\nДа Лебедь рвется в облака,\nРак пятится назад, а Щука тянет в воду.\nКто виноват из них, кто прав — судить не нам;\nДа только воз и ныне там.",
                    "И.А. Крылов", 3, 150, 30);

            autoAddText(textDao, existingTexts, fablesCategoryId, "Стрекоза и Муравей",
                    "Попрыгунья Стрекоза\nЛето красное пропела;\nОглянуться не успела,\nКак зима катит в глаза.\nПомертвело чисто поле;\nНет уж дней тех светлых боле,\nКак под каждым ей листком\nБыл готов и стол и дом.\n\nВсё прошло: с зимой холодной\nНужда, голод настает;\nСтрекоза уж не поет,\nИ кому же в ум пойдет\nНа желудок петь голодный!\nЗлой тоской удручена,\nК Муравью ползет она:\n«Не оставь меня, кум милой!\nДай ты мне собраться с силой\nИ до вешних только дней\nПрокорми и обогрей!»\n\n«Кумушка, мне странно это:\nДа работала ль ты в лето?»\nГоворит ей Муравей.\n«До того ль, голубчик, было?\nВ мягких муравах у нас\nПесни, резвость всякий час,\nТак что голову вскружило».\n«А, так ты...» — «Я без души\nЛето целое всё пела».\n«Ты всё пела? Это дело:\nТак поди же, попляши!»",
                    "И.А. Крылов", 3, 250, 35);

            return textDao.getAllTexts();
        } catch (Exception e) {
            e.printStackTrace();
        }
        return new ArrayList<>();
    }

    private static void autoAddText(TextDao textDao, List<Text> existing, int catId, String title, String content, String author, int level, int words, int coins) {
        if (catId <= 0) return;
        for (Text t : existing) {
            if (t.title.equals(title)) return;
        }
        String lines = content.replace("\n", " ");
        textDao.insertText(new Text(catId, title, content, lines, author, level, words, coins));
    }

    private static void initializeQuestions(QuestionDao questionDao, List<Text> texts) {
        try {
            for (Text text : texts) {
                if (!questionDao.getQuestionsByTextId(text.id).isEmpty()) continue;

                List<Question> questionsToAdd = new ArrayList<>();

                if (text.title.equals("Мишка")) {
                    questionsToAdd.add(new Question(text.id, "Что случилось с мишкой?", "Оторвали лапу", "Он упал", "Он убежал", "Он уснул"));
                    questionsToAdd.add(new Question(text.id, "Что решил автор?", "Не бросать мишку", "Выбросить мишку", "Починить мишку", "Подарить мишку"));
                } else if (text.title.equals("Зайка")) {
                    questionsToAdd.add(new Question(text.id, "Кто бросил зайку?", "Хозяйка", "Девочка", "Мальчик", "Собака"));
                    questionsToAdd.add(new Question(text.id, "Почему зайка промок?", "Под дождём", "В речке", "В луже", "В снегу"));
                } else if (text.title.equals("Бычок")) {
                    questionsToAdd.add(new Question(text.id, "Что делает бычок?", "Качается", "Стоит", "Бежит", "Лежит"));
                    questionsToAdd.add(new Question(text.id, "Чего боится бычок?", "Упасть", "Темноты", "Волка", "Воды"));
                } else if (text.title.equals("Слон")) {
                    questionsToAdd.add(new Question(text.id, "Кто не хочет спать?", "Слон", "Бычок", "Мишка", "Зайка"));
                    questionsToAdd.add(new Question(text.id, "Что делает слон?", "Кивает головой", "Поёт", "Пляшет", "Бегает"));
                } else if (text.title.equals("Мячик")) {
                    questionsToAdd.add(new Question(text.id, "Как зовут девочку?", "Таня", "Маша", "Катя", "Оля"));
                    questionsToAdd.add(new Question(text.id, "Что уронила Таня?", "Мячик", "Куклу", "Книгу", "Ручку"));
                } else if (text.title.equals("Котёнок")) {
                    questionsToAdd.add(new Question(text.id, "Как звали котёнка?", "Васька", "Мурка", "Барсик", "Рыжик"));
                    questionsToAdd.add(new Question(text.id, "С чем играл котёнок?", "С клубком", "С мячиком", "С бумагой", "С веревкой"));
                } else if (text.title.equals("Лиса и Волк")) {
                    questionsToAdd.add(new Question(text.id, "Кто был хитрый?", "Лиса", "Волк", "Оба", "Никто"));
                    questionsToAdd.add(new Question(text.id, "Что случилось с хвостом волка?", "Примерз", "Отвалился", "Замерз", "Пропал"));
                } else if (text.title.equals("Лебедь, Рак и Щука")) {
                    questionsToAdd.add(new Question(text.id, "Что везли герои?", "Воз", "Сани", "Лодку", "Телегу"));
                    questionsToAdd.add(new Question(text.id, "Кто тянул в воду?", "Щука", "Лебедь", "Рак", "Все вместе"));
                } else if (text.title.equals("Стрекоза и Муравей")) {
                    questionsToAdd.add(new Question(text.id, "Что делала Стрекоза летом?", "Пела", "Работала", "Спала", "Играла"));
                    questionsToAdd.add(new Question(text.id, "К кому пришла Стрекоза зимой?", "К Муравью", "К Жуку", "К Пауку", "К Пчеле"));
                }

                if (!questionsToAdd.isEmpty()) {
                    questionDao.insertQuestions(questionsToAdd);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void initializeTongueTwisters(Context context, TongueTwisterDao tongueTwisterDao) {
        try {
            List<TongueTwister> existing = tongueTwisterDao.getAllTongueTwisters();

            InputStream is = context.getAssets().open("tongue_twisters.json");
            InputStreamReader reader = new InputStreamReader(is);

            Type listType = new TypeToken<List<Map<String, Object>>>(){}.getType();
            List<Map<String, Object>> fromJson = new Gson().fromJson(reader, listType);

            List<TongueTwister> toAdd = new ArrayList<>();
            for (Map<String, Object> map : fromJson) {
                String text = (String) map.get("text");
                if (text == null) continue;

                boolean alreadyExists = false;
                for (TongueTwister ex : existing) {
                    if (ex.content.equals(text)) {
                        alreadyExists = true;
                        break;
                    }
                }
                if (alreadyExists) continue;

                String sounds = (String) map.get("sounds");
                String difficultyStr = (String) map.get("difficulty");

                int difficulty = 1;
                if ("MEDIUM".equalsIgnoreCase(difficultyStr)) difficulty = 2;
                else if ("HARD".equalsIgnoreCase(difficultyStr)) difficulty = 3;

                String[] words = text.split("\\s+");
                String title = words.length >= 2 ? words[0] + " " + words[1] : words[0];
                if (title.length() > 20) title = title.substring(0, 20);

                toAdd.add(new TongueTwister(title, text, sounds, difficulty));
            }

            if (!toAdd.isEmpty()) {
                tongueTwisterDao.insertTongueTwisters(toAdd);
                Log.d(TAG, "Successfully added " + toAdd.size() + " tongue twisters");
            }

        } catch (Exception e) {
            Log.e(TAG, "Error loading tongue twisters", e);
        }
    }

    private static void initializeShopItems(ShopItemDao shopItemDao) {
        try {
            List<ShopItem> existingItems = shopItemDao.getAllShopItems();

            addShopItemIfMissing(shopItemDao, existingItems, new ShopItem("Классика", "Стандартная светлая тема", 0, 0, "background", "theme_default", true));
            addShopItemIfMissing(shopItemDao, existingItems, new ShopItem("Смайлик", "Базовый аватар", 0, R.drawable.stickman_face, "avatar", "stickman_face", true));
            addShopItemIfMissing(shopItemDao, existingItems, new ShopItem("Поле", "Светлый фон с полем", 50, R.drawable.bereza_fon, "background", "bereza_fon", false));
            addShopItemIfMissing(shopItemDao, existingItems, new ShopItem("Сладкий фон", "Розоватый сладкий фон", 75, R.drawable.sladkiy_fon, "background", "sladkiy_fon", false));
            addShopItemIfMissing(shopItemDao, existingItems, new ShopItem("Звездный фон", "Космический фон", 100, R.drawable.zvezdny_fon, "background", "zvezdny_fon", false));
            addShopItemIfMissing(shopItemDao, existingItems, new ShopItem("Лесной фон", "Спокойный лесной фон", 150, R.drawable.les_fon, "background", "les_fon", false));
            addShopItemIfMissing(shopItemDao, existingItems, new ShopItem("Девчонка", "Аватар девочки", 60, R.drawable.devchonka_1, "avatar", "devchonka_1", false));
            addShopItemIfMissing(shopItemDao, existingItems, new ShopItem("Смайл с усами", "Забавный смайлик", 40, R.drawable.smayl_s_usami, "avatar", "smayl_s_usami", false));
            addShopItemIfMissing(shopItemDao, existingItems, new ShopItem("Космонавт", "Типо космонавт", 90, R.drawable.tipo_kosmonavt, "avatar", "tipo_kosmonavt", false));

        } catch (Exception e) {
            Log.e(TAG, "Error initializing shop items", e);
        }
    }

    private static void addShopItemIfMissing(ShopItemDao shopItemDao, List<ShopItem> existing, ShopItem newItem) {
        for (ShopItem item : existing) {
            if (item.name.equals(newItem.name) || (item.resourceKey != null && item.resourceKey.equals(newItem.resourceKey))) {
                return;
            }
        }
        shopItemDao.insertShopItem(newItem);
        Log.d(TAG, "Added new shop item: " + newItem.name);
    }
}