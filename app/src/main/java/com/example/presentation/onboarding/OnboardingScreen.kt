package com.example.presentation.onboarding

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.blocking.BlockerPrefsStore
import com.example.domain.blocking.BlockerConfig
import com.example.domain.profile.CartoonAvatarCatalog
import com.example.lock.FocusDeviceAdminReceiver
import com.example.presentation.MainViewModel
import com.example.presentation.profile.CartoonAvatarCanvas
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AppBrandIcon
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.ErrorStateBanner
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GoldPro
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.PureWhiteCta
import com.example.ui.theme.RedInterrupted
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

private enum class OnboardingStep {
    RADAR_WELCOME,
    EKUU_GREETING,
    SHOWCASE_SHORTS,
    SHOWCASE_NOTIFICATIONS,
    SHOWCASE_STRICT_LOCK,
    PERMISSIONS_INTRO,
    PERMISSIONS_CHECKLIST
}

@Composable
fun OnboardingScreen(
    viewModel: MainViewModel? = null,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val authState = viewModel?.authState?.collectAsStateWithLifecycle()?.value

    var currentStep by remember { mutableStateOf(OnboardingStep.RADAR_WELCOME) }
    var showLoginSheet by remember { mutableStateOf(false) }
    var showEmailFallback by remember { mutableStateOf(false) }
    var showWhyPermissionsSheet by remember { mutableStateOf(false) }
    var showToggleGuideTarget by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    var usageGranted by remember { mutableStateOf(BlockerPrefsStore.hasUsageStatsPermission(context)) }
    var overlayGranted by remember { mutableStateOf(BlockerPrefsStore.hasOverlayPermission(context)) }
    var accessibilityGranted by remember { mutableStateOf(BlockerPrefsStore.hasAccessibilityPermission(context)) }
    var batteryGranted by remember { mutableStateOf(BlockerPrefsStore.isIgnoringBatteryOptimizations(context)) }
    var adminActive by remember { mutableStateOf(isDeviceAdminActive(context)) }
    var notifGranted by remember {
        mutableStateOf(com.example.notifications.MotivationalNotificationScheduler.hasNotificationPermission(context))
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted || com.example.notifications.MotivationalNotificationScheduler.hasNotificationPermission(context)
        if (notifGranted) {
            com.example.notifications.MotivationalNotificationScheduler.schedulePeriodic(context)
        }
    }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        adminActive = isDeviceAdminActive(context)
        if (!adminActive) {
            Toast.makeText(
                context,
                "Enable FoXus under Device Admin Apps if prompted.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                usageGranted = BlockerPrefsStore.hasUsageStatsPermission(context)
                overlayGranted = BlockerPrefsStore.hasOverlayPermission(context)
                accessibilityGranted = BlockerPrefsStore.hasAccessibilityPermission(context)
                batteryGranted = BlockerPrefsStore.isIgnoringBatteryOptimizations(context)
                adminActive = isDeviceAdminActive(context)
                notifGranted = com.example.notifications.MotivationalNotificationScheduler.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(authState?.user) {
        if (authState?.user != null && currentStep == OnboardingStep.RADAR_WELCOME && showLoginSheet) {
            delay(550L)
            showLoginSheet = false
            currentStep = OnboardingStep.EKUU_GREETING
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF07130A), Color(0xFF060E08), Color(0xFF040905))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("onboarding_screen")
    ) {
        AnimatedContent(
            targetState = currentStep,
            transitionSpec = {
                fadeIn(tween(240, easing = FastOutSlowInEasing)) togetherWith fadeOut(tween(160))
            },
            label = "onboarding_step_transition"
        ) { step ->
            when (step) {
                OnboardingStep.RADAR_WELCOME -> RadarWelcomeStep(
                    isDimmed = showLoginSheet,
                    onGetStarted = {
                        if (authState?.user != null) {
                            currentStep = OnboardingStep.EKUU_GREETING
                        } else {
                            showLoginSheet = true
                        }
                    }
                )

                OnboardingStep.EKUU_GREETING -> {
                    val userName = authState?.user?.displayName?.takeIf { it.isNotBlank() }
                        ?: authState?.user?.email?.substringBefore('@')?.uppercase()
                        ?: "STUDENT"
                    EkuuGreetingStep(
                        greetingTitle = "Hi, $userName! I'm Ekuu. 👋\nYour focus coach!",
                        ctaLabel = "Continue",
                        onContinue = { currentStep = OnboardingStep.SHOWCASE_SHORTS }
                    )
                }

                OnboardingStep.SHOWCASE_SHORTS -> ShowcaseShortsStep(
                    onContinue = { currentStep = OnboardingStep.SHOWCASE_NOTIFICATIONS }
                )

                OnboardingStep.SHOWCASE_NOTIFICATIONS -> ShowcaseNotificationsStep(
                    onContinue = { currentStep = OnboardingStep.SHOWCASE_STRICT_LOCK }
                )

                OnboardingStep.SHOWCASE_STRICT_LOCK -> ShowcaseStrictLockStep(
                    onContinue = { currentStep = OnboardingStep.PERMISSIONS_INTRO }
                )

                OnboardingStep.PERMISSIONS_INTRO -> EkuuGreetingStep(
                    greetingTitle = "We need a few permissions to\nhelp you block distractions",
                    ctaLabel = "Complete the last step",
                    onContinue = { currentStep = OnboardingStep.PERMISSIONS_CHECKLIST }
                )

                OnboardingStep.PERMISSIONS_CHECKLIST -> PermissionsChecklistStep(
                    usageGranted = usageGranted,
                    overlayGranted = overlayGranted,
                    accessibilityGranted = accessibilityGranted,
                    batteryGranted = batteryGranted,
                    adminActive = adminActive,
                    notifGranted = notifGranted,
                    onAllowNotifications = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            notifGranted = true
                        }
                    },
                    onAllowUsage = {
                        showToggleGuideTarget = "Usage Access" to {
                            openSystemPermission(context, Settings.ACTION_USAGE_ACCESS_SETTINGS)
                        }
                    },
                    onAllowOverlay = {
                        showToggleGuideTarget = "Display over other apps" to {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            openIntentSafely(context, intent)
                        }
                    },
                    onAllowAccessibility = {
                        showToggleGuideTarget = "FoXus Accessibility Shield" to {
                            openSystemPermission(context, Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        }
                    },
                    onAllowBattery = {
                        val intent = Intent(
                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:${context.packageName}")
                        )
                        openIntentSafely(context, intent)
                    },
                    onAllowDeviceAdmin = {
                        val adminComponent = ComponentName(context, FocusDeviceAdminReceiver::class.java)
                        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
                            putExtra(
                                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                "Prevents quitting or uninstalling FoXus while Strict Focus Mode is running."
                            )
                        }
                        try {
                            // Launch WITHOUT FLAG_ACTIVITY_NEW_TASK so Android DeviceAdminAdd accepts the result caller
                            deviceAdminLauncher.launch(intent)
                        } catch (_: Exception) {
                            Toast.makeText(
                                context,
                                "Opening Security settings — search 'Device admin apps' and turn on FoXus.",
                                Toast.LENGTH_LONG
                            ).show()
                            openSystemPermission(context, Settings.ACTION_SECURITY_SETTINGS)
                        }
                    },
                    onWhyPermissions = { showWhyPermissionsSheet = true },
                    onFinish = onFinished
                )
            }
        }

        // Google Sign-In Modal Bottom Sheet matching reference screenshot (`Welcome to FoXus!`)
        if (showLoginSheet && currentStep == OnboardingStep.RADAR_WELCOME) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .clickable(enabled = !showEmailFallback) { showLoginSheet = false }
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = Color(0xFF191D1A),
                    border = BorderStroke(1.dp, Color(0x26FFFFFF)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .clickable(enabled = false) {}
                ) {
                    GoogleLoginSheetContent(
                        viewModel = viewModel,
                        showEmailFallback = showEmailFallback,
                        onToggleEmailFallback = { showEmailFallback = !showEmailFallback },
                        onSkipGuestLocal = {
                            showLoginSheet = false
                            currentStep = OnboardingStep.EKUU_GREETING
                        }
                    )
                }
            }
        }

        showToggleGuideTarget?.let { (label, launchAction) ->
            ToggleGuideDialog(
                featureName = label,
                onDismiss = { showToggleGuideTarget = null },
                onGotIt = {
                    showToggleGuideTarget = null
                    launchAction()
                }
            )
        }

        if (showWhyPermissionsSheet) {
            WhyPermissionsDialog(onDismiss = { showWhyPermissionsSheet = false })
        }
    }
}

