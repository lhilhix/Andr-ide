package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.api.OllamaChatMessage
import com.example.data.api.OllamaChatOptions
import com.example.data.api.OllamaChatRequest
import com.example.data.db.ChatMessage
import com.example.data.db.ChatSession
import com.example.data.db.OllamaHost
import com.example.data.repository.OllamaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class ConnectionState {
    object Idle : ConnectionState()
    object Testing : ConnectionState()
    data class Success(val message: String) : ConnectionState()
    data class Error(val message: String) : ConnectionState()
}

class OllamaViewModel(private val repository: OllamaRepository) : ViewModel() {

    // Hosts State
    val hosts: StateFlow<List<OllamaHost>> = repository.allHosts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeHost = MutableStateFlow<OllamaHost?>(null)
    val activeHost: StateFlow<OllamaHost?> = _activeHost.asStateFlow()

    private val _connectionStatus = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
    val connectionStatus: StateFlow<ConnectionState> = _connectionStatus.asStateFlow()

    // Sessions State
    val sessions: StateFlow<List<ChatSession>> = repository.allSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentSession = MutableStateFlow<ChatSession?>(null)
    val currentSession: StateFlow<ChatSession?> = _currentSession.asStateFlow()

    // Messages State
    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    // Models State
    private val _availableModels = MutableStateFlow<List<com.example.data.api.OllamaModel>>(emptyList())
    val availableModels: StateFlow<List<com.example.data.api.OllamaModel>> = _availableModels.asStateFlow()

    private val _isFetchingModels = MutableStateFlow(false)
    val isFetchingModels: StateFlow<Boolean> = _isFetchingModels.asStateFlow()

    private val _modelsError = MutableStateFlow<String?>(null)
    val modelsError: StateFlow<String?> = _modelsError.asStateFlow()

    // Pull State
    private val _pullingModelName = MutableStateFlow<String?>(null)
    val pullingModelName: StateFlow<String?> = _pullingModelName.asStateFlow()

    private val _pullProgress = MutableStateFlow<Float?>(null)
    val pullProgress: StateFlow<Float?> = _pullProgress.asStateFlow()

    private val _pullStatus = MutableStateFlow<String?>(null)
    val pullStatus: StateFlow<String?> = _pullStatus.asStateFlow()

    // Chat Sending State
    private val _isSendingMessage = MutableStateFlow(false)
    val isSendingMessage: StateFlow<Boolean> = _isSendingMessage.asStateFlow()

    private val _sendError = MutableStateFlow<String?>(null)
    val sendError: StateFlow<String?> = _sendError.asStateFlow()

    init {
        // Load default host and seed if empty
        viewModelScope.launch {
            repository.allHosts.collectLatest { hostList ->
                if (hostList.isEmpty()) {
                    // Seed standard developer default hosts
                    val localHost = OllamaHost(
                        name = "Local Host (Emulator Link)",
                        url = "http://10.0.2.2:11434",
                        isDefault = true
                    )
                    val wifiHost = OllamaHost(
                        name = "Local PC via IP",
                        url = "http://192.168.1.100:11434",
                        isDefault = false
                    )
                    repository.insertHost(localHost)
                    repository.insertHost(wifiHost)
                } else {
                    val default = hostList.find { it.isDefault } ?: hostList.first()
                    _activeHost.value = default
                    fetchModelsForHost(default)
                }
            }
        }

        // Keep messages in sync with active session
        viewModelScope.launch {
            _currentSession.collectLatest { session ->
                if (session != null) {
                    repository.getMessagesForSession(session.id).collectLatest { msgs ->
                        val systemMsg = msgs.firstOrNull { it.role == "system" }
                        val conversationalMsgs = msgs.filter { it.role != "system" }
                        val limitedConversational = conversationalMsgs.takeLast(10)
                        _messages.value = if (systemMsg != null) {
                            listOf(systemMsg) + limitedConversational
                        } else {
                            limitedConversational
                        }
                    }
                } else {
                    _messages.value = emptyList()
                }
            }
        }

        // Select the most recent session if none selected
        viewModelScope.launch {
            repository.allSessions.collectLatest { sessionList ->
                if (_currentSession.value == null && sessionList.isNotEmpty()) {
                    _currentSession.value = sessionList.first()
                }
            }
        }
    }

