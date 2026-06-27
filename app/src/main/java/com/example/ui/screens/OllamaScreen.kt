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
    var showHostSheet by remember { mutableStateOf(false) }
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
                        onClick = { showHostSheet = true },
                        modifier = Modifier.testTag("action_hosts_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = "Cloud Host Configurations",
                            tint = if (activeHost != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { showModelSheet = true },
                        modifier = Modifier.testTag("action_models_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Models and Setup"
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
                            onConfigureEndpoint = { showHostSheet = true },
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
    if (showHostSheet) {
        HostManagerSheet(
            hosts = hosts,
            activeHost = activeHost,
            connectionStatus = connectionStatus,
            onAddHost = { n, u, hn, hv -> viewModel.addHost(n, u, hn, hv) },
            onDeleteHost = { h -> viewModel.deleteHost(h) },
            onSelectHost = { h -> viewModel.selectHost(h) },
            onTestConnection = { h -> viewModel.testConnection(h) },
            onDismiss = {
                viewModel.clearConnectionStatus()
                showHostSheet = false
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

// 1. HOST CONFIGURATION SHEET (DIALOG FORM)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostManagerSheet(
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

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        title = {
            Text("Endpoints & Cloud Hosts", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Saved Hosts List
                Text("Saved Cloud Hosts:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(8.dp)),
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(hosts) { host ->
                        val isActive = activeHost?.id == host.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else Color.Transparent,
                                    RoundedCornerShape(6.dp)
                                )
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectHost(host) }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = host.name,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (isActive) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("[Active]", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(host.url, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = { onTestConnection(host) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Test Connection",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteHost(host) },
                                    modifier = Modifier.size(24.dp),
                                    enabled = hosts.size > 1 // Keep at least one host
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Host",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                // Add New Host Section
                Text("Add Cloud Endpoint:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Friendly Name") },
                        modifier = Modifier.fillMaxWidth().testTag("host_name_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Base URL (e.g. RunPod, Tunnels)") },
                        placeholder = { Text("https://my-cloud-ollama.com") },
                        modifier = Modifier.fillMaxWidth().testTag("host_url_input"),
                        singleLine = true
                    )

                    // Optional Header (Key) details
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = headerName,
                            onValueChange = { headerName = it },
                            label = { Text("Header Key (Opt)") },
                            placeholder = { Text("Authorization") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = headerValue,
                            onValueChange = { headerValue = it },
                            label = { Text("Header Value (Opt)") },
                            placeholder = { Text("Bearer sk-...") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }

                    Button(
                        onClick = {
                            if (url.isNotBlank()) {
                                onAddHost(name, url, headerName, headerValue)
                                name = ""
                                url = ""
                                headerName = ""
                                headerValue = ""
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.End)
                            .testTag("add_host_submit"),
                        enabled = url.isNotBlank()
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add Icon", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Endpoint", fontSize = 13.sp)
                    }
                }

                // Connection test feedback area
                AnimatedVisibility(visible = connectionStatus != ConnectionState.Idle) {
                    Surface(
                        color = when (connectionStatus) {
                            is ConnectionState.Testing -> MaterialTheme.colorScheme.surfaceVariant
                            is ConnectionState.Success -> Color(0xFFD1FAE5)
                            is ConnectionState.Error -> MaterialTheme.colorScheme.errorContainer
                            else -> Color.Transparent
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when (connectionStatus) {
                                is ConnectionState.Testing -> {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Text("Testing connection...", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                is ConnectionState.Success -> {
                                    Icon(imageVector = Icons.Default.Check, contentDescription = "Success", tint = Color(0xFF065F46), modifier = Modifier.size(18.dp))
                                    Text(connectionStatus.message, fontSize = 12.sp, color = Color(0xFF065F46))
                                }
                                is ConnectionState.Error -> {
                                    Icon(imageVector = Icons.Default.Warning, contentDescription = "Error", tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                                    Text(connectionStatus.message, fontSize = 12.sp, color = MaterialTheme.colorScheme.onErrorContainer)
                                }
                                else -> {}
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("close_host_dialog")) {
                Text("Close")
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
