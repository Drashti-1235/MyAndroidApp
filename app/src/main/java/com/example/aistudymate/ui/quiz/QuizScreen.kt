package com.example.aistudymate.ui.quiz
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aistudymate.data.local.QuizEntity
import com.example.aistudymate.data.local.GeneratedQuizEntity
import com.example.aistudymate.data.local.QuizResultEntity
import com.example.aistudymate.data.repository.QuizRepository
import com.example.aistudymate.data.repository.QuizResultRepository
import com.example.aistudymate.data.repository.GeneratedQuizRepository
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val QUIZ_API_URL =
    "https://aistudymatebackend.onrender.com/generate-quiz"

private data class AIQuizQuestion(
    val question: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val optionD: String,
    val correctAnswer: String,
    val explanation: String = ""
)

private val quizHttpClient = OkHttpClient.Builder()
    .connectTimeout(60, TimeUnit.SECONDS)
    .readTimeout(180, TimeUnit.SECONDS)
    .writeTimeout(60, TimeUnit.SECONDS)
    .build()

// Reads both the backend format (options.A) and saved format (optionA).
private fun parseAIQuestions(array: JSONArray): List<AIQuizQuestion> {
    val result = mutableListOf<AIQuizQuestion>()

    for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        val options = item.optJSONObject("options")

        result.add(
            AIQuizQuestion(
                question = item.optString("question"),
                optionA = item.optString(
                    "optionA",
                    options?.optString("A").orEmpty()
                ).ifBlank { options?.optString("A").orEmpty() },
                optionB = item.optString(
                    "optionB",
                    options?.optString("B").orEmpty()
                ).ifBlank { options?.optString("B").orEmpty() },
                optionC = item.optString(
                    "optionC",
                    options?.optString("C").orEmpty()
                ).ifBlank { options?.optString("C").orEmpty() },
                optionD = item.optString(
                    "optionD",
                    options?.optString("D").orEmpty()
                ).ifBlank { options?.optString("D").orEmpty() },
                correctAnswer = item.optString("correctAnswer"),
                explanation = item.optString("explanation")
            )
        )
    }

    return result
}

private suspend fun generateQuizFromBackend(
    pdfName: String,
    pdfText: String,
    difficulty: String
): List<AIQuizQuestion> = withContext(Dispatchers.IO) {

    val json = JSONObject().apply {
        put("pdfName", pdfName)
        put("pdfText", pdfText)
        put("totalQuestions", 20)
        put("pdfQuestions", 15)
        put("relatedQuestions", 5)
        put("difficulty", difficulty)
    }

    val body = json.toString().toRequestBody(
        "application/json; charset=utf-8".toMediaType()
    )

    val request = Request.Builder()
        .url(QUIZ_API_URL)
        .post(body)
        .build()

    quizHttpClient.newCall(request).execute().use { response ->

        val responseText = response.body?.string().orEmpty()

        if (!response.isSuccessful) {
            val message = try {
                JSONObject(responseText).optString("error")
            } catch (_: Exception) {
                responseText
            }

            throw Exception(
                message.ifBlank { "Server error: ${response.code}" }
            )
        }

        val responseJson = JSONObject(responseText)

        val questionsArray = when {
            responseJson.has("questions") ->
                responseJson.getJSONArray("questions")

            responseJson.has("data") ->
                responseJson.getJSONArray("data")

            else -> throw Exception(
                responseJson.optString(
                    "error",
                    "Questions not found in server response."
                )
            )
        }

        val questions = parseAIQuestions(questionsArray)

        if (questions.size != 20) {
            throw Exception(
                "Expected 20 questions, but received ${questions.size}."
            )
        }

        if (questions.any {
                it.question.isBlank() ||
                        it.optionA.isBlank() ||
                        it.optionB.isBlank() ||
                        it.optionC.isBlank() ||
                        it.optionD.isBlank() ||
                        it.correctAnswer.trim().uppercase() !in
                        listOf("A", "B", "C", "D")
            }) {
            throw Exception(
                "Some questions have missing or invalid information."
            )
        }

        questions
    }
}

