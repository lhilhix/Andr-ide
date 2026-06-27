package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.ChatMessage
import com.example.data.db.ChatSession
import com.example.data.db.OllamaHost
import com.example.ui.viewmodel.ConnectionState
import com.example.ui.viewmodel.OllamaViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OllamaScreen(
    viewModel: OllamaViewModel,
    modifier: Modifier = Modifier
) {
    val hosts by viewModel.hosts.collectAsStateWithLifecycle()
    val activeHost by viewModel.activeHost.collectAsStateWithLifecycle()
    val connectionStatus by viewModel.connectionStatus.collectAsStateWithLifecycle()

    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val currentSession by viewModel.currentSession.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()

    val availableModels by viewModel.availableModels.collectAsStateWithLifecycle()
    val isFetchingModels by viewModel.isFetchingModels.collectAsStateWithLifecycle()
    val modelsError by viewModel.modelsError.collectAsStateWithLifecycle()

    val pullingModelName by viewModel.pullingModelName.collectAsStateWithLifecycle()
    val pullProgress by viewModel.pullProgress.collectAsStateWithLifecycle()
    val pullStatus by viewModel.pullStatus.collectAsStateWithLifecycle()

    val isSendingMessage by viewModel.isSendingMessage.collectAsStateWithLifecycle()
    val sendError by viewModel.sendError.collectAsStateWithLifecycle()

    // Sheet states
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showModelSheet by remember { mutableStateOf(false) }
    var showSessionSheet by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var inputText by remember { mutableStateOf("") }

    // Scroll to bottom on new message
    LaunchedEffect(messages.size, messages.lastOrNull()?.content?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Ollama Cloud",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.SansSerif
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Online/Offline status light
                            val isConnected = availableModels.isNotEmpty()
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(
                                        if (isConnected) Color(0xFF10B981) else Color(0xFFEF4444),
                                        CircleShape
                                    )
                            )
                            Text(
                                text = activeHost?.let {
                                    val shortUrl = it.url.removePrefix("http://").removePrefix("https://").substringBefore(":")
                                    "${it.name} ($shortUrl)"
                                } ?: "No Host Connected",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier.testTag("action_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Ollama Server Settings",
                            tint = if (activeHost != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { showModelSheet = true },
                        modifier = Modifier.testTag("action_models_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = "Download & Select Models"
                        )
                    }
                    IconButton(
                        onClick = { showSessionSheet = true },
                        modifier = Modifier.testTag("action_sessions_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.List,
                            contentDescription = "Saved Chat Histories"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // Active Model Indicator bar
                AnimatedVisibility(
                    visible = currentSession != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Model: ${currentSession?.model ?: "None selected"}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            fontFamily = FontFamily.Monospace
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Temp: ${currentSession?.temperature ?: 0.7f}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Clear Session logs",
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { viewModel.clearCurrentChat() }
                                    .testTag("clear_chat_button"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Main Message Feed
                if (messages.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        AmbientEmptyState(
                            activeHost = activeHost,
                            currentSession = currentSession,
                            availableModels = availableModels,
                            onConfigureEndpoint = { showSettingsSheet = true },
                            onSelectModel = { showModelSheet = true }
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(messages) { msg ->
                            if (msg.role != "system") {
                                ChatBubbleItem(message = msg)
                            }
                        }
                    }
                }

                // Error Indicator
                AnimatedVisibility(visible = sendError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Error icon",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = sendError ?: "",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Message Input Dock
                Surface(
                    tonalElevation = 8.dp,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(12.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("Ask your cloud model...") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("message_input"),
                            shape = RoundedCornerShape(24.dp),
                            colors = TextFieldDefaults.colors(
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                disabledIndicatorColor = Color.Transparent
                            ),
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Send
                            ),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (inputText.isNotBlank() && !isSendingMessage) {
                                        viewModel.sendMessage(inputText)
                                        inputText = ""
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    }
                                }
                            ),
                            enabled = !isSendingMessage && currentSession != null
                        )

                        FloatingActionButton(
                            onClick = {
                                if (inputText.isNotBlank() && !isSendingMessage) {
                                    viewModel.sendMessage(inputText)
                                    inputText = ""
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                }
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("send_button"),
                            elevation = FloatingActionButtonDefaults.elevation(0.dp)
                        ) {
                            if (isSendingMessage) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Send,
                                    contentDescription = "Send Message",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Live model pulling indicator overlay
            pullingModelName?.let { modelName ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable(enabled = false) {},
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .padding(16.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Build,
                                contentDescription = "Pulling icon",
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Pulling: $modelName",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            pullProgress?.let { progress ->
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                                Text(
                                    text = "${(progress * 100).toInt()}% downloaded",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = FontFamily.Monospace
                                )
                            } ?: run {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                            Text(
                                text = pullStatus ?: "Initializing remote request...",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }

    // BOTTOM SHEETS / SIDE PANELS (Organized as Dialogs or Sheets inside screen structure)
    if (showSettingsSheet) {
        OllamaSettingsPanel(
            hosts = hosts,
            activeHost = activeHost,
            connectionStatus = connectionStatus,
            onAddHost = { n, u, hn, hv -> viewModel.addHost(n, u, hn, hv) },
            onDeleteHost = { h -> viewModel.deleteHost(h) },
            onSelectHost = { h -> viewModel.selectHost(h) },
            onTestConnection = { h -> viewModel.testConnection(h) },
            onDismiss = {
                viewModel.clearConnectionStatus()
                showSettingsSheet = false
            }
        )
    }

    if (showModelSheet) {
        ModelManagerSheet(
            availableModels = availableModels,
            isFetching = isFetchingModels,
            fetchError = modelsError,
            currentSession = currentSession,
            onRefresh = { viewModel.refreshModels() },
            onPullModel = { name -> viewModel.pullModel(name) },
            onSelectModel = { name ->
                viewModel.createNewSession(
                    modelName = name,
                    systemPrompt = currentSession?.systemPrompt ?: "You are a helpful, respectful, and honest assistant.",
                    temperature = currentSession?.temperature ?: 0.7f
                )
                showModelSheet = false
            },
            onDismiss = { showModelSheet = false }
        )
    }

    if (showSessionSheet) {
        SessionManagerSheet(
            sessions = sessions,
            currentSession = currentSession,
            onSelectSession = { s ->
                viewModel.selectSession(s)
                showSessionSheet = false
            },
            onDeleteSession = { s -> viewModel.deleteSession(s) },
            onDismiss = { showSessionSheet = false }
        )
    }
}

// AMBIENT GLOW EMPTY STATE COMPOSABLE
@Composable
fun AmbientEmptyState(
    activeHost: OllamaHost?,
    currentSession: ChatSession?,
    availableModels: List<com.example.data.api.OllamaModel>,
    onConfigureEndpoint: () -> Unit,
    onSelectModel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ambient")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val primaryColor = MaterialTheme.colorScheme.primary
        val secondaryColor = MaterialTheme.colorScheme.secondary

        Box(
            modifier = Modifier
                .size(200.dp)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = 0.2f * pulse),
                                Color.Transparent
                            ),
                            center = center,
                            radius = size.width * 0.7f
                        )
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(100.dp)) {
                // Draws a neat futuristic circuit or network constellation
                drawCircle(
                    color = primaryColor.copy(alpha = 0.8f),
                    radius = 8.dp.toPx(),
                    center = center
                )
                val points = listOf(
                    Offset(-30.dp.toPx(), -25.dp.toPx()),
                    Offset(35.dp.toPx(), -15.dp.toPx()),
                    Offset(-20.dp.toPx(), 35.dp.toPx()),
                    Offset(25.dp.toPx(), 25.dp.toPx())
                )
                points.forEach { pt ->
                    drawLine(
                        color = primaryColor.copy(alpha = 0.3f),
                        start = center,
                        end = center + pt,
                        strokeWidth = 2.dp.toPx()
                    )
                    drawCircle(
                        color = secondaryColor.copy(alpha = 0.7f),
                        radius = 4.dp.toPx(),
                        center = center + pt
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Cloud Ollama Hub",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Your responsive interface to custom endpoints and cloud LLM infrastructure.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp
        )

        Spacer(modifier = Modifier.height(28.dp))

        // Onboarding steps
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Step 1
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val isConfigured = activeHost != null
                    Icon(
                        imageVector = if (isConfigured) Icons.Default.Check else Icons.Default.Build,
                        contentDescription = "Cloud Host Status",
                        tint = if (isConfigured) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "1. Setup Host",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isConfigured) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = activeHost?.let { "Using: ${it.url}" } ?: "Configure cloud endpoint and auth keys",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!isConfigured) {
                        Button(
                            onClick = onConfigureEndpoint,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("Setup", fontSize = 11.sp)
                        }
                    }
                }

                // Step 2
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val hasModels = availableModels.isNotEmpty()
                    Icon(
                        imageVector = if (hasModels) Icons.Default.Check else Icons.Default.Settings,
                        contentDescription = "Models Status",
                        tint = if (hasModels) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "2. Pull / Select Model",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (hasModels) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (hasModels) "Active model: ${currentSession?.model ?: "None selected"}" else "Fetch models list or pull from registry",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (activeHost != null && !hasModels) {
                        Button(
                            onClick = onSelectModel,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("Get Models", fontSize = 11.sp)
                        }
                    }
                }

                // Step 3
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val chatReady = activeHost != null && currentSession != null
                    Icon(
                        imageVector = Icons.Default.Send,
                        contentDescription = "Chat status",
                        tint = if (chatReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "3. Begin Chat",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (chatReady) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                        Text(
                            text = if (chatReady) "Type your prompt in the box below!" else "Awaiting setup steps to complete.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

// INDIVIDUAL CHAT BUBBLE COMPOSABLE WITH STATS
@Composable
fun ChatBubbleItem(message: ChatMessage) {
    val isUser = message.role == "user"
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(0.85f),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
        ) {
            Surface(
                color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                tonalElevation = if (isUser) 0.dp else 2.dp,
                shape = RoundedCornerShape(
                    topStart = 16.dp,
                    topEnd = 16.dp,
                    bottomStart = if (isUser) 16.dp else 4.dp,
                    bottomEnd = if (isUser) 4.dp else 16.dp
                ),
                border = if (isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.testTag(if (isUser) "user_message_bubble" else "assistant_message_bubble")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Chat content text
                    Text(
                        text = message.content,
                        fontSize = 14.sp,
                        color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        lineHeight = 20.sp
                    )

                    // Stream thinking indicator
                    if (message.isPending && message.content.isEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            val infiniteTransition = rememberInfiniteTransition(label = "dots")
                            val offset1 by infiniteTransition.animateFloat(
                                initialValue = 0f,
                                targetValue = -6.dp.value,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(400, easing = LinearEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "dot1"
                            )
                            val offset2 by infiniteTransition.animateFloat(
                                initialValue = 0f,
                                targetValue = -6.dp.value,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(400, delayMillis = 150, easing = LinearEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "dot2"
                            )
                            val offset3 by infiniteTransition.animateFloat(
                                initialValue = 0f,
                                targetValue = -6.dp.value,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(400, delayMillis = 300, easing = LinearEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "dot3"
                            )

                            Box(modifier = Modifier.size(6.dp).offset(y = offset1.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                            Box(modifier = Modifier.size(6.dp).offset(y = offset2.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                            Box(modifier = Modifier.size(6.dp).offset(y = offset3.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                        }
                    }
                }
            }

            // Stats row (if assistant and evaluation details available)
            if (!isUser && !message.isPending && message.evalCount > 0) {
                val tps = String.format("%.1f", message.tokensPerSec)
                val seconds = String.format("%.1f", message.evalDuration.toDouble() / 1000.0)
                Text(
                    text = "⚡ $tps tok/s | ${message.evalCount} tokens | ${seconds}s",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
            }
        }
    }
}

// 1. OLLAMA SETTINGS PANEL (COMPREHENSIVE CONFIGURATION DASHBOARD)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OllamaSettingsPanel(
    hosts: List<OllamaHost>,
    activeHost: OllamaHost?,
    connectionStatus: ConnectionState,
    onAddHost: (name: String, url: String, headerName: String?, headerValue: String?) -> Unit,
    onDeleteHost: (OllamaHost) -> Unit,
    onSelectHost: (OllamaHost) -> Unit,
    onTestConnection: (OllamaHost) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var headerName by remember { mutableStateOf("") }
    var headerValue by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Ollama Server Settings",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Active Host and Status Area
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "ACTIVE SERVER",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = activeHost?.name ?: "No server selected",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = activeHost?.url ?: "Configure a local/remote endpoint below",
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            activeHost?.let { host ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onTestConnection(host) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.height(32.dp).testTag("test_active_connection_btn"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Test Connection",
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Test Ping", fontSize = 11.sp)
                                    }

                                    // Display small inline connection feedback
                                    if (connectionStatus != ConnectionState.Idle) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    when (connectionStatus) {
                                                        is ConnectionState.Testing -> MaterialTheme.colorScheme.surfaceVariant
                                                        is ConnectionState.Success -> Color(0xFFD1FAE5)
                                                        is ConnectionState.Error -> MaterialTheme.colorScheme.errorContainer
                                                        else -> Color.Transparent
                                                    }
                                                )
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                when (connectionStatus) {
                                                    is ConnectionState.Testing -> {
                                                        CircularProgressIndicator(modifier = Modifier.size(10.dp), strokeWidth = 1.5.dp)
                                                        Text("Testing...", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    is ConnectionState.Success -> {
                                                        Icon(Icons.Default.Check, contentDescription = "OK", tint = Color(0xFF065F46), modifier = Modifier.size(12.dp))
                                                        Text("Online", fontSize = 10.sp, color = Color(0xFF065F46), fontWeight = FontWeight.Bold)
                                                    }
                                                    is ConnectionState.Error -> {
                                                        Icon(Icons.Default.Warning, contentDescription = "Error", tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(12.dp))
                                                        Text("Offline", fontSize = 10.sp, color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.Bold)
                                                    }
                                                    else -> {}
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Presets Quick Select
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "OLLAMA BASE URL PRESETS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Emulator Preset
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        url = "http://10.0.2.2:11434"
                                        name = "Local PC (Emulator)"
                                    },
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Default.Home, contentDescription = "Emulator", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Emulator Host", fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("10.0.2.2", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            // Localhost Preset
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        url = "http://127.0.0.1:11434"
                                        name = "Ollama (Direct On-Device)"
                                    },
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Default.Build, contentDescription = "On Device", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.secondary)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("On-Device Local", fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("127.0.0.1", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            // Lan/Cloud Preset
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        url = "http://192.168.1."
                                        name = "Home LAN Server"
                                    },
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "LAN IP", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.tertiary)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("LAN Server IP", fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("192.168.x.x", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                // 3. Custom Input Form
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "CONFIGURE CUSTOM INSTANCE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Friendly Name (e.g. My PC Ollama)") },
                            modifier = Modifier.fillMaxWidth().testTag("host_name_input"),
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp)
                        )

                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            label = { Text("Ollama Base URL") },
                            placeholder = { Text("http://10.0.2.2:11434") },
                            modifier = Modifier.fillMaxWidth().testTag("host_url_input"),
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                        )

                        // Expandable Advanced Header configurations
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { showAdvanced = !showAdvanced }
                                .padding(vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (showAdvanced) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = "Toggle Advanced Headers",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Advanced Headers / Authorization Keys",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        AnimatedVisibility(visible = showAdvanced) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = headerName,
                                    onValueChange = { headerName = it },
                                    label = { Text("Header Key") },
                                    placeholder = { Text("Authorization") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                OutlinedTextField(
                                    value = headerValue,
                                    onValueChange = { headerValue = it },
                                    label = { Text("Header Value") },
                                    placeholder = { Text("Bearer sk-...") },
                                    modifier = Modifier.weight(1.3f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (url.isNotBlank()) {
                                    val finalName = name.ifBlank {
                                        val hostPart = url.substringAfter("://").substringBefore("/")
                                        "Ollama Server ($hostPart)"
                                    }
                                    onAddHost(finalName, url.trim(), headerName, headerValue)
                                    name = ""
                                    url = ""
                                    headerName = ""
                                    headerValue = ""
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("add_host_submit"),
                            enabled = url.isNotBlank(),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = "Add Icon", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Server Endpoint", fontSize = 13.sp)
                        }
                    }
                }

                // 4. Saved Connections Registry
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "SAVED SERVER ENDPOINTS (${hosts.size})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (hosts.isEmpty()) {
                            Text(
                                "No custom endpoints saved yet.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                                    .padding(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                hosts.forEach { host ->
                                    val isActive = activeHost?.id == host.id
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else Color.Transparent
                                            )
                                            .clickable { onSelectHost(host) }
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = host.name,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                )
                                                if (isActive) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .background(Color(0xFF10B981), CircleShape)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = host.url,
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(
                                                onClick = { onTestConnection(host) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Refresh,
                                                    contentDescription = "Test connection",
                                                    modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(
                                                onClick = { onDeleteHost(host) },
                                                modifier = Modifier.size(28.dp),
                                                enabled = hosts.size > 1 // Retain at least one
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Delete configuration",
                                                    modifier = Modifier.size(16.dp),
                                                    tint = if (hosts.size > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Connection Troubleshooting Quick-Guide
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = "Connection Help",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "Troubleshooting Local Host Connections",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "1. Windows/Mac Setup: By default, local Ollama listens only to requests from the same computer (localhost). To let your Android app connect, you must bind Ollama to all interfaces.\n" +
                                        "  • Windows: Exit Ollama tray. Open cmd and run:\n" +
                                        "    set OLLAMA_HOST=0.0.0.0\n" +
                                        "    ollama serve\n" +
                                        "  • Mac/Linux: Stop Ollama service. In Terminal run:\n" +
                                        "    OLLAMA_HOST=0.0.0.0 ollama serve\n" +
                                        "2. Emulator Connection: Use the IP preset 10.0.2.2. It maps directly to your development host machine's port 11434.",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("close_settings_dialog")) {
                Text("Close Settings")
            }
        }
    )
}

// 2. MODEL CONFIGURATION & REGISTRY SHEET (DIALOG FORM)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelManagerSheet(
    availableModels: List<com.example.data.api.OllamaModel>,
    isFetching: Boolean,
    fetchError: String?,
    currentSession: ChatSession?,
    onRefresh: () -> Unit,
    onPullModel: (String) -> Unit,
    onSelectModel: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var modelToPull by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Select & Download Models", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("refresh_models_button")) {
                    if (isFetching) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh available model inventory")
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Pull a new model from Ollama Registry
                Text("Download (Pull) from Ollama:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = modelToPull,
                        onValueChange = { modelToPull = it },
                        placeholder = { Text("e.g. gemma2:2b, llama3.2") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pull_model_input"),
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            if (modelToPull.isNotBlank()) {
                                onPullModel(modelToPull)
                                modelToPull = ""
                            }
                        },
                        enabled = modelToPull.isNotBlank(),
                        modifier = Modifier.testTag("pull_model_submit")
                    ) {
                        Text("Pull", fontSize = 12.sp)
                    }
                }

                // Models inventory listing
                Text("Installed Models on Host:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                if (availableModels.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = fetchError ?: "No models found. Try checking host connection or pull a model.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(8.dp)),
                        contentPadding = PaddingValues(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(availableModels) { model ->
                            val isSelected = currentSession?.model == model.name
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else Color.Transparent,
                                        RoundedCornerShape(6.dp)
                                    )
                                    .clickable { onSelectModel(model.name) }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = model.name,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    // Details subtitle (size, family)
                                    val sizeStr = model.size?.let { formatBytes(it) } ?: ""
                                    val familyStr = model.details?.family ?: ""
                                    val paramSize = model.details?.parameter_size ?: ""
                                    Text(
                                        text = "${sizeStr} | family: ${familyStr} | params: ${paramSize}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected Model",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("close_models_dialog")) {
                Text("Close")
            }
        }
    )
}

// Helper to format file sizes
fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
    return String.format("%.1f %s", bytes / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
}

// 3. SESSION HISTORY MANAGER SHEET (DIALOG FORM)
@Composable
fun SessionManagerSheet(
    sessions: List<ChatSession>,
    currentSession: ChatSession?,
    onSelectSession: (ChatSession) -> Unit,
    onDeleteSession: (ChatSession) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        title = {
            Text("Saved Chat Histories", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (sessions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No saved chat histories yet.\nPull a model and type a prompt to begin!",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(8.dp)),
                        contentPadding = PaddingValues(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(sessions) { session ->
                            val isSelected = currentSession?.id == session.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else Color.Transparent,
                                        RoundedCornerShape(6.dp)
                                    )
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onSelectSession(session) }
                                ) {
                                    Text(
                                        text = session.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Model: ${session.model.substringAfterLast("/")}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                IconButton(
                                    onClick = { onDeleteSession(session) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Session Log",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("close_sessions_dialog")) {
                Text("Close")
            }
        }
    )
}
