package com.example.presentation.admin

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Payment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SwapHoriz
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.blocking.BlockerPrefsStore
import com.example.data.sync.AppUpdateConfig
import com.example.data.sync.OwnerBillingConfig
import com.example.domain.admin.OtaUpdateUrlHelper
import com.example.domain.admin.OwnerAdminPolicy
import com.example.presentation.MainViewModel
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldAmbientBackdrop
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.EmeraldPillSwitch
import com.example.ui.theme.ErrorStateBanner
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GoldPro
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.PureWhiteCta

@Composable
fun OwnerAdminScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val adminState by viewModel.adminConsoleState.collectAsStateWithLifecycle()
    val isAdminUser by viewModel.isAdminUser.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val ownerBilling by viewModel.ownerBillingConfig.collectAsStateWithLifecycle()
    val remoteUpdateCfg by viewModel.appUpdateConfig.collectAsStateWithLifecycle()
    val playBillingState by viewModel.playBillingState.collectAsStateWithLifecycle()
    val blockerRuntime by BlockerPrefsStore.runtimeFlow.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val autoVerifyNotifEnabled = remember(context) {
        com.example.notifications.OwnerUpiNotificationListener.isNotificationAccessEnabled(context)
    }
    val mufinPayPkg = remember(context) {
        com.example.notifications.OwnerUpiNotificationListener.findInstalledMufinPayPackage(context)
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Overview, 1: Users, 2: Approvals & Billing, 3: Transfer & Audit, 4: System
    var userSearchQuery by remember { mutableStateOf("") }
    var userTierFilter by remember { mutableStateOf("ALL") } // ALL, PRO, FREE
    var transferFromInput by remember { mutableStateOf("") }
    var transferToInput by remember { mutableStateOf("") }
    var transferNoteInput by remember { mutableStateOf("") }
    var upiIdInput by remember(ownerBilling.upiId) { mutableStateOf(ownerBilling.upiId) }
    var payeeNameInput by remember(ownerBilling.payeeName) { mutableStateOf(ownerBilling.payeeName) }
    var merchantCodeInput by remember(ownerBilling.merchantCode) { mutableStateOf(ownerBilling.merchantCode) }
    var yearlyPriceInput by remember(ownerBilling.yearlyPriceInr) { mutableStateOf(ownerBilling.yearlyPriceInr.toString()) }
    var monthlyPriceInput by remember(ownerBilling.monthlyPriceInr) { mutableStateOf(ownerBilling.monthlyPriceInr.toString()) }
    var promoEnabledInput by remember(ownerBilling.promoEnabled) { mutableStateOf(ownerBilling.promoEnabled) }
    var promoDiscountInput by remember(ownerBilling.promoDiscountPercent) { mutableStateOf(ownerBilling.promoDiscountPercent.toString()) }
    var promoDurationHoursInput by remember { mutableStateOf("24") }
    var receiptWebhookInput by remember(ownerBilling.receiptWebhookUrl) { mutableStateOf(ownerBilling.receiptWebhookUrl) }
    var ownerEmailInput by remember(ownerBilling.ownerNotificationEmail) { mutableStateOf(ownerBilling.ownerNotificationEmail) }
    var razorpayKeyInput by remember(ownerBilling.razorpayKeyId) { mutableStateOf(ownerBilling.razorpayKeyId) }
    var razorpayLinkInput by remember(ownerBilling.razorpayPaymentLink) { mutableStateOf(ownerBilling.razorpayPaymentLink) }
    var officialQrBase64Input by remember(ownerBilling.officialQrBase64) { mutableStateOf(ownerBilling.officialQrBase64) }
    var savedBanner by remember { mutableStateOf(false) }
    var scriptCopiedBanner by remember { mutableStateOf(false) }

    val qrPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val raw = android.graphics.BitmapFactory.decodeStream(stream)
                    if (raw != null) {
                        val maxSide = maxOf(raw.width, raw.height).coerceAtLeast(1)
                        val scale = if (maxSide > 420) 420f / maxSide.toFloat() else 1f
                        val scaled = if (scale < 1f) {
                            android.graphics.Bitmap.createScaledBitmap(
                                raw,
                                (raw.width * scale).toInt().coerceAtLeast(1),
                                (raw.height * scale).toInt().coerceAtLeast(1),
                                true
                            )
                        } else raw
                        val bos = java.io.ByteArrayOutputStream()
                        scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 78, bos)
                        officialQrBase64Input = android.util.Base64.encodeToString(bos.toByteArray(), android.util.Base64.NO_WRAP)
                        savedBanner = false
                    }
                }
            }
        }
    }

    var updateVersionCodeInput by remember(remoteUpdateCfg.latestVersionCode) {
        mutableStateOf(
            (remoteUpdateCfg.latestVersionCode.takeIf { it > 0 } ?: (BuildConfig.VERSION_CODE + 1)).toString()
        )
    }
    var updateVersionNameInput by remember(remoteUpdateCfg.latestVersionName) {
        mutableStateOf(remoteUpdateCfg.latestVersionName.ifBlank { BuildConfig.VERSION_NAME })
    }
    var updateApkUrlInput by remember(remoteUpdateCfg.apkDownloadUrl) { mutableStateOf(remoteUpdateCfg.apkDownloadUrl) }
    var updateNotesInput by remember(remoteUpdateCfg.releaseNotes) { mutableStateOf(remoteUpdateCfg.releaseNotes) }
    var updateForce by remember(remoteUpdateCfg.forceUpdate) { mutableStateOf(remoteUpdateCfg.forceUpdate) }
    var updatePublishMsg by remember { mutableStateOf<String?>(null) }
    var rulesCopiedBanner by remember { mutableStateOf(false) }

    var pickedApkUri by remember { mutableStateOf<Uri?>(null) }
    var pickedApkLabel by remember { mutableStateOf<String?>(null) }
    var githubRepoInput by remember { mutableStateOf(BlockerPrefsStore.getGitHubRepoSlug(context)) }
    var githubTokenInput by remember { mutableStateOf(BlockerPrefsStore.getGitHubToken(context)) }
    var isUploadingApk by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableStateOf(0f) }

    val apkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pickedApkUri = uri
            pickedApkLabel = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected APK"
            updatePublishMsg = "APK ready: $pickedApkLabel"
        }
    }

    LaunchedEffect(isAdminUser) {
        if (isAdminUser) {
            viewModel.refreshAdminDashboard()
        }
    }

    if (!isAdminUser) {
        EmeraldAmbientBackdrop(modifier = modifier.testTag("owner_admin_denied_screen")) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = Color(0xFFEF5350), modifier = Modifier.size(36.dp))
                        Text(
                            text = "Administrator Access Required",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "This dashboard is strictly protected by Role-Based Access Control and is unavailable to standard accounts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFA5AEA8)
                        )
                        Button(
                            onClick = onBack,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk)
                        ) {
                            Text("Go Back", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        return
    }

    EmeraldAmbientBackdrop(modifier = modifier.testTag("owner_admin_screen")) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 36.dp, start = 20.dp, end = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "admin_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Owner Admin Console",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Surface(shape = RoundedCornerShape(8.dp), color = GoldPro) {
                                    Text("OWNER", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = ObsidianInk, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                            Text(
                                text = "Lakshay Kumar · Full User, Payment & Guard Powers",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldBright
                            )
                        }
                    }

                    IconButton(onClick = { viewModel.refreshAdminDashboard() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = EmeraldBright)
                    }
                }
            }

            // Clean Scrollable Admin Navigation Bar
            item(key = "admin_tabs") {
                val pendingCount = adminState.pendingClaims.count { it.status == "PENDING" }
                val tabs = listOf(
                    "Overview",
                    "Users (${adminState.users.size})",
                    if (pendingCount > 0) "Approvals ($pendingCount)" else "Approvals",
                    "Transfer & Audit",
                    "System"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) PureWhiteCta else Color(0xFF0E1712),
                            border = BorderStroke(1.dp, if (active) PureWhiteCta else GlassBorderSubtle),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedTab = idx }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (active) ObsidianInk else Color(0xFFD5DFD9),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            adminState.errorMessage?.let { err ->
                item(key = "admin_error") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ErrorStateBanner(message = err)
                        if (err.contains("PERMISSION_DENIED", ignoreCase = true) || err.contains("permission", ignoreCase = true)) {
                            LiquidGlassCard(highlighted = true, cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Fix Firestore PERMISSION_DENIED Now",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = AmberWarning
                                    )
                                    Text(
                                        text = "Signed in as: ${authState.user?.email ?: "Not signed in"} (UID: ${authState.user?.uid ?: "none"}). Tap below to copy Firestore Rules already containing your exact signed-in email & UID, then paste in Firebase Console -> Firestore -> Rules -> Publish.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = {
                                            val rules = OwnerAdminPolicy.buildFirestoreSecurityRules(
                                                currentEmail = authState.user?.email,
                                                currentUid = authState.user?.uid
                                            )
                                            clipboard.setText(AnnotatedString(rules))
                                            rulesCopiedBanner = true
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = ObsidianInk),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (rulesCopiedBanner) "Rules Copied! Paste in Firebase Console -> Publish" else "Copy Exact Firestore Rules for My Account",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    item(key = "admin_overview_grid") {
                        val proCount = adminState.users.count { it.proUnlocked }
                        val freeCount = (adminState.users.size - proCount).coerceAtLeast(0)
                        val pendingClaimsCount = adminState.pendingClaims.count { it.status == "PENDING" }
                        val totalHours = adminState.users.sumOf { it.totalFocusMinutes } / 60L

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (adminState.isLoading) {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth().height(3.dp),
                                    color = EmeraldElectric,
                                    trackColor = Color(0x22FFFFFF)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                LiquidGlassCard(cornerRadius = 18.dp, modifier = Modifier.weight(1f)) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        AdminMetricCol("Total Users", "${adminState.users.size}")
                                        Text("$freeCount free accounts", style = MaterialTheme.typography.labelSmall, color = Color(0xFF98A39C))
                                    }
                                }
                                LiquidGlassCard(cornerRadius = 18.dp, modifier = Modifier.weight(1f)) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        AdminMetricCol("Active PRO", "$proCount")
                                        Text("${adminState.rooms.size} live study rooms", style = MaterialTheme.typography.labelSmall, color = Color(0xFF98A39C))
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                LiquidGlassCard(cornerRadius = 18.dp, modifier = Modifier.weight(1f)) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        AdminMetricCol("Pending Claims", "$pendingClaimsCount")
                                        Text("Awaiting admin check", style = MaterialTheme.typography.labelSmall, color = Color(0xFF98A39C))
                                    }
                                }
                                LiquidGlassCard(cornerRadius = 18.dp, modifier = Modifier.weight(1f)) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        AdminMetricCol("Focus Hours", "${totalHours}h")
                                        Text("${adminState.auditLogs.size} recent audit logs", style = MaterialTheme.typography.labelSmall, color = Color(0xFF98A39C))
                                    }
                                }
                            }
                        }
                    }

                    item(key = "overview_recent_activity_hdr") {
                        Text(
                            text = "Recent Administrative Activity",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                    if (adminState.auditLogs.isEmpty()) {
                        item(key = "overview_empty_audit") {
                            LiquidGlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "No audit events recorded yet. Approvals, PRO grants, revocations, and transfers appear here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF98A39C),
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(adminState.auditLogs.take(8), key = { "ov_${it.id}" }) { log ->
                            LiquidGlassCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(log.action, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = EmeraldElectric)
                                        Text(log.targetEmail.ifBlank { log.targetUid.take(10) }, style = MaterialTheme.typography.labelSmall, color = GoldPro)
                                    }
                                    Text(log.details, style = MaterialTheme.typography.bodySmall, color = Color(0xFFD5DFD9))
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item(key = "users_search_filters") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = userSearchQuery,
                                onValueChange = { userSearchQuery = it },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = EmeraldElectric) },
                                placeholder = { Text("Search users by name, email, or UID...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("ALL" to "All (${adminState.users.size})", "PRO" to "PRO (${adminState.users.count { it.proUnlocked }})", "FREE" to "Free (${adminState.users.count { !it.proUnlocked }})").forEach { (key, label) ->
                                    val sel = userTierFilter == key
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (sel) EmeraldElectric else Color(0xFF121C16),
                                        border = BorderStroke(1.dp, if (sel) EmeraldElectric else GlassBorderSubtle),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { userTierFilter = key }
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (sel) ObsidianInk else Color.White,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val filteredUsers = adminState.users.filter { user ->
                        val matchesTier = when (userTierFilter) {
                            "PRO" -> user.proUnlocked
                            "FREE" -> !user.proUnlocked
                            else -> true
                        }
                        val q = userSearchQuery.trim()
                        val matchesQuery = q.isBlank() ||
                            user.displayName.contains(q, ignoreCase = true) ||
                            user.email.contains(q, ignoreCase = true) ||
                            user.uid.contains(q, ignoreCase = true)
                        matchesTier && matchesQuery
                    }

                    if (filteredUsers.isEmpty()) {
                        item(key = "users_empty_filtered") {
                            LiquidGlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = if (adminState.isLoading) "Loading user directory..." else "No users match \"$userSearchQuery\" ($userTierFilter).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF98A39C),
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(filteredUsers, key = { it.uid }) { user ->
                            LiquidGlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = user.displayName,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = user.email.ifBlank { user.uid },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldElectric,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Focus ${user.totalFocusMinutes}m · Lvl ${user.forestLevel} · ${user.treeCount} trees",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = if (user.proUnlocked) "PRO" else "FREE",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                color = if (user.proUnlocked) GoldPro else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(end = 6.dp)
                                            )
                                            EmeraldPillSwitch(
                                                checked = user.proUnlocked,
                                                onCheckedChange = { unlocked ->
                                                    viewModel.adminToggleUserPro(user.uid, unlocked)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item(key = "admin_upi_setup") {
                        LiquidGlassCard(highlighted = true, cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Payment, contentDescription = null, tint = GoldPro)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Direct Owner UPI Account Config",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "Configure your verified UPI ID so FoXus PRO payments from any UPI app (GPay, PhonePe, Paytm, FamApp) go straight to your account.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = upiIdInput,
                                    onValueChange = { upiIdInput = it; savedBanner = false },
                                    label = { Text("Owner UPI ID (e.g. name@okicici)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = payeeNameInput,
                                    onValueChange = { payeeNameInput = it; savedBanner = false },
                                    label = { Text("Payee Display Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = merchantCodeInput,
                                    onValueChange = { merchantCodeInput = it.filter { ch -> ch.isDigit() }.take(4); savedBanner = false },
                                    label = { Text("Merchant Code MCC (Optional — leave blank for personal UPI)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = yearlyPriceInput,
                                        onValueChange = { yearlyPriceInput = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Yearly (₹)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = monthlyPriceInput,
                                        onValueChange = { monthlyPriceInput = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Monthly (₹)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                OutlinedTextField(
                                    value = ownerEmailInput,
                                    onValueChange = { ownerEmailInput = it; savedBanner = false },
                                    label = { Text("Owner Alert Email (Waiting Payments & Receipts)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = receiptWebhookInput,
                                    onValueChange = { receiptWebhookInput = it; savedBanner = false },
                                    label = { Text("Free Email Webhook URL (Google Apps Script Web App)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = razorpayKeyInput,
                                    onValueChange = { razorpayKeyInput = it; savedBanner = false },
                                    label = { Text("Razorpay Key ID (rzp_live_... for zero-decline UPI/Card)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = razorpayLinkInput,
                                    onValueChange = { razorpayLinkInput = it; savedBanner = false },
                                    label = { Text("Razorpay / Payment Link URL (optional, https://rzp.io/...)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { qrPickerLauncher.launch("image/*") },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = if (officialQrBase64Input.isNotBlank()) "Change Official QR Photo" else "Upload MufinPay QR Photo",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (officialQrBase64Input.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = { officialQrBase64Input = ""; savedBanner = false },
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Text("Clear QR", fontSize = 11.sp, color = AmberWarning)
                                        }
                                    }
                                }
                                if (officialQrBase64Input.isNotBlank()) {
                                    Text(
                                        text = "Official QR Photo loaded (${(officialQrBase64Input.length / 1024).coerceAtLeast(1)} KB) — tap Save below so all users see your real MufinPay QR!",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldBright
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(OwnerAdminPolicy.GOOGLE_APPS_SCRIPT_EMAIL_TEMPLATE))
                                        scriptCopiedBanner = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (scriptCopiedBanner) "Script Copied! Deploy in script.google.com -> Web App" else "Copy Free Gmail Receipt Script (100% Free)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Enable Home & Paywall Promo Banner",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color.White
                                        )
                                        Text(
                                            text = "Shows real promotional discount & optional live countdown",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF98A39C)
                                        )
                                    }
                                    EmeraldPillSwitch(
                                        checked = promoEnabledInput,
                                        onCheckedChange = { promoEnabledInput = it; savedBanner = false }
                                    )
                                }
                                if (promoEnabledInput) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = promoDiscountInput,
                                            onValueChange = { promoDiscountInput = it.filter(Char::isDigit); savedBanner = false },
                                            label = { Text("Discount %") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = promoDurationHoursInput,
                                            onValueChange = { promoDurationHoursInput = it.filter(Char::isDigit); savedBanner = false },
                                            label = { Text("Valid Hours (0=No Timer)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        val hoursVal = promoDurationHoursInput.toLongOrNull() ?: 0L
                                        val promoEnds = if (promoEnabledInput && hoursVal > 0L) {
                                            System.currentTimeMillis() + hoursVal * 3600_000L
                                        } else 0L
                                        viewModel.saveOwnerBillingConfig(
                                            OwnerBillingConfig(
                                                upiId = upiIdInput.trim(),
                                                payeeName = payeeNameInput.trim().ifBlank { "Lakshay Kumar" },
                                                merchantCode = merchantCodeInput.trim(),
                                                yearlyPriceInr = yearlyPriceInput.toIntOrNull() ?: 299,
                                                monthlyPriceInr = monthlyPriceInput.toIntOrNull() ?: 99,
                                                promoEnabled = promoEnabledInput,
                                                promoDiscountPercent = (promoDiscountInput.toIntOrNull() ?: 70).coerceIn(5, 95),
                                                promoEndsAtEpochMs = promoEnds,
                                                receiptWebhookUrl = receiptWebhookInput.trim(),
                                                ownerNotificationEmail = ownerEmailInput.trim().ifBlank { "lakshaykumar734@gmail.com" },
                                                razorpayKeyId = razorpayKeyInput.trim(),
                                                razorpayPaymentLink = razorpayLinkInput.trim(),
                                                officialQrBase64 = officialQrBase64Input.trim()
                                            )
                                        )
                                        savedBanner = true
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Save Payment Settings to Cloud", fontWeight = FontWeight.Bold)
                                }
                                if (savedBanner) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Updated owner payment configuration cleanly.", style = MaterialTheme.typography.labelSmall, color = EmeraldBright)
                                    }
                                }
                            }
                        }
                    }

                    // Pending Student UTR Claims Queue
                    item(key = "admin_pending_claims_hdr") {
                        Text(
                            text = "UPI Verification Requests (${adminState.pendingClaims.count { it.status == "PENDING" }})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    if (adminState.pendingClaims.isEmpty()) {
                        item(key = "no_claims") {
                            LiquidGlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "No UTR payment verification claims yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(adminState.pendingClaims, key = { it.claimId }) { claim ->
                            LiquidGlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${claim.displayName} • ₹${claim.amountInr} (${claim.planLabel})",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "UTR: ${claim.utrNumber} · ${claim.email}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldBright
                                        )
                                    }
                                    if (claim.status == "PENDING") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedButton(
                                                onClick = { viewModel.adminResolveUpiClaim(claim.claimId, claim.uid, false) },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Text("Reject", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEF5350))
                                            }
                                            Button(
                                                onClick = { viewModel.adminResolveUpiClaim(claim.claimId, claim.uid, true) },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = ObsidianInk),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text("Approve", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    } else {
                                        Text(claim.status, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9EA8A2))
                                    }
                                }
                            }
                        }
                    }

                    // Auto-Verify Incoming UPI Notifications on Owner Phone
                    item(key = "admin_upi_autoverify") {
                        LiquidGlassCard(highlighted = autoVerifyNotifEnabled, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Auto-Verify MufinPay & UPI Payments (Owner Phone)",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = buildString {
                                        append(
                                            if (autoVerifyNotifEnabled) {
                                                "ACTIVE: Incoming MufinPay, GPay, PhonePe, Paytm & Bank SMS credit alerts automatically approve matching student claims and send PRO receipts."
                                            } else {
                                                "Enable Notification Access for FoXus on your phone (and keep MufinPay app notifications ON) so incoming ₹${ownerBilling.yearlyPriceInr}/₹${ownerBilling.monthlyPriceInr} alerts auto-unlock student PRO."
                                            }
                                        )
                                        append(
                                            if (mufinPayPkg != null) {
                                                "\n• MufinPay app detected ($mufinPayPkg)"
                                            } else {
                                                "\n• MufinPay app not detected on this device yet (SMS/bank alerts still checked)"
                                            }
                                        )
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (autoVerifyNotifEnabled) EmeraldBright else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = if (autoVerifyNotifEnabled) "Notification Listener" else "Enable MufinPay Verify",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (mufinPayPkg != null) {
                                        OutlinedButton(
                                            onClick = {
                                                runCatching {
                                                    context.packageManager.getLaunchIntentForPackage(mufinPayPkg)?.let { launchIntent ->
                                                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        context.startActivity(launchIntent)
                                                    }
                                                }
                                            }
                                        ) {
                                            Text("Open MufinPay", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = GoldPro)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Google Play Console Diagnostics moved strictly inside Owner Admin!
                    item(key = "admin_play_console") {
                        LiquidGlassCard(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.ShoppingBag, contentDescription = null, tint = EmeraldElectric)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Google Play Console Billing (Admin Only)", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                }
                                Text(
                                    text = "${playBillingState.statusLabel} • ${playBillingState.detailMessage}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(onClick = { viewModel.reconnectPlayBilling() }) {
                                    Text("Reconnect Play Billing")
                                }
                            }
                        }
                    }
                }

                3 -> {
                    item(key = "admin_pro_transfer_card") {
                        LiquidGlassCard(highlighted = true, cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = GoldPro)
                                    Text(
                                        text = "Admin-Only PRO Transfer",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                                Text(
                                    text = "Safely transfer or grant PRO entitlement between verified accounts. All actions are server-authorized via Firestore RBAC and logged.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFA5AEA8)
                                )
                                OutlinedTextField(
                                    value = transferFromInput,
                                    onValueChange = { transferFromInput = it; viewModel.clearAdminTransferMessage() },
                                    label = { Text("Source Account Email / UID (optional revoke)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = transferToInput,
                                    onValueChange = { transferToInput = it; viewModel.clearAdminTransferMessage() },
                                    label = { Text("Destination Account Email or UID *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = transferNoteInput,
                                    onValueChange = { transferNoteInput = it },
                                    label = { Text("Reason / Audit Note (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        viewModel.adminTransferPro(
                                            fromEmailOrUid = transferFromInput,
                                            toEmailOrUid = transferToInput,
                                            note = transferNoteInput
                                        )
                                    },
                                    enabled = transferToInput.isNotBlank() && !adminState.isTransferringPro,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (adminState.isTransferringPro) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ObsidianInk)
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    Text("Execute Admin PRO Transfer", fontWeight = FontWeight.Bold)
                                }
                                adminState.transferResultMessage?.let { msg ->
                                    val isErr = msg.contains("denied", ignoreCase = true) ||
                                        msg.contains("not found", ignoreCase = true) ||
                                        msg.contains("fail", ignoreCase = true) ||
                                        msg.contains("cannot", ignoreCase = true) ||
                                        msg.contains("already", ignoreCase = true)
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isErr) Color(0xFFEF5350) else EmeraldBright
                                    )
                                }
                            }
                        }
                    }

                    item(key = "admin_audit_hdr") {
                        Text(
                            text = "Immutable Audit Log (${adminState.auditLogs.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                    if (adminState.auditLogs.isEmpty()) {
                        item(key = "empty_audit_tab") {
                            LiquidGlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "No administrative audit records yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF98A39C),
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(adminState.auditLogs, key = { "audit_${it.id}" }) { log ->
                            LiquidGlassCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(log.action, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = GoldPro)
                                        Text("By ${log.actorEmail.ifBlank { log.actorUid.take(8) }}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF98A39C))
                                    }
                                    Text("Target: ${log.targetEmail.ifBlank { log.targetUid }}", style = MaterialTheme.typography.labelSmall, color = EmeraldElectric)
                                    Text(log.details, style = MaterialTheme.typography.bodySmall, color = Color.White)
                                }
                            }
                        }
                    }
                }

                4 -> {
                    item(key = "admin_ota_update") {
                        LiquidGlassCard(highlighted = true, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Push App Update (To All Older APKs)", fontWeight = FontWeight.Bold, color = GoldPro)
                                Text(
                                    text = "Publish your new APK link & version here. Every user on an older FoXus APK will immediately receive an Update prompt.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = updateVersionCodeInput,
                                        onValueChange = { updateVersionCodeInput = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Version Code") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = updateVersionNameInput,
                                        onValueChange = { updateVersionNameInput = it },
                                        label = { Text("Version Name") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Text(
                                    text = "Direct APK Upload (Free via GitHub Releases) OR paste a GitHub Release / Google Drive ('Anyone with link') URL:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = githubRepoInput,
                                    onValueChange = { githubRepoInput = it },
                                    label = { Text("GitHub Repo for Free APK Hosting (username/repo)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = githubTokenInput,
                                    onValueChange = { githubTokenInput = it },
                                    label = { Text("GitHub Token (stored only on this Owner device)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedButton(
                                    onClick = { apkPickerLauncher.launch(arrayOf("*/*")) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (pickedApkLabel != null) "Selected: $pickedApkLabel (Tap to change)" else "Select FoXus .APK File from Phone",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (pickedApkUri != null) {
                                    Button(
                                        enabled = !isUploadingApk,
                                        onClick = {
                                            val uri = pickedApkUri ?: return@Button
                                            val targetVerCode = (updateVersionCodeInput.toIntOrNull() ?: BuildConfig.VERSION_CODE)
                                                .coerceAtLeast(BuildConfig.VERSION_CODE)
                                            val targetVerName = updateVersionNameInput.trim().ifBlank { BuildConfig.VERSION_NAME }
                                            isUploadingApk = true
                                            uploadProgress = 0.05f
                                            updatePublishMsg = "Uploading full APK & pushing live notification..."
                                            viewModel.uploadApkUriAndPushUpdate(
                                                apkUri = uri,
                                                repoSlug = githubRepoInput,
                                                githubToken = githubTokenInput,
                                                versionCode = targetVerCode,
                                                versionName = targetVerName,
                                                releaseNotes = updateNotesInput.trim(),
                                                forceUpdate = updateForce,
                                                onProgress = { pct -> uploadProgress = pct },
                                                onResult = { res ->
                                                    isUploadingApk = false
                                                    if (res.isSuccess) {
                                                        updateApkUrlInput = res.getOrNull().orEmpty()
                                                        updatePublishMsg = "APK uploaded & pushed live! All older devices will notify & prompt update."
                                                    } else {
                                                        updatePublishMsg = res.exceptionOrNull()?.localizedMessage ?: "APK upload failed."
                                                    }
                                                }
                                            )
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = GoldPro, contentColor = ObsidianInk),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(if (isUploadingApk) "Uploading ${(uploadProgress * 100).toInt()}%..." else "Upload APK & Push Update to All Devices", fontWeight = FontWeight.Bold)
                                    }
                                    if (isUploadingApk) {
                                        LinearProgressIndicator(
                                            progress = { uploadProgress },
                                            modifier = Modifier.fillMaxWidth(),
                                            color = GoldPro
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = updateApkUrlInput,
                                    onValueChange = { updateApkUrlInput = OtaUpdateUrlHelper.normalizeFreeHostUrl(it) },
                                    label = { Text("Direct APK URL (Auto-filled on Upload or paste Drive/GitHub link)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = updateNotesInput,
                                    onValueChange = { updateNotesInput = it },
                                    label = { Text("What's New / Release Notes") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Force Required Update", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                    EmeraldPillSwitch(checked = updateForce, onCheckedChange = { updateForce = it })
                                }
                                Button(
                                    onClick = {
                                        viewModel.publishAppUpdateConfig(
                                            AppUpdateConfig(
                                                latestVersionCode = updateVersionCodeInput.toIntOrNull() ?: BuildConfig.VERSION_CODE,
                                                latestVersionName = updateVersionNameInput.trim().ifBlank { BuildConfig.VERSION_NAME },
                                                apkDownloadUrl = updateApkUrlInput.trim(),
                                                releaseNotes = updateNotesInput.trim(),
                                                forceUpdate = updateForce
                                            )
                                        ) { res ->
                                            updatePublishMsg = if (res.isSuccess) {
                                                "Update published live to all older APKs!"
                                            } else {
                                                res.exceptionOrNull()?.localizedMessage ?: "Failed to publish update."
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Push Update to All Devices", fontWeight = FontWeight.Bold)
                                }
                                updatePublishMsg?.let { msg ->
                                    val isPermErr = msg.contains("permission", ignoreCase = true) || msg.contains("PERMISSION_DENIED", ignoreCase = true)
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isPermErr) AmberWarning else EmeraldBright
                                    )
                                    if (isPermErr) {
                                        OutlinedButton(
                                            onClick = {
                                                val rules = OwnerAdminPolicy.buildFirestoreSecurityRules(
                                                    currentEmail = authState.user?.email,
                                                    currentUid = authState.user?.uid
                                                )
                                                clipboard.setText(AnnotatedString(rules))
                                                rulesCopiedBanner = true
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = if (rulesCopiedBanner) "Rules Copied! Paste in Firebase Console -> Publish" else "Copy Exact Firestore Rules for Push Updates",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldBright
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "admin_controls") {
                        LiquidGlassCard(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Blocker & Security Telemetry", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    text = "Adult Blocked: ${blockerRuntime.adultBlockedTotal} | Shorts/Reels Blocked: ${blockerRuntime.shortsBlockedTotal} | Total Shield Events: ${blockerRuntime.blockedAttemptsTotal}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldBright
                                )
                                Text(
                                    text = "Admin Access Grant Rules note: Ensure Firestore rules permit the owner's email or admin UID to read `users` and write `app_config/billing`.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberWarning
                                )
                            }
                        }
                    }

                    item(key = "admin_rooms_header") {
                        Text(
                            text = "Live Study Rooms (${adminState.rooms.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    items(adminState.rooms, key = { it.roomCode }) { room ->
                        LiquidGlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${room.roomName} (${room.roomCode})", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    Text("Host: ${room.hostName} · ${room.durationMinutes}m · ${room.status.name}", style = MaterialTheme.typography.labelSmall, color = EmeraldElectric)
                                }
                                Icon(Icons.Rounded.Groups, contentDescription = null, tint = EmeraldBright)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminMetricCol(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = EmeraldBright)
    }
}