@Composable
private fun RadarWelcomeStep(
    isDimmed: Boolean,
    onGetStarted: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "radar_spin")
    val radarAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "radar_angle"
    )

    val rotatingFooters = remember {
        listOf(
            "Built for deep study focus ✨",
            "Your privacy matters to us 💚",
            "Block Shorts, Reels & Adult Content 🛡️",
            "Powered by Ekuu AI Coach 🚀"
        )
    }
    var footerIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2500L)
            footerIndex = (footerIndex + 1) % rotatingFooters.size
        }
    }

    val socialBadges = remember {
        listOf(
            Triple(BlockerConfig.PKG_INSTAGRAM, 205f, "Instagram"),
            Triple(BlockerConfig.PKG_YOUTUBE, 35f, "YouTube"),
            Triple(BlockerConfig.PKG_FACEBOOK, 130f, "Facebook"),
            Triple(BlockerConfig.PKG_SNAPCHAT, 265f, "Snapchat"),
            Triple(BlockerConfig.PKG_TWITTER, 320f, "X")
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (isDimmed) 0.28f else 1f)
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = EmeraldBright)) { append("Block distractions ") }
                append("and\nstudy better with FoXus")
            },
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 29.sp,
            lineHeight = 36.sp,
            color = Color.White,
            textAlign = TextAlign.Center
        )

        // Glowing Green Radar Sweep Scanner
        Box(
            modifier = Modifier.size(310.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension * 0.48f
                val center = Offset(size.width / 2f, size.height / 2f)

                drawCircle(color = Color(0xFF040805), radius = r, center = center)
                listOf(0.32f, 0.56f, 0.78f, 0.98f).forEach { ringFactor ->
                    drawCircle(
                        color = Color(0x18FFFFFF),
                        radius = r * ringFactor,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                rotate(degrees = radarAngle, pivot = center) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to Color.Transparent,
                            0.72f to Color.Transparent,
                            0.96f to EmeraldBright.copy(alpha = 0.28f),
                            1.0f to EmeraldBright.copy(alpha = 0.85f),
                            center = center
                        ),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = true,
                        topLeft = Offset(center.x - r, center.y - r),
                        size = Size(r * 2f, r * 2f)
                    )
                    drawLine(
                        color = EmeraldBright,
                        start = center,
                        end = Offset(center.x + r, center.y),
                        strokeWidth = 2.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Center FoXus Shield Emblem
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(EmeraldBright),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = ObsidianInk, modifier = Modifier.size(28.dp))
            }

            // Branded App Badges Muted Dynamically as Radar Sweeps Near
            socialBadges.forEach { (pkg, deg, label) ->
                val rad = Math.toRadians(deg.toDouble())
                val distDp = 104.dp
                val ox = (cos(rad) * distDp.value).dp
                val oy = (sin(rad) * distDp.value).dp
                val diff = kotlin.math.abs(((radarAngle - deg + 540f) % 360f) - 180f)
                val muted = diff < 55f
                Box(
                    modifier = Modifier
                        .offset(x = ox, y = oy)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (muted) Color(0xFF1C211E) else Color.Transparent)
                        .border(1.5.dp, Color(0x44FFFFFF), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (muted) {
                        Icon(Icons.Rounded.Block, contentDescription = null, tint = Color(0xFFB4BEB8), modifier = Modifier.size(22.dp))
                    } else {
                        AppBrandIcon(
                            packageName = pkg,
                            fallbackLabel = label,
                            size = 42.dp,
                            preferBrandedVector = false,
                            modifier = Modifier.clip(CircleShape)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = onGetStarted,
                shape = RoundedCornerShape(30.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("onboarding_get_started_button")
            ) {
                Text(
                    text = "Get Started",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Sliding & Fading Footer Trust Strip matching screenshots
            AnimatedContent(
                targetState = rotatingFooters[footerIndex],
                transitionSpec = {
                    (slideInVertically(tween(340)) { it / 2 } + fadeIn(tween(340))) togetherWith
                        (slideOutVertically(tween(260)) { -it / 2 } + fadeOut(tween(240)))
                },
                label = "footer_trust_carousel"
            ) { footerText ->
                Text(
                    text = footerText,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = Color(0xFFB5C0B9),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun GoogleLoginSheetContent(
    viewModel: MainViewModel?,
    showEmailFallback: Boolean,
    onToggleEmailFallback: () -> Unit,
    onSkipGuestLocal: () -> Unit
) {
    val context = LocalContext.current
    val authState = viewModel?.authState?.collectAsStateWithLifecycle()?.value
    val defaultWebClientId = stringResource(R.string.default_web_client_id)

    var emailInput by remember { mutableStateOf("") }
    var passInput by remember { mutableStateOf("") }
    var isSignUp by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(Color(0x44FFFFFF))
        )

        Spacer(modifier = Modifier.height(22.dp))

        if (authState?.isLoading == true) {
            CircularProgressIndicator(
                color = EmeraldBright,
                strokeWidth = 3.5.dp,
                modifier = Modifier.size(34.dp)
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Checking for previous data...",
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Hang tight! This won't take long.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFA7B2AC),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(28.dp))
        } else {
            Text(
                text = "Welcome to FoXus!",
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    viewModel?.signInWithGoogle(context, defaultWebClientId) {}
                },
                shape = RoundedCornerShape(30.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("onboarding_google_continue_button")
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFEAF2FE),
                    modifier = Modifier.size(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "G",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = Color(0xFF4285F4)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Continue with Google",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            if (showEmailFallback) {
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it },
                    label = { Text("Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = passInput,
                    onValueChange = { passInput = it },
                    label = { Text("Password (6+ chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { isSignUp = !isSignUp },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isSignUp) "Switch to Login" else "Create New")
                    }
                    Button(
                        onClick = {
                            if (isSignUp) viewModel?.signUpWithEmail(emailInput, passInput) {}
                            else viewModel?.signInWithEmail(emailInput, passInput) {}
                        },
                        enabled = emailInput.isNotBlank() && passInput.length >= 6,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isSignUp) "Sign Up" else "Sign In")
                    }
                }
            }

            authState?.errorMessage?.let { err ->
                Spacer(modifier = Modifier.height(12.dp))
                ErrorStateBanner(message = err)
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onToggleEmailFallback) {
                    Text(
                        text = if (showEmailFallback) "Hide Email Login" else "Use Email Instead",
                        color = EmeraldElectric,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                TextButton(onClick = onSkipGuestLocal) {
                    Text(
                        text = "Continue Offline",
                        color = Color(0xFF9AA59F),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "By continuing, you have read and agree to our\nPrivacy Policy",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF919B95),
                textDecoration = TextDecoration.Underline,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun EkuuGreetingStep(
    greetingTitle: String,
    ctaLabel: String,
    onContinue: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF1F2420),
                border = BorderStroke(1.dp, Color(0x22FFFFFF)),
                modifier = Modifier.fillMaxWidth(0.88f)
            ) {
                Text(
                    text = greetingTitle,
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    lineHeight = 25.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Our Ekuu AI Coach Character inside crisp dark circular ring
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0A140D))
                    .border(2.dp, EmeraldBright.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                CartoonAvatarCanvas(
                    avatar = CartoonAvatarCatalog.resolveOrDefault("cartoon:cyber_ace:emerald"),
                    size = 114.dp
                )
            }
        }

        Button(
            onClick = onContinue,
            shape = RoundedCornerShape(30.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk),
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
        ) {
            Text(ctaLabel, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun ShowcaseShortsStep(onContinue: () -> Unit) {
    val infinite = rememberInfiniteTransition(label = "reels_drift")
    val drift by infinite.animateFloat(
        initialValue = -14f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "drift"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Scrolling while studying?",
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 23.sp,
                color = Color.White
            )
            Text(
                text = "FoXus blocks Shorts & Reels",
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp,
                color = EmeraldBright
            )
        }

        // Animated scrolling Shorts/Reels cards moving behind central Phone Shield frame
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(370.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationY = drift },
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 86.dp, height = 220.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1D2421))
                        .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(14.dp))
                        .padding(8.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Text("@gaming\n#reels", style = MaterialTheme.typography.labelSmall, color = Color(0x99FFFFFF))
                }
                Box(
                    modifier = Modifier
                        .size(width = 86.dp, height = 220.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF211C24))
                        .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(14.dp))
                        .padding(8.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Text("#shorts\nvlog", style = MaterialTheme.typography.labelSmall, color = Color(0x99FFFFFF))
                }
            }

            Surface(
                shape = RoundedCornerShape(32.dp),
                color = Color(0xFF0A140D),
                border = BorderStroke(3.dp, Color(0xFF2B352F)),
                modifier = Modifier.size(width = 235.dp, height = 355.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(shape = RoundedCornerShape(14.dp), color = EmeraldBright) {
                        Text(
                            text = "SHORTS",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = ObsidianInk,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(34.dp))
                    AppBrandIcon(
                        packageName = BlockerConfig.PKG_YOUTUBE,
                        fallbackLabel = "YouTube",
                        size = 64.dp,
                        preferBrandedVector = false
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppBrandIcon(BlockerConfig.PKG_INSTAGRAM, "Instagram", size = 34.dp, preferBrandedVector = false)
                        AppBrandIcon(BlockerConfig.PKG_SNAPCHAT, "Snapchat", size = 34.dp, preferBrandedVector = false)
                        AppBrandIcon(BlockerConfig.PKG_FACEBOOK, "Facebook", size = 34.dp, preferBrandedVector = false)
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "YouTube Shorts\nare blocked!",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Button(
            onClick = onContinue,
            shape = RoundedCornerShape(30.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk),
            modifier = Modifier.fillMaxWidth().height(58.dp)
        ) {
            Text("Continue", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun ShowcaseNotificationsStep(onContinue: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Notifications distract you.",
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 23.sp,
                color = Color.White
            )
            Text(
                text = "FoXus blocks them while\nyou study",
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 23.sp,
                color = EmeraldBright,
                textAlign = TextAlign.Center
            )
        }

        Surface(
            shape = RoundedCornerShape(34.dp),
            color = Color(0xFF0A140D),
            border = BorderStroke(3.dp, Color(0xFF2B352F)),
            modifier = Modifier.size(width = 240.dp, height = 355.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(EmeraldBright.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsOff,
                        contentDescription = null,
                        tint = EmeraldBright,
                        modifier = Modifier.size(38.dp)
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Notifications are blocked.",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "You can focus better now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFA0ABA4),
                    textAlign = TextAlign.Center
                )
            }
        }

        Button(
            onClick = onContinue,
            shape = RoundedCornerShape(30.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk),
            modifier = Modifier.fillMaxWidth().height(58.dp)
        ) {
            Text("Continue", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun ShowcaseStrictLockStep(onContinue: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Quitting before study time?",
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 23.sp,
                color = Color.White
            )
            Text(
                text = "Strict Mode won't allow it",
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp,
                color = EmeraldBright
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(64.dp)
                    .offset(y = 14.dp)
                    .border(16.dp, Color(0xFF1C2C1F), RoundedCornerShape(topStart = 48.dp, topEnd = 48.dp))
            )
            Surface(
                shape = CircleShape,
                color = Color(0xFF0E1B11),
                border = BorderStroke(3.dp, EmeraldBright),
                modifier = Modifier.size(196.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("Focus time", style = MaterialTheme.typography.labelSmall, color = Color(0xFFA4AFA8))
                    Text(
                        text = "01:59:58",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 30.sp,
                        color = Color.White
                    )
                    Text("Strict mode on", style = MaterialTheme.typography.labelSmall, color = EmeraldBright)
                }
            }
        }

        Button(
            onClick = onContinue,
            shape = RoundedCornerShape(30.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk),
            modifier = Modifier.fillMaxWidth().height(58.dp)
        ) {
            Text("Continue", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun PermissionsChecklistStep(
    usageGranted: Boolean,
    overlayGranted: Boolean,
    accessibilityGranted: Boolean,
    batteryGranted: Boolean,
    adminActive: Boolean,
    notifGranted: Boolean,
    onAllowNotifications: () -> Unit,
    onAllowUsage: () -> Unit,
    onAllowOverlay: () -> Unit,
    onAllowAccessibility: () -> Unit,
    onAllowBattery: () -> Unit,
    onAllowDeviceAdmin: () -> Unit,
    onWhyPermissions: () -> Unit,
    onFinish: () -> Unit
) {
    val grantedCount = listOf(usageGranted, overlayGranted, accessibilityGranted, batteryGranted, adminActive).count { it }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LinearProgressIndicator(
            progress = { ((grantedCount + 1) / 6f).coerceIn(0.25f, 1f) },
            color = Color.White,
            trackColor = Color(0x28FFFFFF),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
        )

        Spacer(modifier = Modifier.height(26.dp))

        // Ekuu Coach Avatar + Speech Bubble row matching Screenshot 121748 & 121842
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CartoonAvatarCanvas(
                avatar = CartoonAvatarCatalog.resolveOrDefault("cartoon:cyber_ace:emerald"),
                size = 64.dp
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1F2320),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = buildAnnotatedString {
                        append("To ")
                        withStyle(SpanStyle(color = EmeraldBright, fontWeight = FontWeight.Bold)) {
                            append("block distracting apps, Shorts & adult sites")
                        }
                        append(", grant these shields.")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        PermissionActionCard("Usage permission (App detection)", usageGranted, onAllowUsage)
        Spacer(modifier = Modifier.height(10.dp))
        PermissionActionCard("Display over other apps (Block shield)", overlayGranted, onAllowOverlay)
        Spacer(modifier = Modifier.height(10.dp))
        PermissionActionCard("Accessibility (Shorts, YT & Adult Filter)", accessibilityGranted, onAllowAccessibility)
        Spacer(modifier = Modifier.height(10.dp))
        PermissionActionCard("Notifications (Motivation & Focus alerts)", notifGranted, onAllowNotifications)
        Spacer(modifier = Modifier.height(10.dp))
        PermissionActionCard("Background permission (Focus timer)", batteryGranted, onAllowBattery)
        Spacer(modifier = Modifier.height(10.dp))
        PermissionActionCard("Uninstall Lock (Device Admin)", adminActive, onAllowDeviceAdmin)

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Your privacy matters to us 💚",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF9EA9A2)
        )

        Spacer(modifier = Modifier.height(14.dp))

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF161A17),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { onWhyPermissions() }
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.HelpOutline, contentDescription = null, tint = Color(0xFF8C9690))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Why these permissions?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFACB5AF)
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        Button(
            onClick = onFinish,
            shape = RoundedCornerShape(30.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk),
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .testTag("onboarding_finish_button")
        ) {
            Text(
                text = if (grantedCount >= 2) "Enter FoXus Sanctuary" else "Continue to FoXus",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
private fun PermissionActionCard(
    title: String,
    isGranted: Boolean,
    onAllow: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF191E1B),
        border = BorderStroke(1.dp, if (isGranted) EmeraldBright.copy(alpha = 0.45f) else GlassBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                modifier = Modifier.weight(1f).padding(end = 10.dp)
            )
            if (isGranted) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Allowed", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = EmeraldBright)
                }
            } else {
                Button(
                    onClick = onAllow,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk)
                ) {
                    Text("Allow", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ToggleGuideDialog(
    featureName: String,
    onDismiss: () -> Unit,
    onGotIt: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1B1F1C),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(26.dp).clip(CircleShape).background(EmeraldBright),
                    contentAlignment = Alignment.Center
                ) {
                    Text("1", fontWeight = FontWeight.ExtraBold, color = ObsidianInk)
                }
                Text("Turn on the \"FoXus\" toggle", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 18.sp)
            }
        },
        text = {
            Text(
                text = "Next Android screen will open $featureName. Find \"FoXus\" and turn ON its switch so blocking works properly.",
                color = Color(0xFFBCC7C0)
            )
        },
        confirmButton = {
            Button(
                onClick = onGotIt,
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("Got it!", fontWeight = FontWeight.Bold)
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
private fun WhyPermissionsDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF191E1B),
        title = { Text("Why FoXus asks for permissions", fontWeight = FontWeight.Bold, color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("✦ We never sell data or record personal browsing history.", color = Color(0xFFD0DAD4))
                Text("✦ Usage Access detects distracting apps so daily limits & focus locks work reliably.", color = Color(0xFFD0DAD4))
                Text("✦ Accessibility checks YouTube Shorts, distracting channels, Reels & Adult domains strictly on-device.", color = Color(0xFFD0DAD4))
                Text("✦ Display Over Apps shows the 'Stay in Focus' shield immediately.", color = Color(0xFFD0DAD4))
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Allow", fontWeight = FontWeight.Bold)
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

private fun isDeviceAdminActive(context: Context): Boolean {
    return runCatching {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val comp = ComponentName(context, FocusDeviceAdminReceiver::class.java)
        dpm?.isAdminActive(comp) == true
    }.getOrDefault(false)
}

private fun openSystemPermission(context: Context, action: String) {
    openIntentSafely(context, Intent(action))
}

private fun openIntentSafely(context: Context, intent: Intent) {
    try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (_: Exception) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }
}
