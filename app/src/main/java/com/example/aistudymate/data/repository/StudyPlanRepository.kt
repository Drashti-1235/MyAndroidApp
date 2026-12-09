
package com.example.aistudymate.data.repository

import com.example.aistudymate.data.local.StudyPlanDao
import com.example.aistudymate.data.local.StudyPlanEntity
import com.example.aistudymate.data.model.StudyPlan

class StudyPlanRepository(
    private val studyPlanDao: StudyPlanDao
) {

    suspend fun addPlan(plan: StudyPlan) {
        studyPlanDao.addPlan(plan.toEntity())
    }

    suspend fun getAllPlans(): List<StudyPlan> {
        return studyPlanDao.getAllPlans().map {
            it.toModel()
        }
    }

    suspend fun updatePlan(updatedPlan: StudyPlan) {
        studyPlanDao.updatePlan(updatedPlan.toEntity())
    }

    suspend fun deletePlan(id: String) {
        studyPlanDao.deletePlan(id)
    }

    private fun StudyPlan.toEntity(): StudyPlanEntity {
        return StudyPlanEntity(
            id = id,
            title = title,
            description = description,
            subject = subject,
            durationMinutes = durationMinutes,
            isCompleted = isCompleted,
            createdAt = createdAt
        )
    }

    private fun StudyPlanEntity.toModel(): StudyPlan {
        return StudyPlan(
            id = id,
            title = title,
            description = description,
            subject = subject,
            durationMinutes = durationMinutes,
            isCompleted = isCompleted,
            createdAt = createdAt
        )
    }
}
