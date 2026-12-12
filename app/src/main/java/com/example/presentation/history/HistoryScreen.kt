package com.example.presentation.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.FilterListOff
import com.example.presentation.tree.TreeArtworkCanvas
import com.example.presentation.tree.TreeSpeciesThumbnail
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.FocusMode
import com.example.domain.model.FocusSession
import com.example.domain.tree.TreeGrowthStage
import com.example.presentation.MainViewModel
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BadgeNumericStyle
import com.example.ui.theme.EmeraldAmbientBackdrop
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.EmptyStateCard
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.RedInterrupted
import com.example.ui.theme.ScreenHeader
import com.example.ui.theme.isObsidianDarkTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val filter by viewModel.historyFilterFlow.collectAsStateWithLifecycle()
    val allSessions by viewModel.allSessions.collectAsStateWithLifecycle()
    val isDark = isObsidianDarkTheme()
    val sharedDateFormat = remember { SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()) }

    var selectedSessionForDetail by remember { mutableStateOf<FocusSession?>(null) }

    val deduplicatedSessions = remember(allSessions) {
        com.example.domain.analytics.FocusAnalyticsEngine.deduplicateAllSessions(allSessions)
    }
    val filteredSessions = remember(deduplicatedSessions, filter) {
        when (filter) {
            "COMPLETED" -> deduplicatedSessions.filter { it.status == "COMPLETED" }
            "INTERRUPTED" -> deduplicatedSessions.filter { it.status == "INTERRUPTED" || it.status == "CANCELLED" }
            "PLACEMENT" -> deduplicatedSessions.filter { it.mode == FocusMode.PLACEMENT }
            "STANDARD" -> deduplicatedSessions.filter { it.mode == FocusMode.STANDARD }
            else -> deduplicatedSessions
        }
    }

    EmeraldAmbientBackdrop(modifier = modifier.testTag("history_screen")) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 14.dp, bottom = 128.dp, start = 20.dp, end = 20.dp)
        ) {
            // Header
            item(key = "history_header") {
                ScreenHeader(
                    title = "History",
                    subtitle = "All standard and physical placement sessions.",
                    trailing = {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = EmeraldElectric.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.28f))
                        ) {
                            Text(
                                text = "${filteredSessions.size} ${if (filteredSessions.size == 1) "session" else "sessions"}",
                                style = BadgeNumericStyle.copy(fontSize = 12.sp),
                                color = EmeraldElectric,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                )
                Spacer(modifier = Modifier.height(18.dp))
            }

            // Glass Filter Pills Row
            item(key = "history_filters") {
                val filterOptions = remember {
                    listOf(
                        Pair("ALL", "All"),
                        Pair("COMPLETED", "Completed"),
                        Pair("INTERRUPTED", "Interrupted"),
                        Pair("PLACEMENT", "Placement"),
                        Pair("STANDARD", "Standard")
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(filterOptions, key = { it.first }) { (key, label) ->
                        val isSelected = filter == key
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = when {
                                isSelected -> EmeraldBright
                                isDark -> Color(0xCC161E19)
                                else -> Color.White
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) EmeraldElectric else if (isDark) GlassBorderSubtle else Color(0x22145A3E)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { viewModel.setHistoryFilter(key) }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) ObsidianInk else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
            }

            if (filteredSessions.isEmpty()) {
                item(key = "history_empty") {
                    if (allSessions.isEmpty() || filter == "ALL") {
                        EmptyStateCard(
                            icon = Icons.Rounded.Eco,
                            title = "No focus sessions yet",
                            description = "Complete your first focus session to begin logging your forest timeline."
                        )
                    } else {
                        EmptyStateCard(
                            icon = Icons.Rounded.FilterListOff,
                            title = "No matching sessions",
                            description = "There are no ${filter.lowercase()} sessions in your log yet.",
                            actionLabel = "Show all sessions",
                            onAction = { viewModel.setHistoryFilter("ALL") }
                        )
                    }
                }
            } else {
                items(filteredSessions, key = { "${it.id}_${it.startTime}" }) { session ->
                    SessionHistoryItem(
                        session = session,
                        dateFormat = sharedDateFormat,
                        onClick = { selectedSessionForDetail = session }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }

    selectedSessionForDetail?.let { session ->
        SessionDetailDialog(
            session = session,
            onDismiss = { selectedSessionForDetail = null }
        )
    }
}

@Composable
fun SessionHistoryItem(
    session: FocusSession,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dateFormat: SimpleDateFormat = remember { SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()) }
) {
    val isCompleted = session.status == "COMPLETED"
    val isPlacement = session.mode == FocusMode.PLACEMENT
    val sessionStage = if (isCompleted) {
        TreeGrowthStage.fromStageNumber(session.treeGrowthLevel)
    } else {
        TreeGrowthStage.SEED
    }
    val dateString = remember(session.startTime, dateFormat) { dateFormat.format(Date(session.startTime)) }
    val catalogTree = remember(session.sessionTreeId) {
        com.example.domain.tree.TreeCatalog.findBySpeciesOrId(session.sessionTreeId)
    }

    LiquidGlassCard(
        cornerRadius = 22.dp,
        onClick = onClick,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (isCompleted) catalogTree.palette.primaryFoliage.copy(alpha = 0.14f)
                        else RedInterrupted.copy(alpha = 0.16f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isCompleted) {
                    TreeSpeciesThumbnail(
                        tree = catalogTree,
                        stage = sessionStage,
                        modifier = Modifier.size(44.dp),
                        isNight = true
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = RedInterrupted,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isCompleted) "Grew a ${catalogTree.name}" else if (session.status == "CANCELLED") "Cancelled Session" else "Interrupted Session",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text(
                        text = "${session.plannedDurationMinutes}m",
                        style = BadgeNumericStyle.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = EmeraldElectric,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = dateString,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (session.note.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = EmeraldBright.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, EmeraldBright.copy(alpha = 0.28f))
                        ) {
                            Text(
                                text = session.note,
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0x1EFFFFFF)
                    ) {
                        Text(
                            text = if (isCompleted) "Stage ${sessionStage.stageNumber} • ${sessionStage.displayName}" else "No growth",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isCompleted) catalogTree.palette.foliageHighlight else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0x1EFFFFFF)
                    ) {
                        Text(
                            text = if (isPlacement) "Placement" else "Standard",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    if (isPlacement && session.movementEvents > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AmberWarning.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "${session.movementEvents} moves",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberWarning,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = EmeraldElectric.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "+${session.earnedXP} XP",
                            style = BadgeNumericStyle.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EmeraldElectric,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SessionDetailDialog(
    session: FocusSession,
    onDismiss: () -> Unit
) {
    val isCompleted = session.status == "COMPLETED"
    val isPlacement = session.mode == FocusMode.PLACEMENT
    val dateFormat = remember { SimpleDateFormat("EEEE, MMMM d, yyyy\nh:mm a", Locale.getDefault()) }
    val dateString = dateFormat.format(Date(session.startTime))

    val catalogTree = com.example.domain.tree.TreeCatalog.findBySpeciesOrId(session.sessionTreeId)
    val sessionStage = if (isCompleted) TreeGrowthStage.fromStageNumber(session.treeGrowthLevel) else TreeGrowthStage.SEED

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = if (isCompleted) {
            {
                Surface(
                    color = catalogTree.palette.primaryFoliage.copy(alpha = 0.14f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, catalogTree.palette.primaryFoliage.copy(alpha = 0.35f)),
                    modifier = Modifier.size(84.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        TreeArtworkCanvas(
                            tree = catalogTree,
                            stage = sessionStage,
                            modifier = Modifier.size(72.dp),
                            isNight = true,
                            isAnimated = true
                        )
                    }
                }
            }
        } else null,
        title = {
            Text(
                text = if (isCompleted) "Completed Focus Session" else "Interrupted Focus Session",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                Text(text = dateString, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(16.dp))

                DetailRow("Duration Planned", "${session.plannedDurationMinutes} minutes")
                val actualMin = session.actualDurationSeconds / 60
                val actualSec = session.actualDurationSeconds % 60
                DetailRow("Actual Focused Time", "${actualMin}m ${actualSec}s")
                DetailRow("Focus Mode", if (isPlacement) "Placement Focus" else "Standard Focus")
                DetailRow("Status", session.status)
                if (session.note.isNotBlank()) {
                    DetailRow("Subject / Task", session.note)
                }
                if (isPlacement) {
                    DetailRow("Movement Events", "${session.movementEvents} detected")
                }
                DetailRow("Tree Grown", if (isCompleted) catalogTree.name else "None (${session.status.lowercase().replaceFirstChar { it.uppercase() }})")
                DetailRow("Growth Stage", if (isCompleted) "Stage ${sessionStage.stageNumber}/5 (${sessionStage.displayName})" else "No growth granted")
                DetailRow("Forest XP Earned", "+${session.earnedXP} XP")
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldBright,
                    contentColor = ObsidianInk
                )
            ) {
                Text("Close", fontWeight = FontWeight.Bold)
            }
        },
        shape = RoundedCornerShape(26.dp)
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}
