package com.example.presentation.group

import android.content.Intent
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.sync.GroupRoomStatus
import com.example.data.sync.GroupStudyRoomState
import com.example.presentation.MainViewModel
import com.example.presentation.focus.formatRemainingTime
import com.example.presentation.profile.ProfileAvatarView
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BadgeNumericStyle
import com.example.ui.theme.EmeraldAmbientBackdrop
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.ErrorStateBanner
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.PureWhiteCta
import com.example.ui.theme.RedInterrupted
import com.example.ui.theme.TimerDisplayStyle

@Composable
fun GroupStudyScreen(
    viewModel: MainViewModel,
    onOpenAuthProfile: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val groupState by viewModel.groupStudyState.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val recentGroups by viewModel.recentGroups.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var roomNameInput by remember { mutableStateOf("Squad Deep Focus") }
    var durationMinutes by remember { mutableIntStateOf(25) }
    var joinCodeInput by remember { mutableStateOf("") }
    var copiedBanner by remember { mutableStateOf(false) }

    EmeraldAmbientBackdrop(modifier = modifier.testTag("group_study_screen")) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(top = 14.dp, bottom = 44.dp, start = 20.dp, end = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar
            item(key = "group_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Group Study Room",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "One live synchronized timer across multiple phones.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EmeraldBright.copy(alpha = 0.16f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = EmeraldBright,
                            modifier = Modifier.padding(8.dp).size(20.dp)
                        )
                    }
                }
            }

            if (authState.user == null) {
                item(key = "group_auth_gate") {
                    LiquidGlassCard(highlighted = true, cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Sign In Required for Multi-Device Rooms",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Sign in with Google or Email in Profile & Settings so phones can connect cleanly over Cloud Firestore.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onOpenAuthProfile,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = ObsidianInk)
                            ) {
                                Text("Go to Sign In", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            groupState.errorMessage?.let { err ->
                item(key = "group_error") {
                    ErrorStateBanner(message = err)
                }
            }

            val activeRoom = groupState.activeRoom
            if (activeRoom != null) {
                // Active synchronized shared timer UI
                item(key = "active_room_timer") {
                    ActiveGroupRoomCard(
                        room = activeRoom,
                        remainingSeconds = groupState.remainingSeconds,
                        progress = groupState.progress,
                        currentUserUid = authState.user?.uid,
                        credited = groupState.completedSessionCredited,
                        onCopyCode = {
                            clipboard.setText(AnnotatedString(activeRoom.roomCode))
                            copiedBanner = true
                        },
                        onShareCode = {
                            val shareText = "Join my FoXus Group Study Room \"${activeRoom.roomName}\" (${activeRoom.durationMinutes}m)! Open FoXus -> Group Study and enter room code: ${activeRoom.roomCode}"
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(sendIntent, "Share Study Room Code"))
                            }
                        },
                        onStartOrResume = { viewModel.startOrResumeGroupRoom() },
                        onPause = { viewModel.pauseGroupRoom() },
                        onReset = { viewModel.resetGroupRoom() },
                        onLeave = { viewModel.leaveGroupRoom() }
                    )
                    if (copiedBanner) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Room code ${activeRoom.roomCode} copied!",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldBright
                        )
                    }
                }

                // Live participants list with circular toon avatars
                item(key = "room_participants_header") {
                    Text(
                        text = "Studying Together (${activeRoom.members.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                items(activeRoom.members, key = { it.uid }) { member ->
                    LiquidGlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProfileAvatarView(
                                displayInitial = member.displayName.take(1).uppercase(),
                                avatarTreeId = member.avatarTreeId,
                                avatarSeed = member.uid,
                                size = 40.dp,
                                isSignedIn = true
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = member.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (member.isHost) "Room Host · Controlling shared timer" else "Synced live with room clock",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (member.isHost) EmeraldBright else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = EmeraldBright.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = if (activeRoom.status == GroupRoomStatus.RUNNING) "FOCUSING" else "READY",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = EmeraldBright,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                // Live Global Competition Study Rooms across all devices
                if (groupState.publicRooms.isNotEmpty()) {
                    item(key = "public_competition_rooms_hdr") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Public, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Live Competition Rooms (${groupState.publicRooms.size})",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            Text(
                                text = "ALL DEVICES",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldBright
                            )
                        }
                    }

                    items(groupState.publicRooms, key = { "pub_${it.roomCode}" }) { room ->
                        LiquidGlassCard(highlighted = room.status == GroupRoomStatus.RUNNING, cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = room.roomName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Host: ${room.hostName.ifBlank { "Student" }} · ${room.members.size} studying · ${room.durationMinutes}m",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (room.status == GroupRoomStatus.RUNNING) "LIVE NOW · Code ${room.roomCode}" else "WAITING TO START · Code ${room.roomCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldBright
                                    )
                                }
                                Button(
                                    onClick = { viewModel.joinGroupRoom(room.roomCode) },
                                    enabled = !groupState.isConnecting && authState.user != null,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = ObsidianInk)
                                ) {
                                    Text("Join", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Join Existing Room Card
                item(key = "join_room_card") {
                    LiquidGlassCard(highlighted = true, cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Join a Study Room",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Enter your friend's 6-character code to lock into one shared countdown across all devices.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = joinCodeInput,
                                onValueChange = { joinCodeInput = it.uppercase().take(8) },
                                label = { Text("Room Code (e.g. FX7K9M)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("join_room_code_input")
                            )
                            Button(
                                onClick = { viewModel.joinGroupRoom(joinCodeInput) },
                                enabled = !groupState.isConnecting && joinCodeInput.trim().length >= 4 && authState.user != null,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("join_room_button")
                            ) {
                                if (groupState.isConnecting) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ObsidianInk)
                                } else {
                                    Icon(Icons.Rounded.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Join Shared Timer", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Host New Group Study Room Card
                item(key = "create_room_card") {
                    LiquidGlassCard(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Host a New Group Study Room",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedTextField(
                                value = roomNameInput,
                                onValueChange = { roomNameInput = it },
                                label = { Text("Session Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Shared Duration",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(15, 25, 45, 60, 90, 120).forEach { mins ->
                                    val selected = durationMinutes == mins
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) EmeraldBright else Color(0x1EFFFFFF),
                                        border = BorderStroke(1.dp, if (selected) EmeraldElectric else GlassBorderSubtle),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { durationMinutes = mins }
                                    ) {
                                        Text(
                                            text = "${mins}m",
                                            style = BadgeNumericStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                            color = if (selected) ObsidianInk else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                        )
                                    }
                                }
                            }
                            Button(
                                onClick = { viewModel.createGroupRoom(roomNameInput, durationMinutes) },
                                enabled = !groupState.isConnecting && authState.user != null,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = ObsidianInk),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("create_room_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Create Room & Get Invite Code", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (recentGroups.isNotEmpty()) {
                    item(key = "recent_groups_label") {
                        Text(
                            text = "Recent Rooms",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    items(recentGroups.take(5), key = { "grp_${it.id}_${it.inviteCode}" }) { group ->
                        LiquidGlassCard(
                            cornerRadius = 18.dp,
                            onClick = { viewModel.joinGroupRoom(group.inviteCode) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = group.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Code: ${group.inviteCode} · ${group.dailyGoalMinutes}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldElectric
                                    )
                                }
                                Text(
                                    text = "Rejoin",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = EmeraldBright
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveGroupRoomCard(
    room: GroupStudyRoomState,
    remainingSeconds: Long,
    progress: Float,
    currentUserUid: String?,
    credited: Boolean,
    onCopyCode: () -> Unit,
    onShareCode: () -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onLeave: () -> Unit
) {
    val isHost = currentUserUid != null && currentUserUid == room.hostUid

    LiquidGlassCard(highlighted = true, cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = room.roomName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Host: ${room.hostName} · ${room.durationMinutes}m session",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldBright.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, EmeraldBright.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onCopyCode)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = room.roomCode,
                            style = BadgeNumericStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
                            color = EmeraldBright
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy code", tint = EmeraldBright, modifier = Modifier.size(14.dp))
                    }
                }
            }

            // Shared Synced Countdown
            Text(
                text = formatRemainingTime(remainingSeconds),
                style = TimerDisplayStyle.copy(fontSize = 54.sp, fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = EmeraldBright,
                trackColor = Color(0x22FFFFFF)
            )

            Text(
                text = when (room.status) {
                    GroupRoomStatus.WAITING -> if (isHost) "Ready — tap Start to begin for everyone" else "Waiting for host ${room.hostName} to start..."
                    GroupRoomStatus.RUNNING -> "Live synchronized countdown across ${room.members.size} device(s)"
                    GroupRoomStatus.PAUSED -> "Paused across all devices"
                    GroupRoomStatus.COMPLETED -> if (credited) "Completed! Tree planted in your Forest." else "Session Completed!"
                },
                style = MaterialTheme.typography.labelSmall,
                color = when (room.status) {
                    GroupRoomStatus.RUNNING, GroupRoomStatus.COMPLETED -> EmeraldBright
                    GroupRoomStatus.PAUSED -> AmberWarning
                    GroupRoomStatus.WAITING -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center
            )

            if (credited) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldBright.copy(alpha = 0.16f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Shared group tree saved to your Forest!",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldBright
                        )
                    }
                }
            }

            // Controls (Host controls shared state; everyone can Share/Leave)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isHost) {
                    if (room.status == GroupRoomStatus.RUNNING) {
                        Button(
                            onClick = onPause,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AmberWarning, contentColor = ObsidianInk),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pause All", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = onStartOrResume,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = ObsidianInk),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (room.status == GroupRoomStatus.PAUSED) "Resume All" else "Start All", fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(onClick = onReset, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reset", modifier = Modifier.size(18.dp))
                    }
                }

                OutlinedButton(
                    onClick = onShareCode,
                    shape = RoundedCornerShape(14.dp),
                    modifier = if (!isHost) Modifier.weight(1f) else Modifier
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share Invite", modifier = Modifier.size(16.dp))
                    if (!isHost) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Invite")
                    }
                }

                OutlinedButton(
                    onClick = onLeave,
                    shape = RoundedCornerShape(14.dp),
                    modifier = if (!isHost) Modifier.weight(1f) else Modifier
                ) {
                    Text("Leave", color = RedInterrupted, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
