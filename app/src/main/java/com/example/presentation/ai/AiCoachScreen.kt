package com.example.presentation.ai

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.ai.AiCoachStatus
import com.example.ai.CoachMessage
import com.example.ai.getDebugAppCheckToken
import com.example.ai.saveDebugAppCheckToken
import com.example.presentation.MainViewModel
import com.example.ui.theme.EmeraldAmbientBackdrop
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.ErrorStateBanner
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GoldPro
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.RedInterrupted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiCoachScreen(
    viewModel: MainViewModel,
    onOpenProPaywall: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val messages by viewModel.coachMessages.collectAsStateWithLifecycle()
    val status by viewModel.coachStatus.collectAsStateWithLifecycle()
    val lastFailedPrompt by viewModel.lastFailedCoachPrompt.collectAsStateWithLifecycle()
    val todayStats by viewModel.todayStats.collectAsStateWithLifecycle()
    val plannerStats by viewModel.plannerStats.collectAsStateWithLifecycle()
    val progress by viewModel.forestProgress.collectAsStateWithLifecycle()
    val isProUnlocked by viewModel.isProUnlocked.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val isBusy = status is AiCoachStatus.Thinking || status is AiCoachStatus.Streaming
    var showLiveVoiceCall by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showLiveVoiceCall = true
        } else {
            Toast.makeText(context, "Microphone permission is required for Ekuu Live Voice.", Toast.LENGTH_SHORT).show()
        }
    }

    fun launchLiveVoiceCall() {
        if (!isProUnlocked) {
            onOpenProPaywall()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            showLiveVoiceCall = true
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length, status) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
        }
    }

    val quickPrompts = remember {
        listOf(
            "Add a study schedule & exam for me",
            "Prioritize my pending tasks",
            "Build a study schedule for today",
            "How should I prepare for upcoming exams?",
            "How do FoXus tree growth stages work?",
            "Explain active recall & spaced repetition"
        )
    }

    EmeraldAmbientBackdrop(modifier = modifier.testTag("ai_coach_screen")) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldElectric.copy(alpha = 0.2f))
                                    .border(1.dp, EmeraldBright.copy(alpha = 0.45f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = EmeraldBright,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Ekuu (Coach)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                val statusText = when (status) {
                                    is AiCoachStatus.Ready -> "Firebase Gemini • Grounded in your stats"
                                    is AiCoachStatus.Thinking -> "Analyzing your focus & planner data..."
                                    is AiCoachStatus.Streaming -> "Writing personalized guidance..."
                                    is AiCoachStatus.Error -> "Request failed — retry available"
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (status is AiCoachStatus.Error) RedInterrupted else EmeraldBright,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("ai_coach_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isProUnlocked) EmeraldBright.copy(alpha = 0.2f) else GoldPro.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, if (isProUnlocked) EmeraldBright else GoldPro),
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { launchLiveVoiceCall() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = "Live Voice Mode",
                                    tint = if (isProUnlocked) EmeraldBright else GoldPro,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isProUnlocked) "Voice Call" else "Voice PRO",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isProUnlocked) EmeraldBright else GoldPro
                                )
                            }
                        }
                        if (messages.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.clearCoachHistory() },
                                modifier = Modifier.testTag("clear_coach_history_button")
                            ) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear conversation")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = ObsidianSurface.copy(alpha = 0.92f)
                    )
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .imePadding()
                    .navigationBarsPadding()
            ) {
                // Grounded Real Context Strip (zero invented data)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0x99111D16),
                    border = BorderStroke(1.dp, GlassBorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    val todayMin = todayStats?.focusedMinutes ?: 0
                    Text(
                        text = "Live context: ${todayMin}m today • ${progress.currentStreakDays}d streak • ${plannerStats.pendingTasks} pending tasks • ${plannerStats.upcomingExamsCount} exams",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFB7C7BD),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }

                // Main Message Area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    if (messages.isEmpty() && status !is AiCoachStatus.Thinking) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            LiquidGlassCard(highlighted = true, cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(EmeraldElectric.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Psychology,
                                            contentDescription = null,
                                            tint = EmeraldBright,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Ekuu (Coach)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Hi, I'm Ekuu! Ask me to explain concepts, plan your studies, or directly add and update your Subjects, Chapters, Tasks, Classes/Schedules, and Exams.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            contentPadding = PaddingValues(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(messages, key = { "${it.id}_${it.isUser}_${it.isStreaming}" }) { msg ->
                                CoachBubble(message = msg)
                            }

                            if (status is AiCoachStatus.Thinking) {
                                item(key = "thinking_indicator") {
                                    ThinkingIndicatorBubble()
                                }
                            }
                        }
                    }
                }

                // Error Banner with Retry & Dismiss (never hides failures or fakes responses)
                val errStatus = status as? AiCoachStatus.Error
                if (errStatus != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ErrorStateBanner(message = errStatus.message)
                        if (errStatus.isAppCheckError) {
                            if (BuildConfig.DEBUG) {
                                AppCheckDebugSetupCard()
                            } else {
                                Text(
                                    text = "Sideloaded Release APK note: Play Integrity App Check only validates Google Play-installed builds. For direct APKs, open Firebase Console -> App Check -> Firebase AI Logic -> Unenforce (or test with FoXus-Latest-Debug.apk + registered debug token).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldPro
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (errStatus.isRetryable && !lastFailedPrompt.isNullOrBlank()) {
                                Button(
                                    onClick = { viewModel.retryLastCoachPrompt() },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldBright,
                                        contentColor = ObsidianInk
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("retry_coach_button")
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry", fontWeight = FontWeight.Bold)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0x22FFFFFF),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { viewModel.dismissCoachError() }
                            ) {
                                Text(
                                    text = "Dismiss",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }

                // Quick Prompt Suggestion Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickPrompts.forEach { prompt ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xCC132018),
                            border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(enabled = !isBusy) {
                                    viewModel.sendCoachPrompt(prompt)
                                }
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isBusy) Color(0xFF6B7770) else EmeraldBright,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // Input Composer Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Ask Ekuu (Coach)...", fontSize = 14.sp) },
                        singleLine = false,
                        maxLines = 3,
                        shape = RoundedCornerShape(22.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EmeraldBright,
                            unfocusedBorderColor = GlassBorderSubtle,
                            focusedContainerColor = Color(0xCC0E1812),
                            unfocusedContainerColor = Color(0xCC0E1812)
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (!isBusy && inputText.isNotBlank()) {
                                    viewModel.sendCoachPrompt(inputText)
                                    inputText = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("coach_input_field")
                    )

                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(
                                if (isProUnlocked) EmeraldElectric.copy(alpha = 0.22f) else GoldPro.copy(alpha = 0.22f)
                            )
                            .border(
                                1.dp,
                                if (isProUnlocked) EmeraldBright.copy(alpha = 0.6f) else GoldPro,
                                CircleShape
                            )
                            .clickable(enabled = !isBusy) { launchLiveVoiceCall() }
                            .testTag("coach_voice_mic_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = if (isProUnlocked) "Talk Live with Ekuu" else "Voice Call (PRO)",
                            tint = if (isProUnlocked) EmeraldBright else GoldPro,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    val canSend = !isBusy && inputText.isNotBlank()
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (canSend) EmeraldBright else Color(0x33FFFFFF))
                            .clickable(enabled = canSend) {
                                val textToSend = inputText
                                inputText = ""
                                viewModel.sendCoachPrompt(textToSend)
                            }
                            .testTag("coach_send_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send",
                            tint = if (canSend) ObsidianInk else Color(0xFF839088),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    if (showLiveVoiceCall) {
        EkuuLiveVoiceOverlay(
            viewModel = viewModel,
            onClose = { showLiveVoiceCall = false }
        )
    }
}

@Composable
private fun CoachBubble(message: CoachMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!message.isUser) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp, end = 8.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(EmeraldElectric.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = EmeraldBright,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(
                topStart = if (message.isUser) 18.dp else 6.dp,
                topEnd = if (message.isUser) 6.dp else 18.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp
            ),
            color = if (message.isUser) EmeraldElectric.copy(alpha = 0.22f) else Color(0xDD101B15),
            border = BorderStroke(
                1.dp,
                if (message.isUser) EmeraldBright.copy(alpha = 0.45f) else GlassBorderSubtle
            ),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (message.isStreaming) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Streaming response...",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldPro
                    )
                }
            }
        }
    }
}

@Composable
private fun ThinkingIndicatorBubble() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .padding(end = 8.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(EmeraldElectric.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = EmeraldBright,
                modifier = Modifier.size(15.dp)
            )
        }
        Surface(
            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
            color = Color(0xDD101B15),
            border = BorderStroke(1.dp, GlassBorderSubtle)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = EmeraldBright,
                    strokeWidth = 2.dp
                )
                Text(
                    text = "Ekuu is thinking through your study plan...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AppCheckDebugSetupCard() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var currentToken by remember { mutableStateOf(getDebugAppCheckToken(context).orEmpty()) }
    var copiedFeedback by remember { mutableStateOf(false) }
    var customTokenInput by remember { mutableStateOf("") }
    var savedRestartMessage by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xCC0E1913),
        border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Debug App Check Setup (gen-lang-client-0634175235)",
                style = MaterialTheme.typography.labelLarge,
                color = EmeraldBright,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Add this device token in Firebase Console -> App Check -> Apps -> com.aistudio.focusforest.urlfep -> Manage debug tokens (or unenforce App Check on Firebase AI Logic):",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFBAC8C0)
            )
            if (currentToken.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x99070F0A))
                        .border(1.dp, GlassBorderSubtle, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = currentToken,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = Color.White,
                        maxLines = 2,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = EmeraldBright.copy(alpha = 0.2f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                clipboard.setText(AnnotatedString(currentToken))
                                copiedFeedback = true
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy token",
                                tint = EmeraldBright,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (copiedFeedback) "Copied" else "Copy",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldBright,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = customTokenInput,
                    onValueChange = {
                        customTokenInput = it
                        savedRestartMessage = false
                    },
                    placeholder = { Text("Or paste Firebase Console token UUID", fontSize = 12.sp) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldBright,
                        unfocusedBorderColor = GlassBorderSubtle
                    ),
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (customTokenInput.isNotBlank()) EmeraldBright else Color(0x33FFFFFF),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = customTokenInput.isNotBlank()) {
                            if (saveDebugAppCheckToken(context, customTokenInput)) {
                                currentToken = customTokenInput.trim()
                                customTokenInput = ""
                                savedRestartMessage = true
                            }
                        }
                ) {
                    Text(
                        text = "Save",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (customTokenInput.isNotBlank()) ObsidianInk else Color(0xFF839088),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
            }
            if (savedRestartMessage) {
                Text(
                    text = "Debug token saved. Force-close and reopen FoXus once for Firebase App Check to use the new token.",
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldPro
                )
            }
        }
    }
}
