package com.example.speedread2.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.speedread2.dao.AnswerDao
import com.example.speedread2.dao.QuestionDao
import com.example.speedread2.database.AppDatabase
import com.example.speedread2.database.entities.Answer
import com.example.speedread2.database.entities.Question
import com.example.speedread2.utils.RewardManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class QuestionWithAnswers(
    val question: Question,
    val answers: List<Answer>
)

data class TestUiState(
    val questions: List<QuestionWithAnswers> = emptyList(),
    val currentQuestionIndex: Int = 0,
    val correctAnswers: Int = 0,
    val errors: Int = 0,
    val isFinished: Boolean = false,
    val rewardCoins: Int = 0,
    val isLoading: Boolean = true
)

class TestViewModel(
    private val questionDao: QuestionDao,
    private val answerDao: AnswerDao,
    private val rewardManager: RewardManager,
    private val database: AppDatabase,
    private val userId: Int,
    private val textId: Int
) : ViewModel() {

    private val _uiState = MutableStateFlow(TestUiState())
    val uiState: StateFlow<TestUiState> = _uiState.asStateFlow()

    init {
        loadQuestions()
    }

    private fun loadQuestions() {
        viewModelScope.launch {
            val questions = withContext(Dispatchers.IO) {
                questionDao.getAllQuestionsByTextId(textId).map { question ->
                    val answers = answerDao.getAnswersByQuestionId(question.id)
                    QuestionWithAnswers(question, answers)
                }
            }
            _uiState.value = _uiState.value.copy(questions = questions, isLoading = false)
        }
    }

    fun submitAnswer(answer: Answer) {
        val currentState = _uiState.value
        
        val isCorrect = answer.isCorrect
        val newCorrectAnswers = if (isCorrect) currentState.correctAnswers + 1 else currentState.correctAnswers
        val newErrors = if (!isCorrect) currentState.errors + 1 else currentState.errors
        val nextIndex = currentState.currentQuestionIndex + 1
        
        if (nextIndex >= currentState.questions.size) {
            finishTest(newCorrectAnswers, newErrors)
        } else {
            _uiState.value = currentState.copy(
                currentQuestionIndex = nextIndex,
                correctAnswers = newCorrectAnswers,
                errors = newErrors
            )
        }
    }

    private fun finishTest(correct: Int, errors: Int) {
        viewModelScope.launch {
            val reward = rewardManager.calculateTestReward(errors)
            val xp = RewardManager.XP_TEST
            
            withContext(Dispatchers.IO) {
                if (reward > 0) {
                    rewardManager.grantCoins(userId, reward)
                }
                
                // Начисляем опыт за тест
                rewardManager.grantExperience(userId, xp)

                // Сохраняем статистику в профиль
                database.userStatsDao().incrementTestsPassed(userId)
                database.userStatsDao().addErrors(userId, errors)
            }
            
            _uiState.update { 
                it.copy(
                    correctAnswers = correct,
                    errors = errors,
                    isFinished = true,
                    rewardCoins = reward
                )
            }
        }
    }
}
