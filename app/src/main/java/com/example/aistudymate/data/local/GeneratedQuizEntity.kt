package com.example.aistudymate.data.local




import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "generated_quizzes")
data class GeneratedQuizEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val pdfName: String,

    // Complete AI-generated questions stored as JSON
    val questionsJson: String,

    val createdAt: Long = System.currentTimeMillis()
)
