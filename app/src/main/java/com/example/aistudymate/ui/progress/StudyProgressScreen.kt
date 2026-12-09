
package com.example.aistudymate.ui.progress

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.aistudymate.data.model.Progress
import com.example.aistudymate.data.model.StudyPlan
import com.example.aistudymate.data.repository.ProgressRepository
import com.example.aistudymate.data.repository.StudyPlanRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyProgressScreen(
    studyPlanRepository: StudyPlanRepository,
    progressRepository: ProgressRepository,
    userId: String,
    onBack: () -> Unit
) {
    var plans by remember {
        mutableStateOf<List<StudyPlan>>(emptyList())
    }

    LaunchedEffect(studyPlanRepository) {
        plans = studyPlanRepository.getAllPlans()
    }

    val totalTasks = plans.size
    val completedTasks = plans.count { it.isCompleted }
    val pendingTasks = totalTasks - completedTasks

    val percentage = if (totalTasks > 0) {
        completedTasks.toFloat() / totalTasks.toFloat()
    } else {
        0f
    }

    val studyMinutes = plans
        .filter { it.isCompleted }
        .sumOf { it.durationMinutes }

    LaunchedEffect(
        totalTasks,
        completedTasks,
        studyMinutes,
        userId
    ) {
        progressRepository.saveProgress(
            Progress(
                userId = userId,
                completedTasks = completedTasks,
                totalTasks = totalTasks,
                studyTimeMinutes = studyMinutes
            )
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("📊 Study Progress") },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("Back")
                    }
                }
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {

            Text(
                text = "Your Learning Progress",
                style = MaterialTheme.typography.headlineSmall
            )

            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp)
                ) {
                    Text("Overall Completion")

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "${(percentage * 100).toInt()}%",
                        style = MaterialTheme.typography.headlineLarge
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    LinearProgressIndicator(
                        progress = { percentage },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text("📚 Total Tasks: $totalTasks")
                    Spacer(modifier = Modifier.height(10.dp))

                    Text("✅ Completed Tasks: $completedTasks")
                    Spacer(modifier = Modifier.height(10.dp))

                    Text("⏳ Pending Tasks: $pendingTasks")
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "⏰ Completed Study Time",
                        style = MaterialTheme.typography.titleMedium
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "${studyMinutes / 60} hours ${studyMinutes % 60} minutes",
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
            }

            if (totalTasks == 0) {
                Text("No study tasks yet. Add tasks in Study Planner.")
            } else if (completedTasks == totalTasks) {
                Text("🎉 Congratulations! All your tasks are completed.")
            } else {
                Text("Keep studying! You are making progress. 💪")
            }
        }
    }
}
