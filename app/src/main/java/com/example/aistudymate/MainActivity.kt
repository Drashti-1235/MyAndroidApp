
package com.example.aistudymate

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

import com.example.aistudymate.data.local.AppDatabase
import com.example.aistudymate.data.local.UserEntity

import com.example.aistudymate.data.repository.AuthRepository
import com.example.aistudymate.data.repository.QuizRepository
import com.example.aistudymate.data.repository.QuizResultRepository
import com.example.aistudymate.data.repository.GeneratedQuizRepository
import com.example.aistudymate.data.repository.StudyMaterialRepository
import com.example.aistudymate.data.repository.StudyPlanRepository
import com.example.aistudymate.data.repository.ProgressRepository

import com.example.aistudymate.ui.auth.LoginScreen
import com.example.aistudymate.ui.auth.RegisterScreen
import com.example.aistudymate.ui.dashboard.DashboardScreen
import com.example.aistudymate.ui.notes.NotesScreen
import com.example.aistudymate.ui.chat.ChatScreen
import com.example.aistudymate.ui.chat.ChatHistoryScreen
import com.example.aistudymate.ui.profile.ProfileScreen
import com.example.aistudymate.ui.quiz.QuizScreen
import com.example.aistudymate.ui.quizhistory.QuizHistoryScreen
import com.example.aistudymate.ui.studymaterials.StudyMaterialsScreen
import com.example.aistudymate.ui.planner.StudyPlannerScreen
import com.example.aistudymate.ui.progress.StudyProgressScreen

