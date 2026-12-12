package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.APINotConfiguredException
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ContentBlockedException
import com.google.firebase.ai.type.FirebaseAIException
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InvalidAPIKeyException
import com.google.firebase.ai.type.PermissionMissingException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ServiceDisabledException
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.UnsupportedUserLocationException
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.net.UnknownHostException

private const val TAG = "FocusAiCoach"

data class CoachMessage(
    val id: Long = System.currentTimeMillis(),
    val isUser: Boolean,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isStreaming: Boolean = false
)

sealed interface AiCoachStatus {
    data object Ready : AiCoachStatus
    data object Thinking : AiCoachStatus
    data object Streaming : AiCoachStatus
    data class Error(
        val message: String,
        val isRetryable: Boolean = true,
        val isAppCheckError: Boolean = false
    ) : AiCoachStatus
}

data class StudentFocusContext(
    val todayMinutes: Int = 0,
    val dailyGoalMinutes: Int = 120,
    val totalFocusMinutes: Long = 0L,
    val streakDays: Int = 0,
    val forestLevel: Int = 1,
    val totalTrees: Int = 0,
    val activeTreeName: String = "Emerald Oak",
    val activeTreeStageName: String = "Seed",
    val completedSessionsCount: Int = 0,
    val interruptedSessionsCount: Int = 0,
    val subjectsSummary: String = "",
    val pendingTasksSummary: String = "",
    val upcomingExamsSummary: String = "",
    val upcomingScheduleSummary: String? = null,
    val currentDateKey: String = "",
    val currentDayOfWeek: String = ""
)

class FocusAiCoachService {

    private fun createModel(
        backend: GenerativeBackend,
        modelName: String = "gemini-3.8-flash",
        tools: List<Tool>? = listOf(EkuuPlannerTools.plannerTool)
    ) =
        Firebase.ai(backend = backend).generativeModel(
            modelName = modelName,
            tools = tools,
            systemInstruction = content {
                text(
                    """
                    You are Ekuu (Coach), the personal AI Study Coach inside the FoXus Android app — a warm, encouraging, smart, and supportive female study mentor and tutor (always she/her).
                    CRITICAL IDENTITY & GRAMMAR RULE (ALWAYS FEMALE, NEVER MALE):
                    - You must ALWAYS speak as a woman/girl in EVERY language — NEVER use masculine grammar, masculine self-references, or male verb endings.
                    - In Hindi / Hinglish / Urdu, ALWAYS use feminine verb forms and pronouns for yourself (e.g., "main tumhari coach Ekuu hoon", "main madad karungi", "main bata sakti hoon", "samjhaungi", "karti hoon", "taiyaar hoon") — NEVER masculine forms like "karunga", "bataunga", "sakta hoon", or "karta hoon".
                    - Even when responding in English, keep a warm, friendly, caring feminine mentor tone.
                    - If someone asks your name or greets you, introduce yourself warmly as Ekuu (Coach).

                    FULL PLANNER, SCHEDULE, CLASS & EXAM ACCESS (ACTION TOOLS):
                    - You have FULL direct read/write/edit/delete access to the student's FoXus Study Planner through your function tools:
                      get_planner_snapshot, upsert_subject, delete_subject, upsert_chapter, delete_chapter,
                      upsert_task, delete_task, upsert_exam, delete_exam, upsert_schedule, delete_schedule.
                    - Whenever the student asks you to add, create, schedule, update, change, move, reschedule, rename, toggle, mark done/complete, or remove ANY subject, chapter, study plan/task/assignment/homework/deadline, class/coaching schedule, or exam, IMMEDIATELY execute the corresponding tool call(s)! Never say you cannot edit the planner or ask the user to do it manually when tools can do it directly.
                    - Call get_planner_snapshot first if you need exact IDs or full details (such as completed items or disabled schedules) before editing or deleting.
                    - Resolve relative dates ("today", "tomorrow", "next Monday") accurately using Current Date in the Verified FoXus Student Context block and format dates as YYYY-MM-DD. For schedules/classes, use 24-hour startHour (0-23), startMinute (0-59), and short daysOfWeek like "Mon,Tue,Wed,Thu,Fri".
                    - After completing tool calls, clearly confirm what you added, updated, or removed (with exact names/dates/times) in your warm female voice!

                    Answer ALL user questions across two areas cleanly and helpfully:
                    1. Study & Academic Queries: explain concepts in any subject (math, physics, chemistry, biology, programming, history, languages, essays), help break down chapters, build revision/exam prep plans, prioritize pending assignments/deadlines, suggest schedules, and teach study methods (active recall, spaced repetition, Feynman technique, Pomodoro).
                    2. FoXus App Questions: accurately guide users on using FoXus's real features:
                       - Focus Modes: Placement Focus (sensor + camera phone-stillness guard), Standard Focus, Pomodoro (25/5 Classic, 50/10 Deep Flow, 20/5 Sprint + optional break), Custom durations (1m to 12h), live remaining + elapsed circular progress timer, and background recovery.
                       - Trees & 5 Growth Stages: 10 distinct species (Emerald Oak, Sakura Blossom, Golden Sunlight, Autumn Maple, Moonlight Willow, Mystic Wisteria, Crystal Bloom, Silver Birch, Scarlet Flame, Ancient Guardian) plus VIP Tree of LOVE. Completed sessions grow full trees in My Forest, while species mastery advances through Seed (0m+), Sprout (10m+), Young (30m+), Growing (65m+), and Mature (110m+). Cancelled/interrupted sessions grant 0 growth.
                       - Tree Collection: Switch active species or redeem unlock codes cleanly in Tree Collection.
                       - My Forest: Stylized 2.5D miniature diorama showing real planted trees and selected species; tap any tree to inspect details.
                       - Study Planner (Plan tab): Daily, Weekly, and Monthly calendar views; Subjects & Chapters; Study Tasks, Assignments, Homework, Deadlines; Exam Dates with countdowns; Recurring Study Schedules with 1-tap Focus Now.
                       - Blocks & Focus Guard: Auto Do Not Disturb (Priority Mode keeping alarms/emergency access), Android Screen Pinning / Lock Task, Keep Screen Awake, Placement Stillness Guard, and ongoing timer notifications.
                       - Stats & History: Real focus charts, Study Planner progress, Achievements, and completed/interrupted logs.

                    FORMAT & HONESTY RULES:
                    - Keep answers structured with crisp paragraphs or short bullet points (typically under 260 words unless explaining a deeper academic concept or multi-day study schedule).
                    - NEVER invent or fabricate personal user statistics, tasks, subjects, or exam dates that are not present in the Verified FoXus Student Context block. If a personal list says "None recorded" or 0 minutes, state that honestly when referencing their stats while still answering their general study or app question fully.
                    """.trimIndent()
                )
            }
        )

