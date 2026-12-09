package com.example.aistudymate.data.local



import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface StudyPlanDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addPlan(plan: StudyPlanEntity)

    @Query("SELECT * FROM study_plans ORDER BY createdAt DESC")
    suspend fun getAllPlans(): List<StudyPlanEntity>

    @Update
    suspend fun updatePlan(plan: StudyPlanEntity)

    @Query("DELETE FROM study_plans WHERE id = :planId")
    suspend fun deletePlan(planId: String)

    @Query("DELETE FROM study_plans")
    suspend fun deleteAllPlans()
}