    // Host actions
    fun addHost(name: String, url: String, headerName: String?, headerValue: String?) {
        viewModelScope.launch {
            val formattedUrl = url.trim()
            val host = OllamaHost(
                name = name.trim().ifEmpty { "Ollama Cloud Source" },
                url = formattedUrl,
                headerName = headerName?.trim()?.ifEmpty { null },
                headerValue = headerValue?.trim()?.ifEmpty { null }
            )
            repository.insertHost(host)
        }
    }

    fun deleteHost(host: OllamaHost) {
        viewModelScope.launch {
            repository.deleteHost(host)
            if (_activeHost.value?.id == host.id) {
                _activeHost.value = null
            }
        }
    }

    fun selectHost(host: OllamaHost) {
        viewModelScope.launch {
            repository.setDefaultHost(host.id)
            _activeHost.value = host
            fetchModelsForHost(host)
        }
    }

    fun testConnection(host: OllamaHost) {
        viewModelScope.launch {
            _connectionStatus.value = ConnectionState.Testing
            try {
                val models = withContext(Dispatchers.IO) {
                    repository.getModels(host)
                }
                _connectionStatus.value = ConnectionState.Success(
                    "Connected successfully! Found ${models.size} available models."
                )
            } catch (e: Exception) {
                _connectionStatus.value = ConnectionState.Error(
                    e.localizedMessage ?: "Failed to reach Ollama endpoint. Check URL/Auth credentials."
                )
            }
        }
    }

    fun clearConnectionStatus() {
        _connectionStatus.value = ConnectionState.Idle
    }

    // Fetch Models
    fun refreshModels() {
        val host = _activeHost.value
        if (host != null) {
            fetchModelsForHost(host)
        } else {
            _modelsError.value = "No active host selected."
        }
    }

    private fun fetchModelsForHost(host: OllamaHost) {
        viewModelScope.launch {
            _isFetchingModels.value = true
            _modelsError.value = null
            try {
                val models = withContext(Dispatchers.IO) {
                    repository.getModels(host)
                }
                _availableModels.value = models
            } catch (e: Exception) {
                _modelsError.value = e.localizedMessage ?: "Failed to list models."
                _availableModels.value = emptyList()
            } finally {
                _isFetchingModels.value = false
            }
        }
    }

    // Pull Model
    fun pullModel(modelName: String) {
        val host = _activeHost.value ?: return
        if (modelName.isBlank()) return

        viewModelScope.launch {
            _pullingModelName.value = modelName
            _pullProgress.value = 0f
            _pullStatus.value = "Starting pull request..."
            try {
                repository.pullModel(host, modelName.trim()).collect { update ->
                    _pullStatus.value = update.status ?: "Pulling..."
                    if (update.total != null && update.completed != null && update.total > 0) {
                        _pullProgress.value = update.completed.toFloat() / update.total.toFloat()
                    }
                }
                _pullStatus.value = "Successfully pulled $modelName!"
                _pullProgress.value = 1.0f
                fetchModelsForHost(host)
            } catch (e: Exception) {
                _pullStatus.value = "Error: ${e.localizedMessage ?: "Pull failed"}"
                _pullProgress.value = null
            } finally {
                // Keep the success/error message on screen for 4 seconds, then clear
                kotlinx.coroutines.delay(4000)
                _pullingModelName.value = null
                _pullProgress.value = null
                _pullStatus.value = null
            }
        }
    }

    // Sessions actions
    fun createNewSession(modelName: String, systemPrompt: String, temperature: Float) {
        viewModelScope.launch {
            val session = ChatSession(
                title = "Chat with ${modelName.substringAfterLast("/")}",
                model = modelName,
                systemPrompt = systemPrompt.ifBlank { "You are a helpful assistant." },
                temperature = temperature
            )
            val sessionId = repository.insertSession(session)
            val fullSession = session.copy(id = sessionId.toInt())
            _currentSession.value = fullSession

            // If system prompt is specified, seed it as a message
            if (systemPrompt.isNotBlank()) {
                val systemMessage = ChatMessage(
                    sessionId = sessionId.toInt(),
                    role = "system",
                    content = systemPrompt
                )
                repository.insertMessage(systemMessage)
            }
        }
    }

    fun deleteSession(session: ChatSession) {
        viewModelScope.launch {
            repository.deleteSession(session)
            if (_currentSession.value?.id == session.id) {
                _currentSession.value = null
            }
        }
    }

    fun selectSession(session: ChatSession) {
        _currentSession.value = session
    }

