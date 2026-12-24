package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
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
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.ConnectionState
import com.example.ui.viewmodel.OllamaViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val useDynamicColors by viewModel.useDynamicColors.collectAsStateWithLifecycle()

    // Sheet states
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showModelSheet by remember { mutableStateOf(false) }
    var showSessionSheet by remember { mutableStateOf(false) }
    var showModelDropdown by remember { mutableStateOf(false) }
    var sessionToRename by remember { mutableStateOf<ChatSession?>(null) }
    var renameSessionTitle by remember { mutableStateOf("") }

    var activeTab by remember { mutableStateOf("Agent") }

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
        containerColor = if (isSystemInDarkTheme()) Color(0xFF121212) else Color(0xFFF5F5F5)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // 1. TOP CUSTOM BAR (Matches screenshot precisely)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Left side button: circular profile background with person icon
                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (isSystemInDarkTheme()) Color(0xFF1C1C1E) else Color.White)
                            .testTag("action_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Ollama Server Settings",
                            tint = if (isSystemInDarkTheme()) Color.White else Color.Black,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Center segmented control [ Tarefas | Agent ]
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isSystemInDarkTheme()) Color(0xFF1C1C1E) else Color(0xFFEFEFEF))
                            .padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Tarefas tab
                        val isTarefasSelected = activeTab == "Tarefas"
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (isTarefasSelected) {
                                        if (isSystemInDarkTheme()) Color(0xFF2C2C2E) else Color.White
                                    } else Color.Transparent
                                )
                                .clickable { activeTab = "Tarefas" }
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Tarefas",
                                fontSize = 14.sp,
                                fontWeight = if (isTarefasSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSystemInDarkTheme()) Color.White else Color.Black
                            )
                        }

                        // Agent tab
                        val isAgentSelected = activeTab == "Agent"
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (isAgentSelected) {
                                        if (isSystemInDarkTheme()) Color(0xFF2C2C2E) else Color.White
                                    } else Color.Transparent
                                )
                                .clickable { activeTab = "Agent" }
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Agent",
                                fontSize = 14.sp,
                                fontWeight = if (isAgentSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSystemInDarkTheme()) Color.White else Color.Black
                            )
                        }
                    }

                    // Right side button: circular options background with three dots
                    var showOptionsMenu by remember { mutableStateOf(false) }
                    Box {
                        IconButton(
                            onClick = { showOptionsMenu = true },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (isSystemInDarkTheme()) Color(0xFF1C1C1E) else Color.White)
                                .testTag("action_more_button")
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val dotColor = if (isSystemInDarkTheme()) Color.White else Color.Black
                                Box(modifier = Modifier.size(4.dp).background(dotColor, CircleShape))
                                Box(modifier = Modifier.size(4.dp).background(dotColor, CircleShape))
                                Box(modifier = Modifier.size(4.dp).background(dotColor, CircleShape))
                            }
                        }

                        DropdownMenu(
                            expanded = showOptionsMenu,
                            onDismissRequest = { showOptionsMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Download & Select Models") },
                                onClick = {
                                    showOptionsMenu = false
                                    showModelSheet = true
                                },
                                leadingIcon = { Icon(Icons.Default.Build, contentDescription = null) }
                            )
                            DropdownMenuItem(
                                text = { Text("Clear Current Chat") },
                                onClick = {
                                    showOptionsMenu = false
                                    viewModel.clearCurrentChat()
                                },
                                leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Configure Ollama Server") },
                                onClick = {
                                    showOptionsMenu = false
                                    showSettingsSheet = true
                                },
                                leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) }
                            )
                        }
                    }
                }

                // Active Model Selector Dropdown Component
                AnimatedVisibility(
                    visible = activeTab == "Agent",
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        viewModel.refreshModels()
                                        showModelDropdown = true
                                    }
                                    .testTag("model_selector_dropdown_trigger")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Face,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Column {
                                        Text(
                                            text = currentSession?.model?.substringAfterLast("/") ?: availableModels.firstOrNull()?.name?.substringAfterLast("/") ?: "Select Model",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = "Select Model Dropdown",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showModelDropdown,
                                onDismissRequest = { showModelDropdown = false },
                                modifier = Modifier
                                    .widthIn(min = 240.dp, max = 320.dp)
                                    .testTag("model_selector_dropdown_menu")
                            ) {
                                // Header with refresh action
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "AVAILABLE MODELS",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    IconButton(
                                        onClick = { viewModel.refreshModels() },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Refresh models list",
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                HorizontalDivider()

                                if (isFetchingModels) {
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.padding(vertical = 6.dp)
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text("Fetching models from Ollama...", fontSize = 13.sp)
                                            }
                                        },
                                        onClick = {}
                                    )
                                } else if (availableModels.isEmpty()) {
                                    DropdownMenuItem(
                                        text = {
                                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                                Text(
                                                    "No models found",
                                                    fontWeight = FontWeight.Medium,
                                                    fontSize = 13.sp,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                                Text(
                                                    "Check endpoint or pull a model",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        },
                                        onClick = { viewModel.refreshModels() }
                                    )
                                } else {
                                    availableModels.forEach { model ->
                                        val isCurrent = currentSession?.model == model.name
                                        DropdownMenuItem(
                                            text = {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = model.name.substringAfterLast("/"),
                                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                            fontSize = 13.sp,
                                                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = "Size: ${formatBytes(model.size ?: 0)} • ${model.details?.family ?: model.details?.format ?: "model"}",
                                                            fontSize = 11.sp,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    if (isCurrent) {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = "Active Model",
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            },
                                            onClick = {
                                                showModelDropdown = false
                                                viewModel.updateModel(model.name)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (currentSession != null) {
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
                }

                // MAIN CONTENT SWAP
                if (activeTab == "Tarefas") {
                    // --- TAREFAS/SESSIONS HISTORY SCREEN ---
                    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault()) }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Minhas Conversas & Tarefas",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${sessions.size} conversas guardadas localmente (Room DB)",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            FilledTonalButton(
                                onClick = {
                                    val defaultModel = availableModels.firstOrNull()?.name ?: "llama3.2:latest"
                                    viewModel.createNewSession(
                                        modelName = defaultModel,
                                        systemPrompt = "You are a helpful, respectful, and honest assistant.",
                                        temperature = 0.7f
                                    )
                                    activeTab = "Agent"
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("new_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "New Chat",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Novo Chat", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        if (sessions.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.List,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Text(
                                        text = "Nenhuma conversa gravada ainda.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 14.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Configura o servidor e inicia um chat para gravar na base de dados local!",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(sessions, key = { it.id }) { session ->
                                    val isSelected = currentSession?.id == session.id
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                viewModel.selectSession(session)
                                                activeTab = "Agent"
                                            }
                                            .testTag("session_card_${session.id}"),
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (isSelected) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                            }
                                        ),
                                        shape = RoundedCornerShape(16.dp),
                                        border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text(
                                                        text = session.title,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 15.sp,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1
                                                    )
                                                    if (isSelected) {
                                                        Surface(
                                                            shape = RoundedCornerShape(6.dp),
                                                            color = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.padding(horizontal = 2.dp)
                                                        ) {
                                                            Text(
                                                                text = "ATIVO",
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = MaterialTheme.colorScheme.onPrimary,
                                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }

                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    // Rename button
                                                    IconButton(
                                                        onClick = {
                                                            sessionToRename = session
                                                            renameSessionTitle = session.title
                                                        },
                                                        modifier = Modifier.size(30.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Edit,
                                                            contentDescription = "Rename Session",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }

                                                    // Delete button
                                                    IconButton(
                                                        onClick = { viewModel.deleteSession(session) },
                                                        modifier = Modifier.size(30.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Delete,
                                                            contentDescription = "Delete Session",
                                                            tint = MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(4.dp),
                                                        color = MaterialTheme.colorScheme.surface
                                                    ) {
                                                        Text(
                                                            text = session.model.substringAfterLast("/"),
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = dateFormat.format(Date(session.createdAt)),
                                                        fontSize = 11.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }

                                                TextButton(
                                                    onClick = {
                                                        viewModel.selectSession(session)
                                                        activeTab = "Agent"
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                    modifier = Modifier.height(28.dp).testTag("resume_session_${session.id}")
                                                ) {
                                                    Text("Continuar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                    Spacer(modifier = Modifier.width(2.dp))
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // --- ACTIVE AGENT CHAT FEED SCREEN ---
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        if (messages.isEmpty()) {
                            // Display beautiful onboarding-themed greeting (exact matches to screenshot)
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                item {
                                    // The primary incoming onboarding assistant bubble
                                    Surface(
                                        color = if (isSystemInDarkTheme()) Color(0xFF1C1C1E) else Color(0xFFEFEFEF),
                                        shape = RoundedCornerShape(20.dp),
                                        modifier = Modifier
                                            .fillMaxWidth(0.88f)
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(20.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Text(
                                                text = "👋 Olá, estou online.",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                color = if (isSystemInDarkTheme()) Color.White else Color.Black
                                            )

                                            Text(
                                                text = "Sou o seu agent pessoal com o meu próprio computador e memória — sempre ligado, sempre a aprender.\n\n" +
                                                        "Vamos começar pelo básico: dê-me um nome e diga-me no que gostaria que eu o ajudasse. Quanto mais me ensinar, melhor me torno.",
                                                fontSize = 15.sp,
                                                lineHeight = 22.sp,
                                                color = if (isSystemInDarkTheme()) Color(0xFFE5E5EA) else Color(0xFF1C1C1E)
                                            )
                                        }
                                    }
                                }

                                item {
                                    // Active configuration instructions
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 12.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (isSystemInDarkTheme()) Color(0xFF1C1C1E) else Color.White
                                        ),
                                        shape = RoundedCornerShape(20.dp),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(20.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Info,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = "Instruções de Configuração",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp
                                                )
                                            }

                                            val isConnected = availableModels.isNotEmpty()
                                            Text(
                                                text = if (isConnected) {
                                                    "✓ Servidor Ollama Conectado! Selecione um modelo clicando no botão '+' ou configure no menu de três pontos."
                                                } else {
                                                    "✗ Nenhum servidor ou modelo detetado. Clique no ícone do perfil à esquerda para configurar o seu servidor Ollama."
                                                },
                                                fontSize = 13.sp,
                                                color = if (isConnected) Color(0xFF10B981) else MaterialTheme.colorScheme.error
                                            )

                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Button(
                                                    onClick = { showSettingsSheet = true },
                                                    shape = RoundedCornerShape(12.dp),
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = MaterialTheme.colorScheme.primary
                                                    )
                                                ) {
                                                    Text("Configurar Servidor", fontSize = 12.sp)
                                                }

                                                OutlinedButton(
                                                    onClick = { showModelSheet = true },
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Text("Selecionar Modelo", fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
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

                    // Real-time Stop Generation Floating Chip
                    AnimatedVisibility(
                        visible = isSendingMessage,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Surface(
                                onClick = { viewModel.stopGeneration() },
                                shape = RoundedCornerShape(20.dp),
                                color = if (isSystemInDarkTheme()) Color(0xFF2C2C2E) else Color.White,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                                shadowElevation = 3.dp,
                                modifier = Modifier.testTag("stop_generation_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(MaterialTheme.colorScheme.error, CircleShape)
                                    )
                                    Text(
                                        text = "Parar Geração",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSystemInDarkTheme()) Color.White else Color.Black
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Stop generation",
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }

                    // FLOATING PILL MESSAGE INPUT (Matches screenshot precisely)
                    Row(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(28.dp))
                                .background(if (isSystemInDarkTheme()) Color(0xFF1C1C1E) else Color.White)
                                .border(
                                    width = 1.dp,
                                    color = if (isSystemInDarkTheme()) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.05f),
                                    shape = RoundedCornerShape(28.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left '+' button
                            IconButton(
                                onClick = { showModelSheet = true },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Select model",
                                    tint = if (isSystemInDarkTheme()) Color.White.copy(alpha = 0.7f) else Color.Black.copy(alpha = 0.6f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            // Input Text Field
                            TextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                placeholder = {
                                    Text(
                                        text = if (isSendingMessage) "Ollama a gerar resposta..." else "Enviar mensagem para Manus...",
                                        fontSize = 14.sp,
                                        color = if (isSystemInDarkTheme()) Color.White.copy(alpha = 0.4f) else Color.Black.copy(alpha = 0.35f)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("message_input"),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    disabledContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    disabledIndicatorColor = Color.Transparent,
                                    focusedTextColor = if (isSystemInDarkTheme()) Color.White else Color.Black,
                                    unfocusedTextColor = if (isSystemInDarkTheme()) Color.White else Color.Black
                                ),
                                maxLines = 4,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Send
                                ),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        if (inputText.isNotBlank() && !isSendingMessage && currentSession != null) {
                                            viewModel.sendMessage(inputText)
                                            inputText = ""
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                        }
                                    }
                                ),
                                enabled = !isSendingMessage && currentSession != null
                            )

                            // Right Side Action inside pill: Stop button while streaming, Send when has text, Microphone when empty
                            val hasText = inputText.isNotBlank()
                            IconButton(
                                onClick = {
                                    if (isSendingMessage) {
                                        viewModel.stopGeneration()
                                    } else if (hasText) {
                                        if (currentSession != null) {
                                            viewModel.sendMessage(inputText)
                                            inputText = ""
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                        }
                                    } else {
                                        // Fun speech activation trigger
                                        inputText = "Olá! Como posso ajudar-te hoje?"
                                    }
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("send_button"),
                                enabled = isSendingMessage || hasText || currentSession != null
                            ) {
                                if (isSendingMessage) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .background(
                                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.15f),
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .background(
                                                    color = MaterialTheme.colorScheme.error,
                                                    shape = RoundedCornerShape(2.dp)
                                                )
                                        )
                                    }
                                } else if (hasText) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Send Message",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    // Voice mic icon from screenshot using robust text emoji rendering
                                    Text(
                                        text = "🎙️",
                                        fontSize = 18.sp,
                                        modifier = Modifier.padding(2.dp)
                                    )
                                }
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
            themeMode = themeMode,
            useDynamicColors = useDynamicColors,
            onThemeModeChanged = { viewModel.setThemeMode(it) },
            onDynamicColorsChanged = { viewModel.setDynamicColors(it) },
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

    sessionToRename?.let { session ->
        AlertDialog(
            onDismissRequest = { sessionToRename = null },
            title = {
                Text("Renomear Conversa", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Altere o título da conversa guardada no Room:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = renameSessionTitle,
                        onValueChange = { renameSessionTitle = it },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rename_session_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (renameSessionTitle.isNotBlank()) {
                            viewModel.renameSession(session, renameSessionTitle)
                        }
                        sessionToRename = null
                    },
                    modifier = Modifier.testTag("confirm_rename_button")
                ) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { sessionToRename = null },
                    modifier = Modifier.testTag("cancel_rename_button")
                ) {
                    Text("Cancelar")
                }
            }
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
                        imageVector = Icons.AutoMirrored.Filled.Send,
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

// INDIVIDUAL CHAT BUBBLE COMPOSABLE WITH STATS & REAL-TIME STREAMING
@Composable
fun ChatBubbleItem(message: ChatMessage) {
    val isUser = message.role == "user"
    val isPending = message.isPending

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(0.88f),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
        ) {
            val isDark = isSystemInDarkTheme()
            val bubbleBg = if (isUser) {
                if (isDark) Color(0xFF2C2C2E) else Color.White
            } else {
                if (isDark) Color(0xFF1C1C1E) else Color(0xFFEFEFEF)
            }
            val bubbleTextColor = if (isDark) Color.White else Color(0xFF1D1B20)

            Surface(
                color = bubbleBg,
                shape = RoundedCornerShape(20.dp),
                border = if (isUser && !isDark) BorderStroke(0.5.dp, Color.Black.copy(alpha = 0.05f)) else null,
                modifier = Modifier.testTag(if (isUser) "user_message_bubble" else "assistant_message_bubble")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (message.content.isNotEmpty()) {
                        // Chat content text with Markdown support
                        MarkdownText(
                            text = message.content,
                            color = bubbleTextColor
                        )
                    }

                    // Stream thinking or typing indicator
                    if (isPending) {
                        if (message.content.isEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "A pensar...",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        } else {
                            // Blinking stream cursor trailing the text
                            val infiniteTransition = rememberInfiniteTransition(label = "cursor")
                            val cursorAlpha by infiniteTransition.animateFloat(
                                initialValue = 1f,
                                targetValue = 0.1f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(450, easing = LinearEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "cursorAlpha"
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 8.dp, height = 14.dp)
                                        .background(
                                            MaterialTheme.colorScheme.primary.copy(alpha = cursorAlpha),
                                            RoundedCornerShape(2.dp)
                                        )
                                )
                                Text(
                                    text = "a gerar...",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                                )
                            }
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
    themeMode: ThemeMode,
    useDynamicColors: Boolean,
    onThemeModeChanged: (ThemeMode) -> Unit,
    onDynamicColorsChanged: (Boolean) -> Unit,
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
                    text = "Ollama Settings",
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
                // 0. Global Theme & Material 3 Dynamic Colors
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Theme Icon",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "THEME & APPEARANCE",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            // Theme Mode Selector: Light, Dark, System
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                // Light Button
                                val isLight = themeMode == ThemeMode.LIGHT
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (isLight) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                        )
                                        .clickable { onThemeModeChanged(ThemeMode.LIGHT) }
                                        .padding(vertical = 8.dp)
                                        .testTag("theme_light_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = "Light",
                                            modifier = Modifier.size(14.dp),
                                            tint = if (isLight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Light",
                                            fontSize = 12.sp,
                                            fontWeight = if (isLight) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isLight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // Dark Button
                                val isDark = themeMode == ThemeMode.DARK
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (isDark) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                        )
                                        .clickable { onThemeModeChanged(ThemeMode.DARK) }
                                        .padding(vertical = 8.dp)
                                        .testTag("theme_dark_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = "Dark",
                                            modifier = Modifier.size(14.dp),
                                            tint = if (isDark) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Dark",
                                            fontSize = 12.sp,
                                            fontWeight = if (isDark) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isDark) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // System Button
                                val isSystem = themeMode == ThemeMode.SYSTEM
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (isSystem) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                        )
                                        .clickable { onThemeModeChanged(ThemeMode.SYSTEM) }
                                        .padding(vertical = 8.dp)
                                        .testTag("theme_system_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "System",
                                            modifier = Modifier.size(14.dp),
                                            tint = if (isSystem) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "System",
                                            fontSize = 12.sp,
                                            fontWeight = if (isSystem) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSystem) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            // Dynamic Colors Toggle Switch (Material You)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Dynamic Colors (Material 3)",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (useDynamicColors) "Dynamic wallpaper palette enabled (Android 12+)" else "App minimalist color palette",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Switch(
                                    checked = useDynamicColors,
                                    onCheckedChange = { onDynamicColorsChanged(it) },
                                    modifier = Modifier.testTag("dynamic_color_switch")
                                )
                            }
                        }
                    }
                }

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

// Custom Markdown rendering components
@Composable
fun MarkdownText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val codeBlockBg = if (isDark) Color(0xFF2C2C2E) else Color(0xFFF0F0F0)
    val inlineCodeBg = if (isDark) Color(0xFF3A3A3C) else Color(0xFFE5E5EA)

    val blocks = remember(text) { parseMarkdownBlocks(text) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.CodeBlock -> {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        color = codeBlockBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(0.5.dp, color.copy(alpha = 0.15f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            if (block.language.isNotBlank()) {
                                Text(
                                    text = block.language,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = color.copy(alpha = 0.5f),
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                            }
                            Text(
                                text = block.code,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                color = if (isDark) Color(0xFF9CDCFE) else Color(0xFF0969DA),
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
                is MarkdownBlock.Header -> {
                    Text(
                        text = parseInlineMarkdown(block.text, inlineCodeBg),
                        fontSize = when (block.level) {
                            1 -> 20.sp
                            2 -> 18.sp
                            else -> 16.sp
                        },
                        fontWeight = FontWeight.Bold,
                        color = color,
                        lineHeight = 24.sp,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    )
                }
                is MarkdownBlock.BulletItem -> {
                    Row(
                        modifier = Modifier.padding(start = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "•",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = color
                        )
                        Text(
                            text = parseInlineMarkdown(block.text, inlineCodeBg),
                            fontSize = 15.sp,
                            color = color,
                            lineHeight = 22.sp
                        )
                    }
                }
                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = parseInlineMarkdown(block.text, inlineCodeBg),
                        fontSize = 15.sp,
                        color = color,
                        lineHeight = 22.sp
                    )
                }
            }
        }
    }
}

sealed class MarkdownBlock {
    data class Paragraph(val text: String) : MarkdownBlock()
    data class Header(val text: String, val level: Int) : MarkdownBlock()
    data class BulletItem(val text: String) : MarkdownBlock()
    data class CodeBlock(val code: String, val language: String) : MarkdownBlock()
}

fun parseMarkdownBlocks(text: String): List<MarkdownBlock> {
    val blocks = mutableListOf<MarkdownBlock>()
    val lines = text.split("\n")
    var inCodeBlock = false
    val currentCode = StringBuilder()
    var codeLanguage = ""

    for (line in lines) {
        if (line.trimStart().startsWith("```")) {
            if (inCodeBlock) {
                // End code block
                blocks.add(MarkdownBlock.CodeBlock(currentCode.toString().trimEnd(), codeLanguage))
                currentCode.setLength(0)
                codeLanguage = ""
                inCodeBlock = false
            } else {
                // Start code block
                codeLanguage = line.trimStart().removePrefix("```").trim()
                inCodeBlock = true
            }
        } else if (inCodeBlock) {
            currentCode.append(line).append("\n")
        } else {
            val trimmedLine = line.trim()
            if (trimmedLine.isEmpty()) continue

            if (trimmedLine.startsWith("#")) {
                val level = trimmedLine.takeWhile { it == '#' }.length
                val headerText = trimmedLine.drop(level).trim()
                blocks.add(MarkdownBlock.Header(headerText, level))
            } else if (trimmedLine.startsWith("- ") || trimmedLine.startsWith("* ")) {
                val bulletText = trimmedLine.substring(2).trim()
                blocks.add(MarkdownBlock.BulletItem(bulletText))
            } else {
                blocks.add(MarkdownBlock.Paragraph(line))
            }
        }
    }

    if (inCodeBlock) {
        blocks.add(MarkdownBlock.CodeBlock(currentCode.toString().trimEnd(), codeLanguage))
    }

    return blocks
}

fun parseInlineMarkdown(text: String, inlineCodeBg: Color): androidx.compose.ui.text.AnnotatedString {
    return androidx.compose.ui.text.buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            when {
                // Bold-Italic (***text***)
                text.startsWith("***", i) && text.indexOf("***", i + 3) != -1 -> {
                    val end = text.indexOf("***", i + 3)
                    val content = text.substring(i + 3, end)
                    pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic))
                    append(content)
                    pop()
                    i = end + 3
                }
                // Bold (**text**)
                text.startsWith("**", i) && text.indexOf("**", i + 2) != -1 -> {
                    val end = text.indexOf("**", i + 2)
                    val content = text.substring(i + 2, end)
                    pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold))
                    append(content)
                    pop()
                    i = end + 2
                }
                // Italic (*text*)
                text.startsWith("*", i) && text.indexOf("*", i + 1) != -1 -> {
                    val end = text.indexOf("*", i + 1)
                    val content = text.substring(i + 1, end)
                    pushStyle(androidx.compose.ui.text.SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic))
                    append(content)
                    pop()
                    i = end + 1
                }
                // Italic (_text_)
                text.startsWith("_", i) && text.indexOf("_", i + 1) != -1 -> {
                    val end = text.indexOf("_", i + 1)
                    val content = text.substring(i + 1, end)
                    pushStyle(androidx.compose.ui.text.SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic))
                    append(content)
                    pop()
                    i = end + 1
                }
                // Inline Code (`code`)
                text.startsWith("`", i) && text.indexOf("`", i + 1) != -1 -> {
                    val end = text.indexOf("`", i + 1)
                    val content = text.substring(i + 1, end)
                    pushStyle(
                        androidx.compose.ui.text.SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = inlineCodeBg,
                            fontSize = 13.sp
                        )
                    )
                    append(content)
                    pop()
                    i = end + 1
                }
                else -> {
                    append(text[i])
                    i++
                }
            }
        }
    }
}
