package com.example.presentation.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.sync.CloudSyncStatus
import com.example.presentation.MainViewModel
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.ErrorStateBanner
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LoadingStateBanner
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.PureWhiteCta
import com.example.ui.theme.RedInterrupted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FirebaseAuthCard(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()
    val avatarTreeId by viewModel.profileAvatarTreeId.collectAsStateWithLifecycle()
    val customDisplayName by viewModel.profileDisplayName.collectAsStateWithLifecycle()
    var showAuthDialog by remember { mutableStateOf(false) }

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("firebase_auth_card"),
        cornerRadius = 24.dp,
        highlighted = authState.user != null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    val user = authState.user
                    if (user != null) {
                        val accountInitial = remember(customDisplayName, user) {
                            (customDisplayName.takeIf { it.isNotBlank() }
                                ?: user.displayName?.takeIf { it.isNotBlank() }
                                ?: user.email
                                ?: "F").first().uppercaseChar().toString()
                        }
                        com.example.presentation.profile.ProfileAvatarView(
                            displayInitial = accountInitial,
                            photoUrl = user.photoUrl,
                            avatarTreeId = avatarTreeId,
                            avatarSeed = user.uid,
                            size = 46.dp,
                            isSignedIn = true
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                .border(1.dp, GlassBorderSubtle, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = "Account status",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(25.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                user != null && !user.displayName.isNullOrBlank() -> user.displayName
                                user != null && !user.email.isNullOrBlank() -> user.email
                                user != null -> "Signed In (Guest)"
                                else -> "Not Signed In"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        val syncSubtitle = remember(user, cloudSyncStatus) {
                            formatCloudSyncLabel(user?.isAnonymous == true, user != null, cloudSyncStatus)
                        }
                        val syncColor = when {
                            user == null -> MaterialTheme.colorScheme.onSurfaceVariant
                            cloudSyncStatus is CloudSyncStatus.Synced -> EmeraldBright
                            cloudSyncStatus is CloudSyncStatus.Syncing -> EmeraldElectric
                            cloudSyncStatus is CloudSyncStatus.OfflinePending -> AmberWarning
                            cloudSyncStatus is CloudSyncStatus.SyncError -> RedInterrupted
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (user != null) {
                                val syncIcon = when (cloudSyncStatus) {
                                    is CloudSyncStatus.Synced -> Icons.Rounded.CloudDone
                                    is CloudSyncStatus.Syncing -> Icons.Rounded.CloudSync
                                    is CloudSyncStatus.OfflinePending -> Icons.Rounded.CloudOff
                                    is CloudSyncStatus.SyncError -> Icons.Rounded.ErrorOutline
                                    CloudSyncStatus.LocalOnly -> Icons.Rounded.AccountCircle
                                }
                                Icon(
                                    imageVector = syncIcon,
                                    contentDescription = null,
                                    tint = syncColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = syncSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = syncColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (authState.isLoading) {
                LoadingStateBanner(message = "Connecting account...")
            } else if (authState.user != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                ) {
                    if (authState.user?.isAnonymous != true) {
                        OutlinedButton(
                            onClick = { viewModel.syncCloudNow() },
                            enabled = cloudSyncStatus !is CloudSyncStatus.Syncing,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.testTag("auth_sync_now_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync Now")
                        }
                    }

                    OutlinedButton(
                        onClick = { viewModel.signOut() },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("auth_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { showAuthDialog = true },
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_auth_dialog_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PureWhiteCta,
                            contentColor = ObsidianInk
                        )
                    ) {
                        Text("Sign In with Google / Email", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { viewModel.signInAnonymously() },
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.testTag("guest_sign_in_button")
                    ) {
                        Text("Guest", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            authState.errorMessage?.let { error ->
                Spacer(modifier = Modifier.height(10.dp))
                ErrorStateBanner(message = error)
            }
        }
    }

    if (showAuthDialog) {
        AuthDialog(
            viewModel = viewModel,
            onDismiss = {
                viewModel.clearAuthError()
                showAuthDialog = false
            }
        )
    }
}

internal fun formatCloudSyncLabel(
    isAnonymous: Boolean,
    isSignedIn: Boolean,
    status: CloudSyncStatus
): String {
    if (!isSignedIn) return "Sign in with Google to back up your trees & study data"
    if (isAnonymous) return "Guest session · Local device storage only"
    return when (status) {
        is CloudSyncStatus.Syncing -> status.message
        is CloudSyncStatus.Synced -> {
            val formatted = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(status.lastSyncAtMillis))
            "Cloud synced at $formatted"
        }
        is CloudSyncStatus.OfflinePending -> {
            if (status.pendingCount > 0) {
                "Offline · ${status.pendingCount} pending change${if (status.pendingCount == 1) "" else "s"} queued"
            } else {
                "Offline · Ready to sync when connected"
            }
        }
        is CloudSyncStatus.SyncError -> status.message
        CloudSyncStatus.LocalOnly -> "Signed in · Waiting for cloud sync"
    }
}

@Composable
fun AuthDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var isSignUp by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val defaultWebClientId = stringResource(R.string.default_web_client_id)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isSignUp) "Create FoXus Account" else "Sign in to FoXus",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Sign in with your Google account to verify your identity and sync your Forest & Study Planner across devices.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        viewModel.signInWithGoogle(
                            context = context,
                            serverClientId = defaultWebClientId,
                            onSuccess = onDismiss
                        )
                    },
                    enabled = !authState.isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("google_sign_in_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Continue with Google", fontWeight = FontWeight.SemiBold)
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                    Text(
                        text = "  or email  ",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Address") },
                    leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_email_input")
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_password_input")
                )

                if (password.isNotEmpty() && password.length < 6) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Password must be at least 6 characters",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                authState.errorMessage?.let { err ->
                    Spacer(modifier = Modifier.height(10.dp))
                    ErrorStateBanner(message = err)
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    TextButton(onClick = { isSignUp = !isSignUp }) {
                        Text(
                            text = if (isSignUp) "Already have an account? Sign In"
                            else "Don't have an account? Create Account",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (email.isNotBlank() && password.isNotBlank()) {
                        if (isSignUp) {
                            viewModel.signUpWithEmail(email.trim(), password) { onDismiss() }
                        } else {
                            viewModel.signInWithEmail(email.trim(), password) { onDismiss() }
                        }
                    }
                },
                enabled = !authState.isLoading && email.isNotBlank() && password.length >= 6,
                modifier = Modifier.testTag("auth_submit_button")
            ) {
                if (authState.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text(if (isSignUp) "Create Account" else "Sign In")
                }
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}
