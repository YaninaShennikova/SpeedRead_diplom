package com.example.speedread2.database;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import com.example.speedread2.R;
import com.example.speedread2.dao.AchievementDao;
import com.example.speedread2.dao.CategoryDao;
import com.example.speedread2.dao.QuestionDao;
import com.example.speedread2.dao.ShopItemDao;
import com.example.speedread2.dao.TextDao;
import com.example.speedread2.dao.TongueTwisterDao;
import com.example.speedread2.dao.UserDao;
import com.example.speedread2.dao.UserStatsDao;
import com.example.speedread2.database.entities.Achievement;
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
        initializeAchievements(database.achievementDao());  // Только уровневые достижения
        List<Text> texts = initializeTexts(database.textDao(), database.categoryDao());
        initializeQuestions(database.questionDao(), texts);
        initializeTongueTwisters(context, database.tongueTwisterDao());
        initializeShopItems(database.shopItemDao());
    }

    // 🔥 ТОЛЬКО УРОВНЕВЫЕ ДОСТИЖЕНИЯ (3 штуки)
    private static void initializeAchievements(AchievementDao achievementDao) {
        try {
            if (achievementDao.getAllAchievements().isEmpty()) {
                List<Achievement> achievements = new ArrayList<>();

                // 1. Новичок - 2 уровень
                achievements.add(new Achievement("Новичок", "Достигните 2 уровня", 2, "novice", 50));
                // 2. Любознательный - 5 уровень
                achievements.add(new Achievement("Любознательный", "Достигните 5 уровня", 5, "curious", 100));
                // 3. Мастер чтения - 10 уровень
                achievements.add(new Achievement("Мастер чтения", "Достигните 10 уровня", 10, "master", 200));

                for (Achievement a : achievements) {
                    achievementDao.insertAchievement(a);
                }
                Log.d(TAG, "Level achievements initialized: " + achievements.size() + " achievements added");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error initializing achievements", e);
        }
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
                categories.add(new Category("Стихи", "Лёгкие стихи для начинающих", android.R.drawable.ic_menu_edit, 1, 0));
                categories.add(new Category("Стихи: больше слов", "Более длинные стихи", android.R.drawable.ic_menu_agenda, 3, 300));
                categories.add(new Category("Рассказы", "Поучительные рассказы", android.R.drawable.ic_menu_view, 5, 500));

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
            int poemsCategoryId = 0, longPoemsCategoryId = 0, storiesCategoryId = 0;

            for (Category cat : categories) {
                if ("Стихи".equals(cat.name)) poemsCategoryId = cat.id;
                else if ("Стихи: больше слов".equals(cat.name)) longPoemsCategoryId = cat.id;
                else if ("Рассказы".equals(cat.name)) storiesCategoryId = cat.id;
            }

            List<Text> existingTexts = textDao.getAllTexts();

            // Стихи (6 штук)
            autoAddText(textDao, existingTexts, poemsCategoryId, "Бычок",
                    "Идёт бычок, качается,\nВздыхает на ходу:\n«Ох, досточка кончается,\nСейчас я упаду!»",
                    "А. Барто", 1, 18, 10);
            autoAddText(textDao, existingTexts, poemsCategoryId, "Мишка",
                    "Уронили мишку на пол,\nОторвали мишке лапу.\nВсё равно его не брошу —\nПотому что он хороший.",
                    "А. Барто", 1, 20, 10);
            autoAddText(textDao, existingTexts, poemsCategoryId, "Зайка",
                    "Зайку бросила хозяйка —\nПод дождём остался зайка.\nСо скамейки слезть не мог,\nВесь до ниточки промок.",
                    "А. Барто", 1, 25, 10);
            autoAddText(textDao, existingTexts, poemsCategoryId, "Весна",
                    "Побежали ручьи,\nЗажурчали ручьи,\nПрилетели грачи,\nЗакричали грачи.\n\nТает снежок,\nОжил лужок,\nДень прибывает,\nКогда это бывает?",
                    "Народная", 1, 25, 12);
            autoAddText(textDao, existingTexts, poemsCategoryId, "Котёнок",
                    "Котёнок маленький сидел\nИ шёрстку лапкой чистил.\nУвидел бантик, полетел,\nНашёл себе игрушку.\n\nСкакал, прыжок, ещё прыжок,\nУстал, прилёг на спинку.\nУснул, свернувшись в клубок,\nПрижав к себе косынку.",
                    "Народная", 1, 30, 12);
            autoAddText(textDao, existingTexts, poemsCategoryId, "Берёза",
                    "Белая берёза\nПод моим окном\nПринакрылась снегом,\nТочно серебром.\n\nНа пушистых ветках\nСнежною каймой\nРаспустились кисти\nБелой бахромой.\n\nИ стоит берёза\nВ сонной тишине,\nИ горят снежинки\nВ золотом огне.",
                    "С. Есенин", 1, 50, 15);

            // Стихи: больше слов (4 штуки)
            autoAddText(textDao, existingTexts, longPoemsCategoryId, "Белые стихи",
                    "Белый снег пушистый\nВ воздухе кружится\nИ на землю тихо\nПадает, ложится.\n\nИ под утро снегом\nПоле забелело,\nТочно пеленою\nВсё его одело.\n\nТёмный лес что шапкой\nПринакрылся чудной\nИ заснул под нею\nКрепко, непробудно…",
                    "И. Суриков", 3, 55, 30);
            autoAddText(textDao, existingTexts, longPoemsCategoryId, "Зима",
                    "Зима ещё хлопочет\nИ на весну ворчит.\nТа ей в глаза хохочет\nИ пуще лишь шумит.\n\nРазозлилась ведьма злая\nИ, снег пушистый захватя,\nКрасавицу дитя,\nК прекрасному дитяти прижимая,\nПустила, убежала.\n\nВесне и горя мало:\nУмылася в снегу,\nИ лишь румяней стала,\nНаперекор врагу.",
                    "Ф. Тютчев", 3, 65, 30);
            autoAddText(textDao, existingTexts, longPoemsCategoryId, "Черемуха",
                    "Черемуха душистая\nС весною расцвела\nИ ветки золотистые,\nЧто кудри, завила.\n\nКругом роса медвяная\nСползает по коре,\nПод нею зелень пряная\nСияет в серебре.\n\nА рядом, у проталинки,\nВ траве, между корней,\nБежит, струится маленький\nСеребряный ручей.\n\nЧеремуха душистая,\nРазвесившись, стоит,\nА зелень золотистая\nНа солнышке горит.",
                    "С. Есенин", 3, 75, 30);
            autoAddText(textDao, existingTexts, longPoemsCategoryId, "Утро в горах",
                    "Лазурью светлою\nНебо искрится.\nТихой, зарею\nЛес веселится.\n\nПтички щебечут,\nЦветики блещут.\nВ воздухе роса\nЗолотом трепещет.\n\nВон, вдали, туман\nПо полю клубится;\nЗвонкий барабан\nВ селе пробудится.\n\nСолнце взошло,\nДень наступает,\nПутника в далекий путь\nСпешно провожает.",
                    "Народная", 3, 90, 30);

            // Рассказы (3 штуки)
            autoAddText(textDao, existingTexts, storiesCategoryId, "Правда всего дороже",
                    "Мальчик играл и разбил нечаянно дорогую чашку. Никто не видал. Отец пришёл и спрашивает: «Кто разбил?» Мальчик задрожал и сказал: «Я». Отец сказал: «Спасибо, что правду сказал. Правда всего дороже. Ты разбил чашку, но я тебя не накажу. Я рад, что мой сын не солгал».\n\nЗа обедом отец налил всем чаю и сказал: «Эта чашка была старая. Новая лучше. Правда всегда дороже лжи. Помните: лучше разбить сто чашек, чем сказать одну неправду».",
                    "Л.Н. Толстой", 5, 90, 45);
            autoAddText(textDao, existingTexts, storiesCategoryId, "Два товарища",
                    "Шли по лесу два товарища. Вдруг на них выскочил медведь. Один мальчик быстро залез на дерево и спрятался. А другой не успел убежать — упал на землю и притворился мёртвым.\n\nМедведь подошёл к нему, понюхал и отошёл. Когда медведь ушёл, мальчик слез с дерева и спрашивает: «Что тебе медведь на ухо шептал?»\n\nА тот отвечает: «Медведь сказал: плохие те товарищи, которые в беде бросают друзей».\n\nС тех пор мальчики больше никогда не ссорились и всегда помогали друг другу.",
                    "Л.Н. Толстой", 5, 220, 48);
            autoAddText(textDao, existingTexts, storiesCategoryId, "Старый дед и внучек",
                    "Стал дед очень стар. Ноги у него не ходили, глаза не видели, уши не слышали, зубов не было. И когда он ел, у него текло назад изо рта. Сын и невестка перестали сажать его за стол, а давали ему обедать за печкой.\n\nСнесли они ему раз обедать в чашке. Он хотел передвинуть её, да уронил и разбил. Невестка стала бранить старика за то, что он всё у них в доме портит и чашки бьёт, и сказала, что теперь она ему будет давать обедать в лоханке. Старик только вздохнул и ничего не сказал.\n\nСидит раз муж с женой дома и видят – сынишка их на полу дощечками играет – что-то слаживает. Отец и спрашивает: «Что это ты делаешь, Миша?» А Миша и говорит: «Это я, батюшка, лоханку делаю. Когда вы с матушкой стары будете, чтобы вас из этой лоханки кормить».\n\nЗасмеялись муж с женой и заплакали. И с тех пор стали они сажать старика за стол и ухаживать за ним.",
                    "Л.Н. Толстой", 5, 230, 50);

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

                if (text.title.equals("Бычок")) {
                    questionsToAdd.add(new Question(text.id, "Что делает бычок?", "Качается", "Стоит", "Бежит", "Лежит"));
                    questionsToAdd.add(new Question(text.id, "Чего боится бычок?", "Упасть", "Темноты", "Волка", "Воды"));
                } else if (text.title.equals("Мишка")) {
                    questionsToAdd.add(new Question(text.id, "Что случилось с мишкой?", "Оторвали лапу", "Он упал", "Он убежал", "Он уснул"));
                    questionsToAdd.add(new Question(text.id, "Что решил автор?", "Не бросать мишку", "Выбросить мишку", "Починить мишку", "Подарить мишку"));
                } else if (text.title.equals("Зайка")) {
                    questionsToAdd.add(new Question(text.id, "Кто бросил зайку?", "Хозяйка", "Девочка", "Мальчик", "Собака"));
                    questionsToAdd.add(new Question(text.id, "Почему зайка промок?", "Под дождём", "В речке", "В луже", "В снегу"));
                } else if (text.title.equals("Весна")) {
                    questionsToAdd.add(new Question(text.id, "Что побежало весной?", "Ручьи", "Реки", "Волны", "Водопады"));
                    questionsToAdd.add(new Question(text.id, "Кто прилетел?", "Грачи", "Ласточки", "Скворцы", "Соловьи"));
                } else if (text.title.equals("Котёнок")) {
                    questionsToAdd.add(new Question(text.id, "Что делал котёнок?", "Играл с бантиком", "Спал", "Ел", "Пил молоко"));
                    questionsToAdd.add(new Question(text.id, "Чем закончилась игра?", "Уснул", "Убежал", "Нашёл игрушку", "Заплакал"));
                } else if (text.title.equals("Берёза")) {
                    questionsToAdd.add(new Question(text.id, "Чем принакрылась берёза?", "Снегом", "Инеем", "Росой", "Туманом"));
                    questionsToAdd.add(new Question(text.id, "Какой цвет главный в стихотворении?", "Белый", "Красный", "Синий", "Зеленый"));
                } else if (text.title.equals("Белые стихи")) {
                    questionsToAdd.add(new Question(text.id, "Что кружится в воздухе?", "Снег", "Дождь", "Листья", "Птицы"));
                    questionsToAdd.add(new Question(text.id, "Чем принакрылся лес?", "Шапкой", "Покрывалом", "Ковром", "Пеленой"));
                } else if (text.title.equals("Зима")) {
                    questionsToAdd.add(new Question(text.id, "Кто ворчит на весну?", "Зима", "Весна", "Мороз", "Ветер"));
                    questionsToAdd.add(new Question(text.id, "Чем умылась весна?", "Снегом", "Водой", "Росой", "Дождём"));
                } else if (text.title.equals("Черемуха")) {
                    questionsToAdd.add(new Question(text.id, "Что расцвело весной?", "Черемуха", "Сирень", "Яблоня", "Вишня"));
                    questionsToAdd.add(new Question(text.id, "Что бежит в траве?", "Ручей", "Река", "Волна", "Поток"));
                } else if (text.title.equals("Утро в горах")) {
                    questionsToAdd.add(new Question(text.id, "Чем искрится небо?", "Лазурью", "Золотом", "Серебром", "Светом"));
                    questionsToAdd.add(new Question(text.id, "Что пробудилось в селе?", "Барабан", "Петух", "Колокол", "Песня"));
                } else if (text.title.equals("Правда всего дороже")) {
                    questionsToAdd.add(new Question(text.id, "Что разбил мальчик?", "Чашку", "Тарелку", "Вазу", "Стакан"));
                    questionsToAdd.add(new Question(text.id, "Почему отец не наказал мальчика?", "Сказал правду", "Заплакал", "Спрятался", "Помог отцу"));
                    questionsToAdd.add(new Question(text.id, "Чему учит этот рассказ?", "Говорить правду", "Быть сильным", "Быть богатым", "Много работать"));
                } else if (text.title.equals("Два товарища")) {
                    questionsToAdd.add(new Question(text.id, "Кто напал на товарищей?", "Медведь", "Волк", "Лиса", "Кабан"));
                    questionsToAdd.add(new Question(text.id, "Что сказал медведь на ухо?", "Не бросай друзей", "Бойся медведя", "Беги быстрее", "Прячься на дереве"));
                } else if (text.title.equals("Старый дед и внучек")) {
                    questionsToAdd.add(new Question(text.id, "Почему дед стал обедать за печкой?", "Он разбил чашку", "Он плохо ел", "Он не хотел с ними", "Он заболел"));
                    questionsToAdd.add(new Question(text.id, "Что делал мальчик из дощечек?", "Лоханку", "Стул", "Стол", "Игрушку"));
                    questionsToAdd.add(new Question(text.id, "Чему научились родители?", "Уважать стариков", "Работать", "Готовить", "Играть"));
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