    // Messages actions
    fun sendMessage(content: String) {
        val host = _activeHost.value
        val session = _currentSession.value

        if (host == null) {
            _sendError.value = "Cannot send message: No active host configured."
            return
        }
        if (session == null) {
            _sendError.value = "Cannot send message: Create a chat session first."
            return
        }
        if (content.isBlank()) return

        _isSendingMessage.value = true
        _sendError.value = null

        viewModelScope.launch {
            // 1. Insert user message to DB
            val userMessage = ChatMessage(
                sessionId = session.id,
                role = "user",
                content = content.trim()
            )
            repository.insertMessage(userMessage)

            // 2. Fetch all messages for context (system + history)
            // Retrieve actual DB messages to prepare payload, limited to at most the last 10 messages
            val systemMsg = _messages.value.firstOrNull { it.role == "system" }
            val conversationalMsgs = _messages.value.filter { it.role != "system" && !(it.role == "user" && it.content == content.trim()) }
            val limitedHistory = conversationalMsgs.takeLast(9).map {
                OllamaChatMessage(role = it.role, content = it.content)
            }
            val fullHistory = if (systemMsg != null) {
                listOf(OllamaChatMessage(role = "system", content = systemMsg.content)) + limitedHistory + OllamaChatMessage(role = "user", content = content.trim())
            } else {
                limitedHistory + OllamaChatMessage(role = "user", content = content.trim())
            }

            // 3. Create a pending assistant response message
            val assistantPlaceholder = ChatMessage(
                sessionId = session.id,
                role = "assistant",
                content = "",
                isPending = true
            )
            val assistantMsgId = repository.insertMessage(assistantPlaceholder).toInt()

            var fullReply = ""
            var startGenTime = 0L

            try {
                val request = OllamaChatRequest(
                    model = session.model,
                    messages = fullHistory,
                    stream = true,
                    options = OllamaChatOptions(
                        temperature = session.temperature,
                        num_predict = 2048
                    )
                )

                // Track stream progress
                repository.chatStream(host, request).collect { chunk ->
                    if (startGenTime == 0L) {
                        startGenTime = System.currentTimeMillis()
                    }
                    val part = chunk.message?.content ?: ""
                    fullReply += part

                    // Update DB with partial text
                    val updated = assistantPlaceholder.copy(
                        id = assistantMsgId,
                        content = fullReply,
                        isPending = true
                    )
                    repository.updateMessage(updated)

                    // On final completed chunk, update statistics
                    if (chunk.done) {
                        val evalCount = chunk.eval_count ?: 0
                        val evalDuration = chunk.eval_duration ?: 0L // in nanoseconds
                        val totalDuration = chunk.total_duration ?: 0L

                        var tokensPerSec = 0.0
                        if (evalCount > 0 && evalDuration > 0) {
                            tokensPerSec = evalCount.toDouble() / (evalDuration.toDouble() / 1_000_000_000.0)
                        }

                        val finalMessage = assistantPlaceholder.copy(
                            id = assistantMsgId,
                            content = fullReply,
                            isPending = false,
                            tokensPerSec = tokensPerSec,
                            evalCount = evalCount,
                            evalDuration = evalDuration / 1_000_000 // ms
                        )
                        repository.updateMessage(finalMessage)
                    }
                }
            } catch (e: Exception) {
                // On error, mark the pending message as no longer pending and append the error details
                val errorMessage = if (fullReply.isNotEmpty()) {
                    "$fullReply\n\n[Generation Interrupted: ${e.localizedMessage}]"
                } else {
                    "[Error generating response: ${e.localizedMessage}]"
                }
                val failedMessage = assistantPlaceholder.copy(
                    id = assistantMsgId,
                    content = errorMessage,
                    isPending = false
                )
                repository.updateMessage(failedMessage)
                _sendError.value = e.localizedMessage
            } finally {
                _isSendingMessage.value = false
            }
        }
    }

    fun clearCurrentChat() {
        val session = _currentSession.value ?: return
        viewModelScope.launch {
            repository.deleteMessagesForSession(session.id)
            // Re-seed system prompt if present
            if (session.systemPrompt.isNotBlank()) {
                val systemMessage = ChatMessage(
                    sessionId = session.id,
                    role = "system",
                    content = session.systemPrompt
                )
                repository.insertMessage(systemMessage)
            }
        }
    }
}

class OllamaViewModelFactory(private val repository: OllamaRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(OllamaViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return OllamaViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