import com.example.aistudymate.ui.theme.AIStudyMateTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val database = AppDatabase.getDatabase(applicationContext)

        val sessionPrefs = getSharedPreferences(
            "aistudymate_session",
            MODE_PRIVATE
        )

        setContent {
            AIStudyMateTheme {


                val authRepository = remember {
                    AuthRepository(database.userDao())
                }

                val quizRepository = remember {
                    QuizRepository(database.quizDao())
                }

                val quizResultRepository = remember {
                    QuizResultRepository(database.quizResultDao())
                }

                val generatedQuizRepository = remember {
                    GeneratedQuizRepository(database.generatedQuizDao())
                }

                val studyMaterialRepository = remember {
                    StudyMaterialRepository(database.studyMaterialDao())
                }

                val studyPlanRepository = remember {
                    StudyPlanRepository(database.studyPlanDao())
                }

                val progressRepository = remember {
                    ProgressRepository()
                }

                val scope = rememberCoroutineScope()

                var currentScreen by remember {
                    mutableStateOf(
                        if (sessionPrefs.getInt("user_id", -1) == -1) {
                            "login"
                        } else {
                            "dashboard"
                        }
                    )
                }

                var selectedChatId by remember {
                    mutableStateOf<Int?>(null)
                }

                var loggedInUser by remember {
                    mutableStateOf<UserEntity?>(null)
                }

                LaunchedEffect(currentScreen) {
                    if (
                        currentScreen == "dashboard" ||
                        currentScreen == "profile"
                    ) {
                        val userId = sessionPrefs.getInt("user_id", -1)

                        if (userId != -1) {
                            loggedInUser =
                                database.userDao().getUserById(userId)
                        }
                    }
                }

                fun saveSession(user: UserEntity) {
                    sessionPrefs.edit()
                        .putInt("user_id", user.id)
                        .apply()

                    loggedInUser = user
                    currentScreen = "dashboard"
                }

                when (currentScreen) {

                    "login" -> {
                        LoginScreen(
                            authRepository = authRepository,
                            onLoginSuccess = { user ->
                                saveSession(user)
                            },
                            onRegisterClick = {
                                currentScreen = "register"
                            }
                        )
                    }

                    "register" -> {
                        RegisterScreen(
                            authRepository = authRepository,
                            onRegisterSuccess = { user ->
                                saveSession(user)
                            },
                            onLoginClick = {
                                currentScreen = "login"
                            }
                        )
                    }

                    "dashboard" -> {
                        Column(
                            modifier = Modifier.fillMaxSize()
                        ) {

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = 8.dp,
                                        vertical = 4.dp
                                    ),
                                horizontalArrangement = Arrangement.End
                            ) {

                                TextButton(
                                    onClick = {
                                        currentScreen = "profile"
                                    }
                                ) {
                                    Text("My Profile")
                                }

                                TextButton(
                                    onClick = {
                                        sessionPrefs.edit().clear().apply()
                                        selectedChatId = null
                                        loggedInUser = null
                                        currentScreen = "login"
                                    }
                                ) {
                                    Text("Logout")
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                DashboardScreen(
                                    onNotesClick = {
                                        currentScreen = "notes"
                                    },
                                    onChatClick = {
                                        currentScreen = "chatHistory"
                                    },
                                    onQuizClick = {
                                        currentScreen = "quiz"
                                    },
                                    onStudyMaterialsClick = {
                                        currentScreen = "studyMaterials"
                                    },
                                    onPlannerClick = {
                                        currentScreen = "planner"
                                    },
                                    onProgressClick = {
                                        currentScreen = "progress"
                                    },

                                    onProfileClick = {
                                        currentScreen = "profile"
                                    }
                                )
                            }
                        }
                    }

                    "profile" -> {
                        val user = loggedInUser

                        if (user != null) {
                            ProfileScreen(
                                user = user,
                                onSave = { updatedUser ->
                                    scope.launch {
                                        database.userDao()
                                            .updateUser(updatedUser)

                                        loggedInUser = updatedUser
                                        currentScreen = "dashboard"
                                    }
                                },
                                onBack = {
                                    currentScreen = "dashboard"
                                }
                            )
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    "notes" -> {
                        NotesScreen(
                            noteDao = database.noteDao(),
                            onBack = {
                                currentScreen = "dashboard"
                            }
                        )
                    }

                    "quiz" -> {
                        QuizScreen(
                            quizRepository = quizRepository,
                            quizResultRepository = quizResultRepository,
                            generatedQuizRepository = generatedQuizRepository,
                            onBack = {
                                currentScreen = "dashboard"
                            },
                            onHistoryClick = {
                                currentScreen = "quizHistory"
                            }
                        )
                    }
                    "quizHistory" -> {
                        QuizHistoryScreen(
                            quizResultRepository = quizResultRepository,
                            onBack = {
                                currentScreen = "quiz"
                            }
                        )
                    }

                    "studyMaterials" -> {
                        StudyMaterialsScreen(
                            studyMaterialRepository = studyMaterialRepository,
                            onBack = {
                                currentScreen = "dashboard"
                            }
                        )
                    }

                    "planner" -> {
                        StudyPlannerScreen(
                            repository = studyPlanRepository,
                            onBack = {
                                currentScreen = "dashboard"
                            }
                        )
                    }

                    "progress" -> {
                        StudyProgressScreen(
                            studyPlanRepository = studyPlanRepository,
                            progressRepository = progressRepository,
                            userId = sessionPrefs
                                .getInt("user_id", -1)
                                .toString(),
                            onBack = {
                                currentScreen = "dashboard"
                            }
                        )
                    }

                    "chatHistory" -> {
                        ChatHistoryScreen(
                            chatDao = database.chatDao(),
                            onBack = {
                                currentScreen = "dashboard"
                            },
                            onNewChat = {
                                selectedChatId = null
                                currentScreen = "chat"
                            },
                            onOpenChat = { id ->
                                selectedChatId = id
                                currentScreen = "chat"
                            }
                        )
                    }

                    "chat" -> {
                        ChatScreen(
                            chatDao = database.chatDao(),
                            onBack = {
                                currentScreen = "chatHistory"
                            },
                            existingChatId = selectedChatId
                        )
                    }
                }
            }
        }
    }
}
