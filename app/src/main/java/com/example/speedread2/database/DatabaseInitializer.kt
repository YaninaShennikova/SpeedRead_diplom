package com.example.speedread2.database

import android.content.Context
import com.example.speedread2.database.entities.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Renamed to avoid conflict with DatabaseInitializer.java
object DatabaseInitializerKt {

    suspend fun populateIfNeeded(context: Context) = withContext(Dispatchers.IO) {
        val db = AppDatabase.getInstance(context)
        val textDao = db.textDao()
        
        // Use property access for Kotlin if available, or stay with method calls
        if (textDao.getAllTexts().isNotEmpty()) return@withContext

        val categoryDao = db.categoryDao()
        val questionDao = db.questionDao()
        val answerDao = db.answerDao()

        // 1. Categories
        val poemsId = 1
        val fablesId = 2
        val storiesId = 3

        if (categoryDao.getCategoryById(poemsId) == null) {
            categoryDao.insertCategory(Category("Стихи", "Шедевры мировой поэзии", 0).apply { id = poemsId })
            categoryDao.insertCategory(Category("Басни", "Мудрость в коротких историях", 0).apply { id = fablesId })
            categoryDao.insertCategory(Category("Рассказы", "Интригующие сюжеты", 0).apply { id = storiesId })
        }

        // 2. Seed Data: Fables
        val fable1 = Text().apply {
            categoryId = fablesId
            title = "Ворона и Лисица"
            author = "И.А. Крылов"
            content = "Уж сколько раз твердили миру, Что лесть гнусна, вредна; но только всё не впрок, И в сердце льстец всегда отыщет уголок.\n\n" +
                    "Вороне где-то бог послал кусочек сыру;\n" +
                    "На ель Ворона взгромоздясь,\n" +
                    "Позавтракать было совсем уж собралась,\n" +
                    "Да позадумалась, а сыр во рту держала.\n" +
                    "На ту беду Лисица близехонько бежала;\n" +
                    "Вдруг сырный дух Лисицу остановил:\n" +
                    "Лисица видит сыр, Лисицу сыр пленил.\n" +
                    "Плутовка к дереву на цыпочках подходит;\n" +
                    "Вертит хвостом, с Вороны глаз не сводит\n" +
                    "И говорит так сладко, чуть дыша:\n" +
                    "«Голубушка, как хороша!\n" +
                    "Ну что за шейка, что за глазки!\n" +
                    "Рассказывать, так, право, сказки!\n" +
                    "Какие перышки! какой носок!\n" +
                    "И, верно, ангельский быть должен голосок!\n" +
                    "Спой, светик, не стыдись! Что, ежели, сестрица,\n" +
                    "При красоте такой и петь ты мастерица, —\n" +
                    "Ведь ты б у нас была царь-птица!»\n" +
                    "Вещуньина с похвал вскружилась голова,\n" +
                    "От радости в зобу дыханье сперло, —\n" +
                    "И на приветливы Лисицыны слова\n" +
                    "Ворона каркнула во все воронье горло:\n" +
                    "Сыр выпал — с ним была плутовка такова."
            difficultyLevel = 1
            rewardCoins = 30
        }
        val f1Id = textDao.insertText(fable1).toInt()

        val q1 = Question(f1Id, "Что Ворона держала во рту?", "Сыр", "Орех", "Хлеб", "Мясо")
        val q1Id = questionDao.insertQuestion(q1).toInt()
        answerDao.insertAnswers(listOf(
            Answer(q1Id, "Сыр", true),
            Answer(q1Id, "Орех", false),
            Answer(q1Id, "Хлеб", false),
            Answer(q1Id, "Виноград", false)
        ))

        val q2 = Question(f1Id, "Кто остановил Лисицу?", "Сырный дух", "Ворона", "Голод", "Охотник")
        val q2Id = questionDao.insertQuestion(q2).toInt()
        answerDao.insertAnswers(listOf(
            Answer(q2Id, "Сырный дух", true),
            Answer(q2Id, "Ворона", false),
            Answer(q2Id, "Голод", false),
            Answer(q2Id, "Другая лиса", false)
        ))

        // 3. Seed Data: Poems
        val poem1 = Text().apply {
            categoryId = poemsId
            title = "У Лукоморья дуб зеленый"
            author = "А.С. Пушкин"
            content = "У лукоморья дуб зеленый;\n" +
                    "Златая цепь на дубе том:\n" +
                    "И днем и ночью кот ученый\n" +
                    "Всё ходит по цепи кругом;\n" +
                    "Идет направо — песнь заводит,\n" +
                    "Налево — сказку говорит.\n" +
                    "Там чудеса: там леший бродит,\n" +
                    "Русалка на ветвях сидит;\n" +
                    "Там на неведомых дорожках\n" +
                    "Следы невиданных зверей;\n" +
                    "Избушка там на курьих ножках\n" +
                    "Стоит без окон, без дверей..."
            difficultyLevel = 2
            rewardCoins = 40
        }
        val p1Id = textDao.insertText(poem1).toInt()

        val q3 = Question(p1Id, "Что висит на дубе?", "Златая цепь", "Серебряная нить", "Веревка", "Фонарь")
        val q3Id = questionDao.insertQuestion(q3).toInt()
        answerDao.insertAnswers(listOf(
            Answer(q3Id, "Златая цепь", true),
            Answer(q3Id, "Серебряная нить", false),
            Answer(q3Id, "Железная цепь", false),
            Answer(q3Id, "Омела", false)
        ))

        // 4. Seed Data: Stories
        val story1 = Text().apply {
            categoryId = storiesId
            title = "Косточка"
            author = "Л.Н. Толстой"
            content = "Купила мать слив и хотела их дать детям после обеда. Они лежали на тарелке. Ваня никогда не ел слив и всё нюхал их. И очень они ему нравились. Очень хотелось съесть. Он всё ходил мимо слив. Когда никого не было в горнице, он не удержался, схватил одну сливу и съел. Перед обедом мать сочла сливы и видит — одной нет. Она сказала отцу.\n\n" +
                    "За обедом отец и говорит: «А что, дети, не съел ли кто-нибудь одну сливу?» Все сказали: «Нет». Ваня покраснел как рак, и сказал тоже: «Нет, я не ел».\n\n" +
                    "Тогда отец сказал: «Что съел кто-нибудь из вас, это нехорошо; но не в том беда. Беда в том, что в сливах есть косточки, и если кто не умеет их есть и проглотит косточку, то через день умрет. Я этого боюсь».\n\n" +
                    "Ваня побледнел и сказал: «Нет, я косточку бросил за окошко».\n\n" +
                    "И все засмеялись, а Ваня заплакал."
            difficultyLevel = 1
            rewardCoins = 50
        }
        val s1Id = textDao.insertText(story1).toInt()

        val q4 = Question(s1Id, "Почему Ваня заплакал?", "Ему стало стыдно", "Он испугался смерти", "Он хотел еще слив", "Его наказали")
        val q4Id = questionDao.insertQuestion(q4).toInt()
        answerDao.insertAnswers(listOf(
            Answer(q4Id, "Ему стало стыдно", true),
            Answer(q4Id, "Он испугался смерти", false),
            Answer(q4Id, "Он подавился", false),
            Answer(q4Id, "Ему было больно", false)
        ))
    }
}
