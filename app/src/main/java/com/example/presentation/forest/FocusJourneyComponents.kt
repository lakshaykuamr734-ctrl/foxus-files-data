package com.example.presentation.forest

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.FocusJourneyMilestone
import com.example.domain.model.FocusJourneyState
import com.example.ui.theme.BadgeNumericStyle
import com.example.ui.theme.CompactMetricStyle
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.WhitePillCtaButton
import com.example.ui.theme.isObsidianDarkTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FocusJourneyCard(
    journeyState: FocusJourneyState,
    modifier: Modifier = Modifier
) {
    var showFullJourneyDialog by remember { mutableStateOf(false) }
    val currentMilestone = journeyState.currentMilestone
    val isDark = isObsidianDarkTheme()

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("focus_journey_card"),
        cornerRadius = 24.dp,
        onClick = { showFullJourneyDialog = true }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(EmeraldElectric.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DateRange,
                            contentDescription = null,
                            tint = EmeraldElectric,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "My Focus Journey",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${journeyState.achievedMilestonesCount} of ${journeyState.totalMilestonesCount} Milestones Reached",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showFullJourneyDialog = true }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "View all",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = EmeraldBright
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Open Journey Details",
                        tint = EmeraldBright,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Meaningful Milestone Highlight
            if (currentMilestone != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isDark) Color(0x990B110D) else Color(0xFFEFF6F1),
                    border = BorderStroke(1.dp, if (isDark) GlassBorderSubtle else Color(0x18145A3E)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (currentMilestone.isAchieved) "Completed Milestone" else "Current Milestone",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp
                                ),
                                color = EmeraldElectric
                            )
                            Text(
                                text = "${currentMilestone.currentProgress} / ${currentMilestone.targetValue}",
                                style = BadgeNumericStyle.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = currentMilestone.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(5.dp))

                        Text(
                            text = "“${currentMilestone.inspirationalMessage}”",
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.Medium,
                            color = EmeraldElectric
                        )

                        Spacer(modifier = Modifier.height(5.dp))

                        Text(
                            text = currentMilestone.narrativeDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        LinearProgressIndicator(
                            progress = { currentMilestone.progressRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = EmeraldBright,
                            trackColor = EmeraldElectric.copy(alpha = 0.14f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Real Journey Stats Row (Dot-Matrix KPI values)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                JourneyStatPill(
                    label = "Trees",
                    value = "${journeyState.completedTreesCount}",
                    modifier = Modifier.weight(1f)
                )
                JourneyStatPill(
                    label = "Sessions",
                    value = "${journeyState.completedSessionsCount}",
                    modifier = Modifier.weight(1f)
                )
                JourneyStatPill(
                    label = "Streak",
                    value = "${journeyState.currentStreakDays}d",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showFullJourneyDialog) {
        FocusJourneyDialog(
            journeyState = journeyState,
            onDismiss = { showFullJourneyDialog = false }
        )
    }
}

@Composable
fun JourneyStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val isDark = isObsidianDarkTheme()
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) Color(0x990D1410) else Color(0xFFEFF6F1),
        border = BorderStroke(1.dp, if (isDark) GlassBorderSubtle else Color(0x16145A3E))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = CompactMetricStyle.copy(fontSize = 19.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun FocusJourneyDialog(
    journeyState: FocusJourneyState,
    onDismiss: () -> Unit
) {
    val isDark = isObsidianDarkTheme()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(28.dp),
            color = if (isDark) Color(0xFF101613) else MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, GlassBorderSubtle)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "My Focus Journey",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Your living path of mindful focus and forest growth",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_journey_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = EmeraldElectric.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.22f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${journeyState.completedTreesCount}",
                                style = CompactMetricStyle.copy(fontSize = 19.sp),
                                color = EmeraldElectric
                            )
                            Text(
                                text = "Trees",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(26.dp)
                                .background(EmeraldElectric.copy(alpha = 0.2f))
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${journeyState.completedSessionsCount}",
                                style = CompactMetricStyle.copy(fontSize = 19.sp),
                                color = EmeraldElectric
                            )
                            Text(
                                text = "Sessions",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(26.dp)
                                .background(EmeraldElectric.copy(alpha = 0.2f))
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${journeyState.totalFocusMinutes}m",
                                style = CompactMetricStyle.copy(fontSize = 19.sp),
                                color = EmeraldElectric
                            )
                            Text(
                                text = "Focused",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Milestones",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = EmeraldElectric
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(journeyState.milestones) { index, milestone ->
                        JourneyMilestoneItem(
                            milestone = milestone,
                            stepNumber = index + 1,
                            isLast = index == journeyState.milestones.lastIndex
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                WhitePillCtaButton(
                    text = "Continue Journey",
                    onClick = onDismiss,
                    showPlayOrb = false
                )
            }
        }
    }
}

@Composable
fun JourneyMilestoneItem(
    milestone: FocusJourneyMilestone,
    stepNumber: Int,
    isLast: Boolean
) {
    val dateFormat = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    val isDark = isObsidianDarkTheme()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (milestone.isAchieved) EmeraldElectric.copy(alpha = 0.08f)
        else if (isDark) Color(0x99161D19) else Color(0xFFF0F5F2),
        border = BorderStroke(
            1.dp,
            if (milestone.isAchieved) EmeraldElectric.copy(alpha = 0.32f) else GlassBorderSubtle
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (milestone.isAchieved) EmeraldBright
                        else Color(0xFF232B26)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (milestone.isAchieved) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Achieved",
                        tint = ObsidianInk,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(
                        text = "$stepNumber",
                        style = BadgeNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = Color(0xFF9AA89F)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = milestone.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (milestone.isAchieved) EmeraldElectric.copy(alpha = 0.16f)
                        else Color(0x22FFFFFF)
                    ) {
                        Text(
                            text = if (milestone.isAchieved) "Done" else "${milestone.currentProgress}/${milestone.targetValue}",
                            style = BadgeNumericStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = if (milestone.isAchieved) EmeraldElectric else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "“${milestone.inspirationalMessage}”",
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Medium,
                    color = EmeraldElectric
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = milestone.requirementDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!milestone.isAchieved) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { milestone.progressRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = EmeraldBright,
                        trackColor = Color(0x22FFFFFF)
                    )
                } else if (milestone.achievedAt != null && milestone.achievedAt > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Achieved on ${dateFormat.format(Date(milestone.achievedAt))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldElectric.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}
