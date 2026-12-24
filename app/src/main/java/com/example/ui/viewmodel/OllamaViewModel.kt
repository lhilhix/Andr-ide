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
import kotlinx.coroutines.Job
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

    private var activeGenerationJob: Job? = null
    private var currentAssistantMsgId: Int? = null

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

    // Global Theme & Material 3 Dynamic Colors State
    private val _themeMode = MutableStateFlow(com.example.ui.theme.ThemeMode.SYSTEM)
    val themeMode: StateFlow<com.example.ui.theme.ThemeMode> = _themeMode.asStateFlow()

    private val _useDynamicColors = MutableStateFlow(true)
    val useDynamicColors: StateFlow<Boolean> = _useDynamicColors.asStateFlow()

    fun setThemeMode(mode: com.example.ui.theme.ThemeMode) {
        _themeMode.value = mode
    }

    fun setDynamicColors(enabled: Boolean) {
        _useDynamicColors.value = enabled
    }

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
                        // Only sync from DB when not actively in the middle of streaming tokens
                        if (!_isSendingMessage.value) {
                            _messages.value = msgs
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

    fun updateModel(modelName: String) {
        val session = _currentSession.value
        if (session != null) {
            viewModelScope.launch {
                val updatedSession = session.copy(model = modelName)
                repository.updateSession(updatedSession)
                _currentSession.value = updatedSession
            }
        } else {
            createNewSession(
                modelName = modelName,
                systemPrompt = "You are a helpful, respectful, and honest assistant.",
                temperature = 0.7f
            )
        }
    }

    fun renameSession(session: ChatSession, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            val updated = session.copy(title = trimmed)
            repository.updateSession(updated)
            if (_currentSession.value?.id == session.id) {
                _currentSession.value = updated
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
    fun stopGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _isSendingMessage.value = false
        val msgId = currentAssistantMsgId ?: return
        viewModelScope.launch {
            val currentMsgs = _messages.value
            val pendingMsg = currentMsgs.firstOrNull { it.id == msgId }
            if (pendingMsg != null && pendingMsg.isPending) {
                val stoppedContent = if (pendingMsg.content.isNotBlank()) {
                    "${pendingMsg.content} ⏹️ *(Interrompido)*"
                } else {
                    "*(Geração cancelada)*"
                }
                val stoppedMsg = pendingMsg.copy(
                    content = stoppedContent,
                    isPending = false
                )
                repository.updateMessage(stoppedMsg)
                _messages.value = currentMsgs.map { if (it.id == msgId) stoppedMsg else it }
            }
            currentAssistantMsgId = null
        }
    }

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

        activeGenerationJob = viewModelScope.launch {
            // Auto update session title if still default
            if (session.title.startsWith("Chat with ") || session.title == "New Chat" || session.title.isBlank()) {
                val cleanTitle = content.trim().replace("\n", " ").take(36)
                val newTitle = if (content.trim().length > 36) "$cleanTitle..." else cleanTitle
                val updatedSession = session.copy(title = newTitle)
                repository.updateSession(updatedSession)
                _currentSession.value = updatedSession
            }

            // 1. Insert user message to DB and immediate in-memory state
            val userMessage = ChatMessage(
                sessionId = session.id,
                role = "user",
                content = content.trim()
            )
            val userMsgId = repository.insertMessage(userMessage).toInt()
            val persistedUserMsg = userMessage.copy(id = userMsgId)

            // 2. Fetch history for LLM request (up to 16 previous messages)
            val systemMsg = _messages.value.firstOrNull { it.role == "system" }
            val conversationalMsgs = _messages.value.filter { it.role != "system" && it.id != userMsgId }
            val limitedHistory = conversationalMsgs.takeLast(15).map {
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
            currentAssistantMsgId = assistantMsgId
            val persistedAssistantPlaceholder = assistantPlaceholder.copy(id = assistantMsgId)

            // Instant in-memory update so the UI immediately shows the user message and thinking dots
            _messages.value = _messages.value.filter { it.id != userMsgId && it.id != assistantMsgId } + listOf(persistedUserMsg, persistedAssistantPlaceholder)

            var fullReply = ""
            var startGenTime = 0L
            var lastDbSaveTime = System.currentTimeMillis()

            try {
                val request = OllamaChatRequest(
                    model = session.model,
                    messages = fullHistory,
                    stream = true,
                    options = OllamaChatOptions(
                        temperature = session.temperature,
                        num_predict = 4096
                    )
                )

                // Track stream progress in real time
                repository.chatStream(host, request).collect { chunk ->
                    if (startGenTime == 0L) {
                        startGenTime = System.currentTimeMillis()
                    }
                    val part = chunk.message?.content ?: ""
                    fullReply += part

                    // Instant in-memory update for 60/120fps UI streaming
                    val currentStreamingMsg = persistedAssistantPlaceholder.copy(
                        content = fullReply,
                        isPending = !chunk.done
                    )
                    _messages.value = _messages.value.map {
                        if (it.id == assistantMsgId) currentStreamingMsg else it
                    }

                    val now = System.currentTimeMillis()
                    // Periodic throttled DB save to prevent SQLite write lock contention
                    if (now - lastDbSaveTime > 600 || chunk.done) {
                        lastDbSaveTime = now
                        if (chunk.done) {
                            val evalCount = chunk.eval_count ?: 0
                            val evalDuration = chunk.eval_duration ?: 0L // ns
                            var tokensPerSec = 0.0
                            if (evalCount > 0 && evalDuration > 0) {
                                tokensPerSec = evalCount.toDouble() / (evalDuration.toDouble() / 1_000_000_000.0)
                            } else if (evalCount > 0 && startGenTime > 0) {
                                val elapsedSec = (now - startGenTime) / 1000.0
                                if (elapsedSec > 0) tokensPerSec = evalCount.toDouble() / elapsedSec
                            }

                            val finalMessage = persistedAssistantPlaceholder.copy(
                                content = fullReply,
                                isPending = false,
                                tokensPerSec = tokensPerSec,
                                evalCount = evalCount,
                                evalDuration = evalDuration / 1_000_000 // ms
                            )
                            repository.updateMessage(finalMessage)
                            _messages.value = _messages.value.map {
                                if (it.id == assistantMsgId) finalMessage else it
                            }
                        } else {
                            repository.updateMessage(currentStreamingMsg)
                        }
                    }
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                // Stopped by user
                val finalMessage = persistedAssistantPlaceholder.copy(
                    content = if (fullReply.isNotBlank()) "$fullReply ⏹️ *(Interrompido)*" else "*(Geração cancelada)*",
                    isPending = false
                )
                repository.updateMessage(finalMessage)
                _messages.value = _messages.value.map {
                    if (it.id == assistantMsgId) finalMessage else it
                }
            } catch (e: Exception) {
                // On error, mark the pending message as no longer pending and append error details
                val errorMessage = if (fullReply.isNotEmpty()) {
                    "$fullReply\n\n⚠️ [Geração interrompida: ${e.localizedMessage}]"
                } else {
                    "⚠️ [Erro ao gerar resposta: ${e.localizedMessage}]"
                }
                val failedMessage = persistedAssistantPlaceholder.copy(
                    content = errorMessage,
                    isPending = false
                )
                repository.updateMessage(failedMessage)
                _messages.value = _messages.value.map {
                    if (it.id == assistantMsgId) failedMessage else it
                }
                _sendError.value = e.localizedMessage
            } finally {
                _isSendingMessage.value = false
                currentAssistantMsgId = null
                activeGenerationJob = null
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
