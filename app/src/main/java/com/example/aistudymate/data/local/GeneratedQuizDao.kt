package com.example.aistudymate.data.local



import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GeneratedQuizDao {

    @Insert
    suspend fun insertGeneratedQuiz(
        quiz: GeneratedQuizEntity
    )

    @Delete
    suspend fun deleteGeneratedQuiz(
        quiz: GeneratedQuizEntity
    )

    @Query("SELECT * FROM generated_quizzes ORDER BY createdAt DESC")
    fun getAllGeneratedQuizzes(): Flow<List<GeneratedQuizEntity>>

    @Query("SELECT * FROM generated_quizzes WHERE id = :quizId")
    suspend fun getQuizById(quizId: Int): GeneratedQuizEntity?
}
