
package com.example.aistudymate.ui.chat
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.room.*
import com.example.aistudymate.data.local.ChatDao
import com.example.aistudymate.data.local.ChatEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val CHAT_URL = "http://10.0.2.2:5001/chat"

private data class ChatUiMessage(
    val text: String,
    val isUser: Boolean
)

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun ChatScreen(
    chatDao: ChatDao,
    onBack: () -> Unit,
    existingChatId: Int? = null
) {
    val messages = remember { mutableStateListOf<ChatUiMessage>() }
    var question by remember { mutableStateOf("") }
    var chatId by remember { mutableStateOf<Int?>(existingChatId) }
    var chatTitle by remember { mutableStateOf("New Chat") }
    var isLoading by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // Load previous chat
    LaunchedEffect(existingChatId) {
        messages.clear()
        chatId = existingChatId

        if (existingChatId != null) {
            val savedChat = chatDao.getChatById(existingChatId)

            if (savedChat != null) {
                chatTitle = savedChat.chatTitle

                try {
                    val jsonArray = JSONArray(savedChat.messagesJson)

                    for (i in 0 until jsonArray.length()) {
                        val item = jsonArray.getJSONObject(i)

                        val text = item.optString(
                            "text",
                            item.optString("message", item.optString("content", ""))
                        )

                        val sender = item.optString(
                            "sender",
                            item.optString("role", "")
                        )

                        val isUser = item.optBoolean(
                            "isUser",
                            sender.equals("user", ignoreCase = true)
                        )

                        if (text.isNotBlank()) {
                            messages.add(ChatUiMessage(text, isUser))
                        }
                    }
                } catch (e: Exception) {
                    messages.clear()
                }
            }
        }
    }

    // Save chat in Room
    suspend fun saveChat() {
        if (messages.isEmpty()) return

        val jsonArray = JSONArray()

        messages.forEach { message ->
            val item = JSONObject()
            item.put("text", message.text)
            item.put("isUser", message.isUser)
            jsonArray.put(item)
        }

        val firstQuestion = messages.firstOrNull { it.isUser }?.text ?: "New Chat"

        if (chatTitle == "New Chat") {
            chatTitle = firstQuestion.take(35)
        }

        val chat = ChatEntity(
            id = chatId ?: 0,
            chatTitle = chatTitle,
            messagesJson = jsonArray.toString(),
            updatedAt = System.currentTimeMillis()
        )

        if (chatId == null) {
            chatId = chatDao.insertChat(chat).toInt()
        } else {
            chatDao.updateChat(chat)
        }
    }

    // Send question to backend
    fun sendQuestion() {
        val userQuestion = question.trim()

        if (userQuestion.isEmpty() || isLoading) return

        question = ""
        messages.add(ChatUiMessage(userQuestion, true))
        isLoading = true

        scope.launch {
            try {
                saveChat()

                val answer = withContext(Dispatchers.IO) {
                    val connection = URL(CHAT_URL).openConnection()
                            as HttpURLConnection

                    try {
                        connection.requestMethod = "POST"
                        connection.connectTimeout = 15000
                        connection.readTimeout = 90000
                        connection.doOutput = true
                        connection.setRequestProperty(
                            "Content-Type",
                            "application/json; charset=UTF-8"
                        )
                        connection.setRequestProperty(
                            "Accept",
                            "application/json"
                        )

                        val requestJson = JSONObject()
                        requestJson.put("message", userQuestion)

                        connection.outputStream.use { output ->
                            output.write(
                                requestJson.toString().toByteArray(Charsets.UTF_8)
                            )
                        }

                        val status = connection.responseCode

                        val responseText = if (status in 200..299) {
                            connection.inputStream.bufferedReader().use {
                                it.readText()
                            }
                        } else {
                            connection.errorStream?.bufferedReader()?.use {
                                it.readText()
                            } ?: "Backend error: HTTP $status"
                        }

                        if (status !in 200..299) {
                            throw Exception(responseText)
                        }

                        val responseJson = JSONObject(responseText)
                        responseJson.optString(
                            "reply",
                            "Sorry, no answer received."
                        )
                    } finally {
                        connection.disconnect()
                    }
                }

                messages.add(ChatUiMessage(answer, false))
                saveChat()

            } catch (e: Exception) {
                android.util.Log.e(
                    "AI_CHAT_DEBUG",
                    "AI Chat connection failed",
                    e
                )

                messages.add(
                    ChatUiMessage(
                        "Unable to connect to AI. Please check that the backend server is running and try again.",
                        false
                    )
                )

                saveChat()
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(chatTitle) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("Back")
                    }
                }
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Ask your question...") },
                    enabled = !isLoading,
                    maxLines = 4
                )

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = { sendQuestion() },
                    enabled = question.isNotBlank() && !isLoading
                ) {
                    Text("Send")
                }
            }
        }
    ) { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(8.dp)
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages) { message ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (message.isUser) {
                            Arrangement.End
                        } else {
                            Arrangement.Start
                        }
                    ) {
                        Card(
                            modifier = Modifier.widthIn(max = 300.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (message.isUser) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                }
                            )
                        ) {
                            Text(
                                text = message.text,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (isLoading) {
                    item {
                        Text(
                            "AI is thinking...",
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        }
    }
}
