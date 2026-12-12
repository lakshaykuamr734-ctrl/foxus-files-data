package com.example.presentation.focus

import android.speech.tts.TextToSpeech
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.presentation.MainViewModel
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GoldPro
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.PureWhiteCta
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun LiveSessionTutorOverlay(
    viewModel: MainViewModel,
    initialTopic: String,
    remainingSeconds: Long,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var topicInput by remember(initialTopic) {
        mutableStateOf(initialTopic.ifBlank { "Class 12 / Exam Core Chapter" })
    }
    var activeTab by remember { mutableIntStateOf(0) } // 0: Teach Me, 1: Active Quiz, 2: Quick Doubt
    var lessonOutput by remember { mutableStateOf<String?>(null) }
    var isStreaming by remember { mutableStateOf(false) }
    var doubtInput by remember { mutableStateOf("") }
    var quizCards by remember {
        mutableStateOf(buildOfflineActiveRecallCards(topicInput))
    }
    var revealedCardIndices by remember { mutableStateOf(setOf<Int>()) }
    var isSpeaking by remember { mutableStateOf(false) }
    var activeStreamJob by remember { mutableStateOf<Job?>(null) }

    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var holder: TextToSpeech? = null
        holder = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                holder?.language = Locale("en", "IN")
                holder?.setPitch(1.12f)
                holder?.setSpeechRate(1.03f)
                ttsReady = true
            }
        }
        holder
    }

    DisposableEffect(Unit) {
        onDispose {
            activeStreamJob?.cancel()
            runCatching {
                tts.stop()
                tts.shutdown()
            }
        }
    }

    fun speakText(content: String) {
        if (!ttsReady || content.isBlank()) return
        val clean = content.replace("*", "").replace("#", "").trim()
        tts.speak(clean.take(3500), TextToSpeech.QUEUE_FLUSH, null, "tutor_tts")
        isSpeaking = true
    }

    fun stopSpeaking() {
        runCatching { tts.stop() }
        isSpeaking = false
    }

    fun requestTutorLesson(customPrompt: String) {
        activeStreamJob?.cancel()
        stopSpeaking()
        isStreaming = true
        lessonOutput = ""
        val remainingMin = (remainingSeconds / 60L).coerceAtLeast(1L)
        activeStreamJob = scope.launch {
            val sb = StringBuilder()
            try {
                viewModel.streamVoiceOnlyTurn(customPrompt, emptyList()).collect { chunk ->
                    sb.append(chunk)
                    lessonOutput = sb.toString()
                }
                if (sb.isBlank()) {
                    lessonOutput = buildOfflineStudyBlueprint(topicInput, remainingMin)
                }
            } catch (_: Exception) {
                // Guarantee immediate useful study blueprint even if App Check/network isn't verified yet!
                lessonOutput = buildOfflineStudyBlueprint(topicInput, remainingMin)
            } finally {
                isStreaming = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF5050A07))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar with active focus clock intact
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(GoldPro.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = GoldPro, modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text("Live Focus AI Tutor", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 17.sp)
                        Text(
                            text = "Timer running: ${formatRemainingTime(remainingSeconds)} left · Tree safe",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldBright
                        )
                    }
                }
                IconButton(onClick = {
                    stopSpeaking()
                    onClose()
                }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Back to Timer", tint = Color.White)
                }
            }

            // Topic / Chapter Selector Field
            OutlinedTextField(
                value = topicInput,
                onValueChange = { topicInput = it },
                label = { Text("Current Class / Subject / Chapter") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = EmeraldBright,
                    unfocusedBorderColor = GlassBorderSubtle
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // 3 Mode Tabs: Teach Me | Quick Quiz | Ask Doubt
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple(0, "Teach Me", Icons.Rounded.MenuBook),
                    Triple(1, "Recall Quiz", Icons.Rounded.Quiz),
                    Triple(2, "Ask Doubt", Icons.Rounded.RecordVoiceOver)
                ).forEach { (idx, label, icon) ->
                    val selected = activeTab == idx
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) EmeraldBright else Color(0xFF121B15),
                        border = BorderStroke(1.dp, if (selected) EmeraldElectric else GlassBorderSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { activeTab = idx }
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) ObsidianInk else EmeraldBright,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) ObsidianInk else Color.White
                            )
                        }
                    }
                }
            }

            // Content Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeTab) {
                    0 -> {
                        Button(
                            onClick = {
                                val rem = (remainingSeconds / 60L).coerceAtLeast(1L)
                                requestTutorLesson(
                                    "You are my live study tutor right now inside a $rem-minute focus session on '$topicInput'. " +
                                        "Teach the core concept clearly from basics using Feynman intuition, key formulas/points, 1 quick solved example, and a 2-step recall check at the end."
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Start Guided Lesson on This Topic", fontWeight = FontWeight.Bold)
                        }

                        if (isStreaming && lessonOutput.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = EmeraldBright, strokeWidth = 2.dp)
                                Text("Preparing your live lesson...", color = EmeraldBright, style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        val displayLesson = lessonOutput ?: buildOfflineStudyBlueprint(topicInput, (remainingSeconds / 60L).coerceAtLeast(1L))
                        LiquidGlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (lessonOutput == null) "Instant Study Blueprint" else "Ekuu Live Tutor Notes",
                                        fontWeight = FontWeight.Bold,
                                        color = GoldPro
                                    )
                                    OutlinedButton(
                                        onClick = { if (isSpeaking) stopSpeaking() else speakText(displayLesson) },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.RecordVoiceOver,
                                            contentDescription = null,
                                            tint = EmeraldBright,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (isSpeaking) "Mute" else "Listen", fontSize = 11.sp, color = EmeraldBright)
                                    }
                                }
                                Text(
                                    text = displayLesson,
                                    color = Color(0xFFE5EFE9),
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp)
                                )
                            }
                        }
                    }

                    1 -> {
                        OutlinedButton(
                            onClick = {
                                revealedCardIndices = emptySet()
                                quizCards = buildOfflineActiveRecallCards(topicInput)
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Refresh Active Recall Cards for \"$topicInput\"", fontWeight = FontWeight.Bold, color = EmeraldBright)
                        }

                        quizCards.forEachIndexed { idx, (q, a) ->
                            val revealed = idx in revealedCardIndices
                            LiquidGlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            revealedCardIndices = if (revealed) revealedCardIndices - idx else revealedCardIndices + idx
                                        }
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Q${idx + 1}. $q", fontWeight = FontWeight.Bold, color = Color.White)
                                    if (revealed) {
                                        Text(a, color = EmeraldBright, style = MaterialTheme.typography.bodySmall)
                                    } else {
                                        Text("Tap card to reveal answer framework", color = Color(0xFF91A097), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = doubtInput,
                                onValueChange = { doubtInput = it },
                                label = { Text("Ask any doubt on $topicInput...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    val q = doubtInput.trim()
                                    if (q.isNotBlank()) {
                                        doubtInput = ""
                                        requestTutorLesson("Inside my live study session on '$topicInput', answer this doubt concisely with an example: $q")
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.Send, contentDescription = "Ask Tutor", tint = EmeraldBright)
                            }
                        }
                        lessonOutput?.let { ans ->
                            LiquidGlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Tutor Answer", fontWeight = FontWeight.Bold, color = EmeraldBright)
                                        OutlinedButton(onClick = { if (isSpeaking) stopSpeaking() else speakText(ans) }) {
                                            Text(if (isSpeaking) "Mute" else "Read Aloud", fontSize = 11.sp)
                                        }
                                    }
                                    Text(ans, color = Color(0xFFE7F0EA), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildOfflineStudyBlueprint(topic: String, remainingMinutes: Long): String {
    val clean = topic.ifBlank { "Selected Chapter" }
    val step1 = (remainingMinutes * 0.45f).toInt().coerceAtLeast(1)
    val step2 = (remainingMinutes * 0.35f).toInt().coerceAtLeast(1)
    val step3 = (remainingMinutes - step1 - step2).coerceAtLeast(1)
    return """
        Live Focus Plan for "$clean" (${remainingMinutes}m left):

        1. Core Concept First (${step1}m):
        Read definitions + main derivation/logic once carefully without highlighting everything. Ask: "Could I explain why this works in 3 simple lines?"

        2. Worked Problems / Recall (${step2}m):
        Close the book/notes and solve 2–3 key questions or write formulas from memory cleanly.

        3. Exam Trap Check (${step3}m):
        Verify every mistake, unit conversion, or edge condition right before the timer completes!
    """.trimIndent()
}

private fun buildOfflineActiveRecallCards(topic: String): List<Pair<String, String>> {
    val clean = topic.ifBlank { "this topic" }
    return listOf(
        "What is the #1 core principle behind $clean — and how would you explain it to a beginner in 20 seconds?" to
            "Speak or jot down the definition + cause-and-effect in plain words without looking at your textbook.",
        "Which 2 formulas, exceptions, or rules in $clean are tested most often in exams?" to
            "Write them cleanly from memory now, check exact units/conditions, and circle whichever part you hesitated on.",
        "If an exam question twists the usual inputs for $clean, what assumption changes first?" to
            "Trace the limiting case (zero, maximum, or opposite sign) to catch trick MCQ/numerical options fast."
    )
}
