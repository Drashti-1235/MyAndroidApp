package com.example.aistudymate.data.local




import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "study_plans")
data class StudyPlanEntity(

    @PrimaryKey
    val id: String,

    val title: String,

    val description: String = "",

    val subject: String = "",

    val durationMinutes: Int = 60,

    val isCompleted: Boolean = false,

    val createdAt: Long = System.currentTimeMillis()
)
