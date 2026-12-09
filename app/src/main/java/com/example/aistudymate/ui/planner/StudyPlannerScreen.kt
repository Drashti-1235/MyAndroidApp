
package com.example.aistudymate.ui.planner

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.example.aistudymate.data.model.StudyPlan
import com.example.aistudymate.data.repository.StudyPlanRepository
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyPlannerScreen(
    repository: StudyPlanRepository,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("60") }

    var plans by remember {
        mutableStateOf<List<StudyPlan>>(emptyList())
    }

    var editingPlan by remember {
        mutableStateOf<StudyPlan?>(null)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }

    var successMessage by remember {
        mutableStateOf("")
    }

    var isLoading by remember {
        mutableStateOf(false)
    }

    LaunchedEffect(repository) {
        try {
            plans = repository.getAllPlans()
        } catch (e: Exception) {
            errorMessage = "Loading Error: ${e.message}"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("📅 Study Planner") },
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
                .padding(16.dp)
        ) {

            Text(
                text = "Create Study Task",
                style = MaterialTheme.typography.titleLarge
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    errorMessage = ""
                },
                label = { Text("Task Title") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                label = { Text("Subject") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = duration,
                onValueChange = {
                    duration = it.filter { char -> char.isDigit() }
                },
                label = { Text("Study Duration (minutes)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    val minutes = duration.toIntOrNull()

                    when {
                        title.isBlank() -> {
                            errorMessage = "Please enter Task Title"
                            successMessage = ""
                        }

                        minutes == null || minutes <= 0 -> {
                            errorMessage =
                                "Please enter a valid duration"
                            successMessage = ""
                        }

                        else -> {
                            errorMessage = ""
                            successMessage = ""
                            isLoading = true

                            scope.launch {
                                try {
                                    val oldPlan = editingPlan

                                    if (oldPlan == null) {
                                        repository.addPlan(
                                            StudyPlan(
                                                id = UUID.randomUUID().toString(),
                                                title = title.trim(),
                                                subject = subject.trim(),
                                                description = description.trim(),
                                                durationMinutes = minutes
                                            )
                                        )

                                        successMessage =
                                            "Task added successfully!"
                                    } else {
                                        repository.updatePlan(
                                            oldPlan.copy(
                                                title = title.trim(),
                                                subject = subject.trim(),
                                                description = description.trim(),
                                                durationMinutes = minutes
                                            )
                                        )

                                        successMessage =
                                            "Task updated successfully!"
                                    }

                                    plans = repository.getAllPlans()

                                    title = ""
                                    subject = ""
                                    description = ""
                                    duration = "60"
                                    editingPlan = null

                                } catch (e: Exception) {
                                    errorMessage =
                                        "Error: ${e.message ?: "Unable to save task"}"
                                } finally {
                                    isLoading = false
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading
            ) {
                Text(
                    when {
                        isLoading -> "Please wait..."
                        editingPlan == null -> "Add Task"
                        else -> "Update Task"
                    }
                )
            }

            if (errorMessage.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = errorMessage,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (successMessage.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = successMessage,
                    color = Color(0xFF2E7D32)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "My Study Tasks",
                style = MaterialTheme.typography.titleLarge
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (plans.isEmpty()) {
                Text("No study tasks added yet.")
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(plans, key = { it.id }) { plan ->

                        Card(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp)
                            ) {

                                Text(
                                    text = plan.title,
                                    style = MaterialTheme.typography.titleMedium
                                )

                                Text("Subject: ${plan.subject}")
                                Text("Description: ${plan.description}")
                                Text("Duration: ${plan.durationMinutes} minutes")

                                Text(
                                    if (plan.isCompleted)
                                        "Status: Completed"
                                    else
                                        "Status: Pending"
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement =
                                        Arrangement.SpaceBetween
                                ) {

                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                try {
                                                    repository.updatePlan(
                                                        plan.copy(
                                                            isCompleted =
                                                                !plan.isCompleted
                                                        )
                                                    )
                                                    plans =
                                                        repository.getAllPlans()
                                                } catch (e: Exception) {
                                                    errorMessage =
                                                        "Error: ${e.message}"
                                                }
                                            }
                                        }
                                    ) {
                                        Text(
                                            if (plan.isCompleted)
                                                "Mark Pending"
                                            else
                                                "Complete"
                                        )
                                    }

                                    TextButton(
                                        onClick = {
                                            editingPlan = plan
                                            title = plan.title
                                            subject = plan.subject
                                            description = plan.description
                                            duration =
                                                plan.durationMinutes.toString()
                                            errorMessage = ""
                                            successMessage = ""
                                        }
                                    ) {
                                        Text("Edit")
                                    }

                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                try {
                                                    repository.deletePlan(plan.id)
                                                    plans =
                                                        repository.getAllPlans()
                                                    successMessage =
                                                        "Task deleted successfully!"
                                                } catch (e: Exception) {
                                                    errorMessage =
                                                        "Error: ${e.message}"
                                                }
                                            }
                                        }
                                    ) {
                                        Text("Delete")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