private suspend fun extractPdfText(
    context: android.content.Context,
    uri: Uri
): String = withContext(Dispatchers.IO) {

    PDFBoxResourceLoader.init(context)

    context.contentResolver.openInputStream(uri)?.use { input ->
        PDDocument.load(input).use { document ->
            PDFTextStripper().getText(document)
        }
    } ?: throw Exception("Unable to open PDF file.")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScreen(
    quizRepository: QuizRepository,
    quizResultRepository: QuizResultRepository,
    generatedQuizRepository: GeneratedQuizRepository,
    onBack: () -> Unit,
    onHistoryClick: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val savedQuizzes by quizRepository.allQuizzes
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val savedGeneratedQuizzes by generatedQuizRepository.allGeneratedQuizzes
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedDifficulty by remember { mutableStateOf("Easy") }
    var selectedPdfName by remember { mutableStateOf("") }
    var pdfText by remember { mutableStateOf("") }

    var questions by remember {
        mutableStateOf<List<AIQuizQuestion>>(emptyList())
    }

    var currentQuestionIndex by remember { mutableIntStateOf(0) }
    var selectedAnswer by remember { mutableStateOf("") }
    var score by remember { mutableIntStateOf(0) }

    var isPlaying by remember { mutableStateOf(false) }
    var quizFinished by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }

    var errorMessage by remember { mutableStateOf("") }
    var successMessage by remember { mutableStateOf("") }

    var showSavedQuizzes by remember { mutableStateOf(false) }

    var manualQuestion by remember { mutableStateOf("") }
    var manualA by remember { mutableStateOf("") }
    var manualB by remember { mutableStateOf("") }
    var manualC by remember { mutableStateOf("") }
    var manualD by remember { mutableStateOf("") }
    var manualCorrect by remember { mutableStateOf("A") }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->

        if (uri != null) {
            scope.launch {
                isLoading = true
                errorMessage = ""
                successMessage = ""

                try {
                    selectedPdfName = uri.lastPathSegment
                        ?.substringAfterLast("/")
                        ?.substringAfterLast(":")
                        ?: "Study Material.pdf"

                    pdfText = extractPdfText(context, uri)

                    if (pdfText.isBlank()) {
                        throw Exception(
                            "No readable text found in this PDF."
                        )
                    }

                    successMessage = "PDF uploaded successfully!"
                } catch (e: Exception) {
                    pdfText = ""
                    errorMessage = e.message ?: "PDF reading failed."
                } finally {
                    isLoading = false
                }
            }
        }
    }

    fun startQuiz(list: List<AIQuizQuestion>) {
        if (list.isEmpty()) {
            errorMessage = "No questions available."
            return
        }

        questions = list
        currentQuestionIndex = 0
        selectedAnswer = ""
        score = 0
        quizFinished = false
        isPlaying = true
        errorMessage = ""
        successMessage = ""
    }

    suspend fun saveGeneratedQuiz(list: List<AIQuizQuestion>) {
        val jsonArray = JSONArray()

        list.forEach { q ->
            jsonArray.put(
                JSONObject().apply {
                    put("question", q.question)
                    put("optionA", q.optionA)
                    put("optionB", q.optionB)
                    put("optionC", q.optionC)
                    put("optionD", q.optionD)
                    put("correctAnswer", q.correctAnswer)
                    put("explanation", q.explanation)
                }
            )
        }

        generatedQuizRepository.insertGeneratedQuiz(
            GeneratedQuizEntity(
                pdfName = selectedPdfName,
                questionsJson = jsonArray.toString()
            )
        )
    }

    fun submitAnswer() {
        if (selectedAnswer.isBlank() || questions.isEmpty()) return

        val current = questions[currentQuestionIndex]

        if (
            selectedAnswer.equals(
                current.correctAnswer.trim(),
                ignoreCase = true
            )
        ) {
            score++
        }

        if (currentQuestionIndex < questions.lastIndex) {
            currentQuestionIndex++
            selectedAnswer = ""
        } else {
            isPlaying = false
            quizFinished = true

            scope.launch {
                try {
                    val percentage =
                        (score * 100) / questions.size

                    quizResultRepository.insertResult(
                        QuizResultEntity(
                            score = score,
                            totalQuestions = questions.size,
                            percentage = percentage
                        )
                    )
                } catch (e: Exception) {
                    errorMessage =
                        "Quiz completed, but result could not be saved."
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Quiz") },
                navigationIcon = {
                    TextButton(
                        onClick = {
                            if (isPlaying || quizFinished) {
                                isPlaying = false
                                quizFinished = false
                                questions = emptyList()
                            } else {
                                onBack()
                            }
                        }
                    ) {
                        Text("Back")
                    }
                },
                actions = {
                    TextButton(onClick = onHistoryClick) {
                        Text("History")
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

            if (errorMessage.isNotBlank()) {
                Text(
                    text = errorMessage,
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.height(8.dp))
            }

            if (successMessage.isNotBlank()) {
                Text(
                    text = successMessage,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))
            }

            if (isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
            }

            if (isPlaying) {

                val current = questions[currentQuestionIndex]

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {

                    Text(
                        "Question ${currentQuestionIndex + 1} of ${questions.size}",
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(16.dp))

                    LinearProgressIndicator(
                        progress = {
                            (currentQuestionIndex + 1).toFloat() /
                                    questions.size
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(24.dp))

                    Text(
                        current.question,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(20.dp))

                    val options = listOf(
                        "A" to current.optionA,
                        "B" to current.optionB,
                        "C" to current.optionC,
                        "D" to current.optionD
                    )

                    options.forEach { (key, value) ->

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .clickable {
                                    selectedAnswer = key
                                },
                            colors = CardDefaults.cardColors(
                                containerColor =
                                    if (selectedAnswer == key)
                                        MaterialTheme.colorScheme.primaryContainer
                                    else
                                        MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedAnswer == key,
                                    onClick = {
                                        selectedAnswer = key
                                    }
                                )

                                Spacer(Modifier.width(8.dp))

                                Text("$key. $value")
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    Button(
                        onClick = { submitAnswer() },
                        enabled = selectedAnswer.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (currentQuestionIndex == questions.lastIndex)
                                "Finish Quiz"
                            else
                                "Next Question"
                        )
                    }
                }

            } else if (quizFinished) {

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "Quiz Completed!",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(20.dp))

                    Text(
                        "Your Score: $score / ${questions.size}",
                        style = MaterialTheme.typography.headlineSmall
                    )

                    val percentage =
                        if (questions.isNotEmpty()) {
                            (score * 100) / questions.size
                        } else {
                            0
                        }

                    Text(
                        "Percentage: $percentage%",
                        style = MaterialTheme.typography.titleLarge
                    )

                    Spacer(Modifier.height(24.dp))

                    Button(
                        onClick = {
                            quizFinished = false
                            questions = emptyList()
                            score = 0
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Back to Quiz")
                    }
                }

            } else {

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    item {
                        Text(
                            "AI Study Quiz",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            "Generate quizzes from your PDF study material."
                        )
                    }

                    item {
                        Text(
                            "Select Difficulty",
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            horizontalArrangement =
                                Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Easy", "Medium", "Hard").forEach {
                                FilterChip(
                                    selected = selectedDifficulty == it,
                                    onClick = {
                                        selectedDifficulty = it
                                    },
                                    label = { Text(it) }
                                )
                            }
                        }
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Text(
                                    "Generate Quiz from PDF",
                                    fontWeight = FontWeight.Bold
                                )

                                Spacer(Modifier.height(8.dp))

                                Button(
                                    onClick = {
                                        pdfPicker.launch(
                                            arrayOf("application/pdf")
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !isLoading
                                ) {
                                    Text("Upload PDF")
                                }

                                if (selectedPdfName.isNotBlank()) {
                                    Text("Selected: $selectedPdfName")
                                }

                                Spacer(Modifier.height(8.dp))

                                Button(
                                    onClick = {
                                        scope.launch {
                                            isLoading = true
                                            errorMessage = ""
                                            successMessage = ""

                                            try {
                                                if (pdfText.isBlank()) {
                                                    throw Exception(
                                                        "Please upload a PDF first."
                                                    )
                                                }

                                                val generated =
                                                    generateQuizFromBackend(
                                                        selectedPdfName,
                                                        pdfText,
                                                        selectedDifficulty
                                                    )

                                                saveGeneratedQuiz(generated)

                                                successMessage =
                                                    "Quiz generated and saved successfully!"

                                                startQuiz(generated)

                                            } catch (e: Exception) {
                                                errorMessage =
                                                    e.message
                                                        ?: "Quiz generation failed."
                                            } finally {
                                                isLoading = false
                                            }
                                        }
                                    },
                                    enabled = !isLoading &&
                                            pdfText.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Generate 20 Questions")
                                }

                                Text(
                                    "15 questions from PDF + 5 related questions"
                                )
                            }
                        }
                    }

                    item {
                        HorizontalDivider()

                        Text(
                            "Manual Quiz",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        OutlinedTextField(
                            value = manualQuestion,
                            onValueChange = {
                                manualQuestion = it
                            },
                            label = { Text("Question") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = manualA,
                            onValueChange = { manualA = it },
                            label = { Text("Option A") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = manualB,
                            onValueChange = { manualB = it },
                            label = { Text("Option B") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = manualC,
                            onValueChange = { manualC = it },
                            label = { Text("Option C") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = manualD,
                            onValueChange = { manualD = it },
                            label = { Text("Option D") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("Correct Answer")

                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("A", "B", "C", "D").forEach {
                                Row(
                                    verticalAlignment =
                                        Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = manualCorrect == it,
                                        onClick = {
                                            manualCorrect = it
                                        }
                                    )
                                    Text(it)
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (
                                    manualQuestion.isBlank() ||
                                    manualA.isBlank() ||
                                    manualB.isBlank() ||
                                    manualC.isBlank() ||
                                    manualD.isBlank()
                                ) {
                                    errorMessage =
                                        "Please fill all fields."
                                } else {
                                    scope.launch {
                                        try {
                                            quizRepository.insertQuiz(
                                                QuizEntity(
                                                    question = manualQuestion,
                                                    optionA = manualA,
                                                    optionB = manualB,
                                                    optionC = manualC,
                                                    optionD = manualD,
                                                    correctAnswer = manualCorrect
                                                )
                                            )

                                            manualQuestion = ""
                                            manualA = ""
                                            manualB = ""
                                            manualC = ""
                                            manualD = ""
                                            manualCorrect = "A"

                                            successMessage =
                                                "Manual question saved!"
                                            errorMessage = ""

                                        } catch (e: Exception) {
                                            errorMessage =
                                                e.message
                                                    ?: "Unable to save question."
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Manual Question")
                        }
                    }

                    item {
                        HorizontalDivider()

                        Text(
                            "Saved Manual Questions",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge
                        )

                        Button(
                            onClick = {
                                showSavedQuizzes = !showSavedQuizzes
                            }
                        ) {
                            Text(
                                if (showSavedQuizzes)
                                    "Hide Saved Questions"
                                else
                                    "View Saved Questions"
                            )
                        }
                    }

                    if (showSavedQuizzes) {
                        items(savedQuizzes) { quiz ->

                            Card(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Text(
                                        quiz.question,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Text("A. ${quiz.optionA}")
                                    Text("B. ${quiz.optionB}")
                                    Text("C. ${quiz.optionC}")
                                    Text("D. ${quiz.optionD}")

                                    Text("Correct: ${quiz.correctAnswer}")

                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                quizRepository.deleteQuiz(quiz)
                                            }
                                        }
                                    ) {
                                        Text("Delete")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        HorizontalDivider()

                        Text(
                            "Saved AI Quizzes",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    items(savedGeneratedQuizzes) { saved ->

                        Card(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Text(
                                    saved.pdfName,
                                    fontWeight = FontWeight.Bold
                                )

                                Text("Saved AI quiz")

                                Row {
                                    TextButton(
                                        onClick = {
                                            try {
                                                val array = JSONArray(
                                                    saved.questionsJson
                                                )

                                                val loaded =
                                                    parseAIQuestions(array)

                                                if (loaded.isEmpty()) {
                                                    throw Exception(
                                                        "No questions found."
                                                    )
                                                }

                                                startQuiz(loaded)

                                            } catch (e: Exception) {
                                                errorMessage =
                                                    e.message
                                                        ?: "Unable to open quiz."
                                            }
                                        }
                                    ) {
                                        Text("Play")
                                    }

                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                try {
                                                    generatedQuizRepository
                                                        .deleteGeneratedQuiz(saved)

                                                    successMessage =
                                                        "Quiz deleted successfully!"
                                                } catch (e: Exception) {
                                                    errorMessage =
                                                        "Unable to delete quiz."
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