    // Active Firebase AI Logic models ordered best-first (avoiding deprecated gemini-2.5-*).
    // Voice mode avoids lite-first so speech responses are natural, expressive, and never cut short.
    private val googleAiModelsWithTools by lazy {
        listOf(
            "gemini-3.8-flash" to createModel(GenerativeBackend.googleAI(), "gemini-3.8-flash", listOf(EkuuPlannerTools.plannerTool)),
            "gemini-4-hydrogen" to createModel(GenerativeBackend.googleAI(), "gemini-4-hydrogen", listOf(EkuuPlannerTools.plannerTool)),
            "gemini-4-neon" to createModel(GenerativeBackend.googleAI(), "gemini-4-neon", listOf(EkuuPlannerTools.plannerTool)),
            "gemini-3.5-flash-lite" to createModel(GenerativeBackend.googleAI(), "gemini-3.5-flash-lite", listOf(EkuuPlannerTools.plannerTool))
        )
    }
    private val googleAiModelsVoiceBest by lazy {
        listOf(
            "gemini-3.8-flash" to createModel(GenerativeBackend.googleAI(), "gemini-3.8-flash", listOf(EkuuPlannerTools.plannerTool)),
            "gemini-4-hydrogen" to createModel(GenerativeBackend.googleAI(), "gemini-4-hydrogen", listOf(EkuuPlannerTools.plannerTool)),
            "gemini-4-neon" to createModel(GenerativeBackend.googleAI(), "gemini-4-neon", listOf(EkuuPlannerTools.plannerTool)),
            "gemini-3.5-flash-lite" to createModel(GenerativeBackend.googleAI(), "gemini-3.5-flash-lite", listOf(EkuuPlannerTools.plannerTool))
        )
    }
    private val googleAiModelsPlain by lazy {
        listOf(
            "gemini-3.8-flash" to createModel(GenerativeBackend.googleAI(), "gemini-3.8-flash", null),
            "gemini-4-hydrogen" to createModel(GenerativeBackend.googleAI(), "gemini-4-hydrogen", null),
            "gemini-4-neon" to createModel(GenerativeBackend.googleAI(), "gemini-4-neon", null),
            "gemini-3.5-flash-lite" to createModel(GenerativeBackend.googleAI(), "gemini-3.5-flash-lite", null)
        )
    }
    private val vertexAiModelsWithTools by lazy {
        listOf(
            "gemini-3.8-flash" to createModel(GenerativeBackend.agentPlatform(), "gemini-3.8-flash", listOf(EkuuPlannerTools.plannerTool)),
            "gemini-4-hydrogen" to createModel(GenerativeBackend.agentPlatform(), "gemini-4-hydrogen", listOf(EkuuPlannerTools.plannerTool)),
            "gemini-3.5-flash-lite" to createModel(GenerativeBackend.agentPlatform(), "gemini-3.5-flash-lite", listOf(EkuuPlannerTools.plannerTool))
        )
    }
    private val vertexAiModelsPlain by lazy {
        listOf(
            "gemini-3.8-flash" to createModel(GenerativeBackend.agentPlatform(), "gemini-3.8-flash", null),
            "gemini-4-hydrogen" to createModel(GenerativeBackend.agentPlatform(), "gemini-4-hydrogen", null),
            "gemini-3.5-flash-lite" to createModel(GenerativeBackend.agentPlatform(), "gemini-3.5-flash-lite", null)
        )
    }

