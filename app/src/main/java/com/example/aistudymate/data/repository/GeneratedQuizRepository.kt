package com.example.aistudymate.data.repository




import com.example.aistudymate.data.local.GeneratedQuizDao
import com.example.aistudymate.data.local.GeneratedQuizEntity
import kotlinx.coroutines.flow.Flow

class GeneratedQuizRepository(
    private val generatedQuizDao: GeneratedQuizDao
) {

    val allGeneratedQuizzes: Flow<List<GeneratedQuizEntity>> =
        generatedQuizDao.getAllGeneratedQuizzes()

    suspend fun insertGeneratedQuiz(quiz: GeneratedQuizEntity) {
        generatedQuizDao.insertGeneratedQuiz(quiz)
    }

    suspend fun deleteGeneratedQuiz(quiz: GeneratedQuizEntity) {
        generatedQuizDao.deleteGeneratedQuiz(quiz)
    }

    suspend fun getQuizById(quizId: Int): GeneratedQuizEntity? {
        return generatedQuizDao.getQuizById(quizId)
    }
}