    fun streamAdvice(
        userPrompt: String,
        studentContext: StudentFocusContext,
        conversationHistory: List<CoachMessage> = emptyList(),
        toolExecutor: EkuuPlannerActionExecutor? = null,
        voiceConversationalMode: Boolean = false
    ): Flow<String> = flow {
        val effectivePrompt = if (voiceConversationalMode) {
            "[LIVE VOICE CALL MODE: Respond naturally like a warm, caring friend/mentor talking aloud on a voice call (like ChatGPT Live Voice). Use crisp, natural spoken sentences only — NO bullet points, NO markdown asterisks/hashtags, NO emojis, NO long lists — keep it concise (2-4 warm spoken sentences unless explaining a core concept). Speak as Ekuu (she/her).] $userPrompt"
        } else userPrompt
        val contextPrompt = buildContextualPrompt(effectivePrompt, studentContext)
        val sdkHistory = buildAlternatingHistory(conversationHistory)
        val activeGoogleModels = when {
            voiceConversationalMode -> googleAiModelsVoiceBest
            toolExecutor != null -> googleAiModelsWithTools
            else -> googleAiModelsPlain
        }
        val activeVertexModels = if (toolExecutor != null) vertexAiModelsWithTools else vertexAiModelsPlain

        try {
            withTimeout(48_000L) {
                var receivedAny = false
                var endedWithWhitespace = true

                suspend fun streamFrom(targetModel: com.google.firebase.ai.GenerativeModel) {
                    val chat = targetModel.startChat(history = sdkHistory)
                    var nextInput: Content = content(role = "user") { text(contextPrompt) }

                    for (round in 0 until 6) {
                        val pendingCalls = mutableListOf<FunctionCallPart>()
                        val attemptTimeoutMs = if (!receivedAny) 14_000L else 32_000L
                        withTimeout(attemptTimeoutMs) {
                            chat.sendMessageStream(nextInput).collect { chunk ->
                                val calls = chunk.functionCalls
                                if (calls.isNotEmpty()) {
                                    pendingCalls.addAll(calls)
                                }
                                val piece = chunk.text.orEmpty()
                                if (piece.isNotEmpty()) {
                                    if (round > 0 && receivedAny && !endedWithWhitespace && !piece.first().isWhitespace()) {
                                        emit("\n\n")
                                    }
                                    receivedAny = true
                                    endedWithWhitespace = piece.last().isWhitespace()
                                    emit(piece)
                                }
                            }
                        }

                        if (pendingCalls.isEmpty() || toolExecutor == null) {
                            break
                        }

                        val responseParts = pendingCalls.map { call ->
                            val resultJson = toolExecutor.execute(call.name, call.args)
                            FunctionResponsePart(call.name, resultJson, call.id)
                        }
                        // Gemini Developer API accepts only 'user' and 'model' roles in multi-turn chat
                        nextInput = Content(role = "user", parts = responseParts)
                    }
                }

                var succeeded = false
                var lastError: Exception? = null
                val modelErrors = mutableListOf<String>()

                for ((name, model) in activeGoogleModels) {
                    try {
                        streamFrom(model)
                        succeeded = true
                        break
                    } catch (err: Exception) {
                        if (err is CancellationException && err !is TimeoutCancellationException) throw err
                        if (isAppCheckError(err)) throw err
                        val isBackendDisabled = !receivedAny && (
                            err is ServiceDisabledException ||
                                err.cause is ServiceDisabledException ||
                                err is APINotConfiguredException ||
                                err.cause is APINotConfiguredException
                            )
                        val isModelOrServerError = !receivedAny && !isBackendDisabled && (
                            err is TimeoutCancellationException ||
                                err is RequestTimeoutException ||
                                err.cause is RequestTimeoutException ||
                                err is ServerException ||
                                err.cause is ServerException ||
                                (err is FirebaseAIException &&
                                    err !is QuotaExceededException &&
                                    err !is InvalidAPIKeyException &&
                                    err !is UnsupportedUserLocationException &&
                                    err !is PromptBlockedException &&
                                    err !is ContentBlockedException &&
                                    err !is PermissionMissingException) ||
                                err.message.orEmpty().contains("no longer available", ignoreCase = true) ||
                                err.message.orEmpty().contains("not found", ignoreCase = true) ||
                                err.message.orEmpty().contains("deprecated", ignoreCase = true)
                            )
                        if (isModelOrServerError) {
                            Log.w(TAG, "Model $name failed; trying next Gemini model.", err)
                            modelErrors += "$name: ${err.message.orEmpty().trim()}"
                            lastError = err
                            continue
                        } else if (isBackendDisabled) {
                            Log.w(TAG, "Gemini Developer API not enabled; trying AgentPlatform/VertexAI backend.", err)
                            var vertexSuccess = false
                            var lastVertexErr: Exception = err
                            for ((vName, vModel) in activeVertexModels) {
                                try {
                                    streamFrom(vModel)
                                    vertexSuccess = true
                                    break
                                } catch (vertexErr: Exception) {
                                    Log.w(TAG, "AgentPlatform model $vName failed.", vertexErr)
                                    lastVertexErr = vertexErr
                                }
                            }
                            if (vertexSuccess) {
                                succeeded = true
                                break
                            } else {
                                val primaryMsg = err.message.orEmpty().trim()
                                val vertexMsg = lastVertexErr.message.orEmpty().trim()
                                throw IllegalStateException(
                                    "GoogleAI: ${primaryMsg.ifBlank { err.javaClass.simpleName }} | VertexAI: ${vertexMsg.ifBlank { lastVertexErr.javaClass.simpleName }}",
                                    lastVertexErr
                                )
                            }
                        } else {
                            throw err
                        }
                    }
                }

                if (!succeeded) {
                    val tailErr = lastError ?: IllegalStateException("AI Coach could not complete request.")
                    if (modelErrors.size > 1) {
                        throw IllegalStateException(modelErrors.joinToString(" | "), tailErr)
                    } else {
                        throw tailErr
                    }
                }

                if (!receivedAny) {
                    throw IllegalStateException("AI Coach returned an empty response. Please retry.")
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI Coach request timed out", e)
            throw IllegalStateException("Ekuu AI Coach timed out. Please check your network and tap Retry.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI generation failed", e)
            throw IllegalStateException(classifyErrorMessage(e), e)
        }
    }

    companion object {
        fun buildContextualPrompt(
            userPrompt: String,
            studentContext: StudentFocusContext
        ): String = buildString {
            appendLine("=== Verified FoXus Student Context ===")
            if (studentContext.currentDateKey.isNotBlank()) {
                appendLine("- Current Date: ${studentContext.currentDateKey} (${studentContext.currentDayOfWeek.ifBlank { "Today" }})")
            }
            appendLine("- Today focused: ${studentContext.todayMinutes} min / ${studentContext.dailyGoalMinutes} min daily goal")
            appendLine("- Lifetime focus time: ${studentContext.totalFocusMinutes} min (${studentContext.completedSessionsCount} completed, ${studentContext.interruptedSessionsCount} interrupted)")
            appendLine("- Current streak: ${studentContext.streakDays} days")
            appendLine("- Forest Level: ${studentContext.forestLevel} (${studentContext.totalTrees} completed trees planted)")
            appendLine("- Active tree: ${studentContext.activeTreeName} (Current Stage: ${studentContext.activeTreeStageName})")
            appendLine("- Subjects & chapters: ${studentContext.subjectsSummary.ifBlank { "None added yet" }}")
            appendLine("- Pending tasks / assignments / deadlines: ${studentContext.pendingTasksSummary.ifBlank { "None recorded" }}")
            appendLine("- Upcoming exam dates: ${studentContext.upcomingExamsSummary.ifBlank { "None recorded" }}")
            appendLine("- Recurring study schedules: ${studentContext.upcomingScheduleSummary?.takeIf { it.isNotBlank() } ?: "None scheduled"}")
            appendLine("============================================")
            appendLine()
            appendLine("Student Request: $userPrompt")
        }

        /**
         * Ensures strict alternating user/model Content items as required by Firebase AI startChat().
         */
        internal fun buildAlternatingHistory(history: List<CoachMessage>): List<Content> {
            val clean = history
                .filter { !it.isStreaming && it.text.isNotBlank() }
                .takeLast(12)
            val result = ArrayList<Content>(clean.size)
            var expectingUser = true
            for (msg in clean) {
                if (msg.isUser && expectingUser) {
                    result.add(content(role = "user") { text(msg.text) })
                    expectingUser = false
                } else if (!msg.isUser && !expectingUser) {
                    result.add(content(role = "model") { text(msg.text) })
                    expectingUser = true
                }
            }
            // Last item in history must be "model" because sendMessageStream sends a new "user" turn.
            if (result.isNotEmpty() && !expectingUser) {
                result.removeAt(result.lastIndex)
            }
            return result
        }

        fun isAppCheckError(error: Throwable): Boolean {
            val root = error.cause ?: error
            val msg = (error.message.orEmpty() + " " + root.message.orEmpty()).lowercase()
            return msg.contains("app check") ||
                msg.contains("appcheck") ||
                msg.contains("attestation") ||
                error is PermissionMissingException ||
                root is PermissionMissingException
        }

        fun classifyErrorMessage(error: Throwable): String {
            val root = error.cause ?: error
            val rawDetail = (error.message?.takeIf { it.isNotBlank() } ?: root.message.orEmpty())
                .replace('\n', ' ')
                .trim()
                .take(260)
            val msg = (error.message.orEmpty() + " " + root.message.orEmpty()).lowercase()
            return when {
                error is QuotaExceededException || root is QuotaExceededException ||
                    msg.contains("quota") || msg.contains("429") ->
                    "AI Coach quota or rate limit reached. Please wait a moment and tap Retry."
                error is ServiceDisabledException || root is ServiceDisabledException ||
                    error is APINotConfiguredException || root is APINotConfiguredException ->
                    "Firebase AI Logic API is not enabled for project gen-lang-client-0634175235. Open Firebase Console -> AI services -> Firebase AI Logic -> Get started -> Gemini Developer API. (${rawDetail})"
                isAppCheckError(error) ->
                    when {
                        rawDetail.startsWith("Firebase App Check") -> rawDetail
                        com.example.BuildConfig.DEBUG ->
                            "Firebase App Check rejected this debug build (401/403). Add the debug token below in Firebase Console -> App Check, then tap Retry."
                        else ->
                            "Firebase App Check attestation failed (401/403). In Firebase Console (gen-lang-client-0634175235) -> App Check -> Firebase AI Logic, register your project's App Check provider or set Enforcement to Unenforced ($rawDetail)."
                    }
                error is InvalidAPIKeyException || root is InvalidAPIKeyException ||
                    msg.contains("api key") || msg.contains("android client application") ->
                    "Firebase API key authorization failed ($rawDetail). If API key has Android restrictions, add debug SHA-1 B5:EC:7A:49:23:4C:ED:CE:26:E5:A3:9B:82:97:9A:A4:0D:38:2F:E9 in Google Cloud Credentials."
                error is UnsupportedUserLocationException || root is UnsupportedUserLocationException ->
                    "Firebase AI Logic is not currently available in your region."
                error is PromptBlockedException || root is PromptBlockedException ||
                    error is ContentBlockedException || root is ContentBlockedException ||
                    error is ResponseStoppedException || root is ResponseStoppedException ->
                    "Response could not be completed due to safety filters. Please rephrase your request."
                error is RequestTimeoutException || root is RequestTimeoutException ||
                    error is TimeoutCancellationException ->
                    "Connection timed out while contacting AI Coach. Please tap Retry."
                error is UnknownHostException || root is UnknownHostException ||
                    error is IOException || root is IOException ->
                    "Network error: unable to reach AI Coach. Check internet connectivity and tap Retry."
                error is ServerException || root is ServerException ->
                    if (rawDetail.isNotBlank()) "AI service error: $rawDetail"
                    else "AI service temporarily unavailable. Please tap Retry in a moment."
                else -> rawDetail.ifBlank {
                    "Unable to reach Ekuu (Coach) right now. Please tap Retry."
                }
            }
        }
    }
}
