package com.example.presentation.pro

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.blocking.BlockerPrefsStore
import com.example.domain.admin.QrCodeGenerator
import com.example.domain.admin.UpiPaymentHelper
import com.example.presentation.MainViewModel
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.ErrorStateBanner
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GoldPro
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.PureWhiteCta
import kotlinx.coroutines.delay

@Composable
fun FoXusProPaywallScreen(
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val ownerBilling by viewModel.ownerBillingConfig.collectAsStateWithLifecycle()
    val playBillingState by viewModel.playBillingState.collectAsStateWithLifecycle()
    val isProUnlocked by viewModel.isProUnlocked.collectAsStateWithLifecycle()
    val razorpayStatus by viewModel.razorpayPaymentStatus.collectAsStateWithLifecycle()

    var selectedPlanIsYearly by remember { mutableStateOf(true) }
    var nowEpochMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var paymentStatusMessage by remember { mutableStateOf<String?>(null) }
    var showPaymentMethodDialog by remember { mutableStateOf(false) }
    // Modes: DIRECT_UPI_INTENT (default Regain direct UPI flow), RAZORPAY_SDK, PAYMENT_LINK, PLAY_BILLING
    var selectedPayMode by remember(ownerBilling.razorpayKeyId, ownerBilling.razorpayPaymentLink) {
        mutableStateOf(
            when {
                ownerBilling.razorpayKeyId.isNotBlank() -> "RAZORPAY_SDK"
                ownerBilling.razorpayPaymentLink.isNotBlank() -> "PAYMENT_LINK"
                else -> "DIRECT_UPI_INTENT"
            }
        )
    }
    var showManualUtrPanel by remember { mutableStateOf(false) }
    var utrInput by remember { mutableStateOf("") }
    var utrSubmittedMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(razorpayStatus) {
        if (!razorpayStatus.isNullOrBlank()) {
            paymentStatusMessage = razorpayStatus
        }
    }

    LaunchedEffect(playBillingState.lastBillingError, playBillingState.isPendingPurchase) {
        when {
            !playBillingState.lastBillingError.isNullOrBlank() ->
                paymentStatusMessage = playBillingState.lastBillingError
            playBillingState.isPendingPurchase ->
                paymentStatusMessage = "Google Play purchase is pending confirmation. PRO activates once cleared."
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshOwnerBillingConfig()
        while (true) {
            delay(1000L)
            nowEpochMs = System.currentTimeMillis()
        }
    }

    val yearlyInr = ownerBilling.yearlyPriceInr.takeIf { it > 0 } ?: BlockerPrefsStore.getProYearlyInr(context)
    val monthlyInr = ownerBilling.monthlyPriceInr.takeIf { it > 0 } ?: BlockerPrefsStore.getProMonthlyInr(context)
    val ownerUpi = ownerBilling.upiId.ifBlank { BlockerPrefsStore.getOwnerUpiId(context) }
    val ownerPayee = ownerBilling.payeeName.ifBlank { BlockerPrefsStore.getOwnerPayeeName(context) }

    val detectedUpiApps = remember { detectInstalledUpiApps(context) }
    var selectedUpiApp by remember(detectedUpiApps) {
        mutableStateOf(detectedUpiApps.firstOrNull() ?: InstalledUpiApp("Any UPI App", ""))
    }
    val activeAmount = if (selectedPlanIsYearly) yearlyInr else monthlyInr
    val activePlanName = if (selectedPlanIsYearly) "Yearly" else "Monthly"

    val upiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val rawResponse = result.data?.getStringExtra("response")
            ?: result.data?.getStringExtra("Status")
            ?: result.data?.getStringExtra("status")
            ?: result.data?.getStringExtra("message")
        val parsed = UpiPaymentHelper.parseUpiResponse(rawResponse)
        if (parsed.isSuccess) {
            showManualUtrPanel = true
            val refText = parsed.transactionRef.ifBlank { "UPI${System.currentTimeMillis().toString().takeLast(8)}" }
            utrInput = refText
            val planTag = if (selectedPlanIsYearly) "PRO Yearly (₹$yearlyInr)" else "PRO Monthly (₹$monthlyInr)"
            viewModel.submitUpiClaimForAdminApproval(
                amountInr = activeAmount,
                planLabel = planTag,
                utrNumber = refText
            ) { res ->
                res.onSuccess {
                    utrInput = ""
                    paymentStatusMessage = "Payment reference submitted (Ref: $refText). Admin verification will activate FoXus PRO shortly."
                }.onFailure { err ->
                    paymentStatusMessage = err.localizedMessage ?: "Submit your 12-digit UTR below for Admin verification."
                }
            }
        } else if (result.resultCode == Activity.RESULT_OK && rawResponse.isNullOrBlank()) {
            showManualUtrPanel = true
            paymentStatusMessage = "UPI app returned without status text. If money debited, paste your 12-digit UTR below to unlock PRO."
        } else {
            showManualUtrPanel = true
            paymentStatusMessage = "${parsed.message} If amount debited, paste your SMS/UTR below; if the UPI app declined due to personal VPA limit, copy UPI ID ($ownerUpi) and pay directly inside your UPI app."
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF191305), Color(0xFF0B0D09), Color(0xFF070A07))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("foxus_pro_paywall_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: X + Need help?
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0x26FFFFFF),
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            paymentStatusMessage = if (ownerUpi.isNotBlank()) {
                                "UPI payments go directly to $ownerPayee ($ownerUpi)."
                            } else {
                                "Owner can set their UPI ID inside Profile -> Creator -> Owner Admin Console, or use Google Play Billing."
                            }
                        }
                ) {
                    Text(
                        text = "Need help?",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // `FoXus PRO` + `70% OFF`
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "FoXus",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = Color.White
                )
                Surface(shape = RoundedCornerShape(10.dp), color = GoldPro) {
                    Text(
                        text = "PRO",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = ObsidianInk,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val hasGenuinePromoCountdown = ownerBilling.promoEnabled && ownerBilling.promoEndsAtEpochMs > nowEpochMs
            if (ownerBilling.promoEnabled) {
                Text(
                    text = "${ownerBilling.promoDiscountPercent.coerceIn(5, 95)}% OFF",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 42.sp,
                    color = GoldPro
                )
                if (hasGenuinePromoCountdown) {
                    val remSec = ((ownerBilling.promoEndsAtEpochMs - nowEpochMs) / 1000L).coerceAtLeast(0L)
                    val h = remSec / 3600L
                    val m = (remSec % 3600L) / 60L
                    val s = remSec % 60L
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF471610)
                    ) {
                        Text(
                            text = String.format("Ends in  %02d : %02d : %02d", h, m, s),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFFFF8F7A),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            } else {
                Text(
                    text = "Unlock Focus Mastery",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Student Review Card
            LiquidGlassCard(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF8C6258)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("S", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Student Pro Member", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        Row {
                            repeat(5) {
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = GoldPro, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    Text(
                        text = "\"Blocking Shorts, distracting YouTube channels & adult triggers completely changed my study focus. Upgraded to FoXus PRO and never looked back!\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFDCE4DF)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Pricing Plan Selector Cards (Yearly 70% off vs Monthly)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (selectedPlanIsYearly) Color(0xFF1F1C0C) else Color(0xFF171B18),
                        border = BorderStroke(if (selectedPlanIsYearly) 2.dp else 1.dp, if (selectedPlanIsYearly) GoldPro else GlassBorderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { selectedPlanIsYearly = true }
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Yearly", color = Color(0xFFA8B0AB), style = MaterialTheme.typography.bodyMedium)
                            Spacer(modifier = Modifier.height(6.dp))
                            val monthlyEq = (yearlyInr / 12).coerceAtLeast(1)
                            Text(
                                text = "₹$monthlyEq/month",
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row {
                                Text(
                                    text = "₹999",
                                    textDecoration = TextDecoration.LineThrough,
                                    color = Color(0xFF7D8580),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = " → ₹$yearlyInr/year",
                                    color = Color(0xFFB5BDB8),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GoldPro,
                        modifier = Modifier.offset(x = 12.dp, y = (-10).dp)
                    ) {
                        Text(
                            text = "70% off",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ObsidianInk,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (!selectedPlanIsYearly) Color(0xFF1F1C0C) else Color(0xFF171B18),
                    border = BorderStroke(if (!selectedPlanIsYearly) 2.dp else 1.dp, if (!selectedPlanIsYearly) GoldPro else GlassBorderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { selectedPlanIsYearly = false }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Monthly", color = Color(0xFFA8B0AB), style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "₹$monthlyInr/month",
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Flexible monthly",
                            color = Color(0xFF8C948F),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (isProUnlocked) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = EmeraldBright.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, EmeraldBright),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldBright)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "FoXus PRO is Active! PRO Badge & Features Unlocked",
                                color = EmeraldBright,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = ObsidianInk),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Continue to FoXus PRO", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            paymentStatusMessage?.let { msg ->
                ErrorStateBanner(message = msg)
                Spacer(modifier = Modifier.height(12.dp))
            }

            // `Pay Using` + Continue row (`Screenshot 121919`)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.45f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showPaymentMethodDialog = true }
                        .padding(vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Pay Using", style = MaterialTheme.typography.labelSmall, color = Color(0xFFA0A8A3))
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = Color(0xFFA0A8A3), modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when (selectedPayMode) {
                            "RAZORPAY_SDK" -> "Razorpay UPI/Card"
                            "PAYMENT_LINK" -> "Checkout Link"
                            "PLAY_BILLING" -> "Google Play"
                            else -> "UPI · ${selectedUpiApp.label}"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1
                    )
                }

                Button(
                    onClick = {
                        val planTag = if (selectedPlanIsYearly) "PRO Yearly (₹$yearlyInr)" else "PRO Monthly (₹$monthlyInr)"
                        when (selectedPayMode) {
                            "RAZORPAY_SDK" -> {
                                val key = ownerBilling.razorpayKeyId.trim()
                                val act = context as? Activity
                                if (key.isBlank() || act == null) {
                                    selectedPayMode = "DIRECT_UPI_INTENT"
                                    showManualUtrPanel = true
                                } else {
                                    runCatching {
                                        val checkout = com.razorpay.Checkout()
                                        checkout.setKeyID(key)
                                        val user = viewModel.authState.value.user
                                        val options = org.json.JSONObject().apply {
                                            put("name", "FoXus PRO")
                                            put("description", "$activePlanName Subscription (₹$activeAmount)")
                                            put("currency", "INR")
                                            put("amount", activeAmount.coerceAtLeast(1) * 100)
                                            put("theme.color", "#10B981")
                                            val prefill = org.json.JSONObject()
                                            if (!user?.email.isNullOrBlank()) prefill.put("email", user?.email)
                                            put("prefill", prefill)
                                        }
                                        viewModel.prepareRazorpayCheckout(planTag)
                                        checkout.open(act, options)
                                    }.onFailure { err ->
                                        paymentStatusMessage = err.localizedMessage ?: "Unable to open Razorpay Checkout."
                                    }
                                }
                            }
                            "PAYMENT_LINK" -> {
                                val link = ownerBilling.razorpayPaymentLink.trim()
                                if (link.startsWith("https://")) {
                                    showManualUtrPanel = true
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }
                                    paymentStatusMessage = "Complete ₹$activeAmount payment in Checkout Link, then submit Payment Ref / UTR below if needed."
                                } else {
                                    selectedPayMode = "DIRECT_UPI_INTENT"
                                }
                            }
                            "PLAY_BILLING" -> {
                                val act = context as? Activity
                                if (act != null) {
                                    val (_, msg) = viewModel.playBillingManager.launchPurchaseForPlan(act, selectedPlanIsYearly)
                                    paymentStatusMessage = msg
                                } else {
                                    viewModel.reconnectPlayBilling()
                                    paymentStatusMessage = "Reconnecting Google Play Billing..."
                                }
                            }
                            else -> { // DIRECT_UPI_INTENT directly to chosen UPI app package!
                                if (ownerUpi.isBlank()) {
                                    paymentStatusMessage = "Owner UPI ID is not configured yet. Set it inside Profile -> Admin Console."
                                } else {
                                    val txnRef = "FOXUS${System.currentTimeMillis()}"
                                    val uriString = UpiPaymentHelper.buildUpiPaymentUri(
                                        payeeVpa = ownerUpi,
                                        payeeName = ownerPayee,
                                        amountInr = activeAmount,
                                        planLabel = activePlanName,
                                        transactionRef = txnRef,
                                        merchantCode = ownerBilling.merchantCode
                                    )
                                    val targetPkg = selectedUpiApp.packageName.takeIf { it.isNotBlank() }
                                    val upiIntent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
                                        if (targetPkg != null) setPackage(targetPkg)
                                    }
                                    val launchTarget = if (targetPkg != null) {
                                        upiIntent
                                    } else {
                                        Intent.createChooser(upiIntent, "Pay ₹$activeAmount.00 to $ownerPayee with UPI")
                                    }
                                    try {
                                        upiLauncher.launch(launchTarget)
                                    } catch (_: Exception) {
                                        // Fallback to system chooser if specific package rejected intent
                                        runCatching {
                                            val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString))
                                            upiLauncher.launch(Intent.createChooser(fallbackIntent, "Pay ₹$activeAmount.00 via UPI"))
                                        }.onFailure {
                                            clipboard.setText(AnnotatedString(ownerUpi))
                                            showManualUtrPanel = true
                                            paymentStatusMessage = "Copied UPI ID: $ownerUpi. Pay ₹$activeAmount directly in your UPI app & submit UTR below."
                                        }
                                    }
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(30.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk),
                    modifier = Modifier
                        .weight(0.55f)
                        .height(56.dp)
                        .testTag("pro_continue_pay_button")
                ) {
                    Text("Continue", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // `Ask Parent to Pay`
            OutlinedButton(
                onClick = {
                    val shareMsg = if (ownerUpi.isNotBlank()) {
                        "Hi! Can you help activate my FoXus PRO study plan (₹$activeAmount $activePlanName)? UPI ID: $ownerUpi (Payee: $ownerPayee)"
                    } else {
                        "Hi! I want to upgrade to FoXus PRO (₹$activeAmount $activePlanName) to block distractions & study better."
                    }
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareMsg)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(sendIntent, "Ask Parent to Pay"))
                    }
                },
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, Color(0x38FFFFFF)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Ask Parent to Pay", color = Color.White, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Clean Direct UPI Verification Strip (No QR box clutter!)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF121814),
                border = BorderStroke(1.dp, Color(0x28FFFFFF)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showManualUtrPanel = !showManualUtrPanel },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Direct UPI: $ownerUpi ($ownerPayee)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldBright
                            )
                            Text(
                                text = if (showManualUtrPanel) "Paste Payment SMS or enter UTR below" else "Paid directly or returned from UPI app? Tap to verify",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFADB7B0)
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(ownerUpi))
                                showManualUtrPanel = true
                                paymentStatusMessage = "Copied UPI ID: $ownerUpi! Pay ₹$activeAmount.00 directly in your UPI app, then paste SMS/UTR below."
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy UPI ID", tint = EmeraldBright, modifier = Modifier.size(18.dp))
                        }
                    }

                    if (showManualUtrPanel) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = utrInput,
                                onValueChange = { raw ->
                                    utrInput = UpiPaymentHelper.extractUtrFromText(raw) ?: raw
                                },
                                label = { Text("12-Digit UTR / Paste SMS") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    val clipText = clipboard.getText()?.text.orEmpty()
                                    val extracted = UpiPaymentHelper.extractUtrFromText(clipText)
                                    if (!extracted.isNullOrBlank()) {
                                        utrInput = extracted
                                        paymentStatusMessage = "Extracted UTR: $extracted cleanly from clipboard!"
                                    } else {
                                        paymentStatusMessage = "Copy your bank/UPI payment SMS first, then tap Paste SMS."
                                    }
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Paste SMS", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Button(
                            onClick = {
                                viewModel.submitUpiClaimForAdminApproval(
                                    amountInr = activeAmount,
                                    planLabel = activePlanName,
                                    utrNumber = utrInput
                                ) { res ->
                                    res.onSuccess {
                                        utrInput = ""
                                        utrSubmittedMsg = "Verifying ₹$activeAmount payment... Keep this screen open; PRO & badge activate automatically once MufinPay or Owner confirms!"
                                    }.onFailure { err ->
                                        paymentStatusMessage = err.localizedMessage
                                    }
                                }
                            },
                            enabled = utrInput.trim().length >= 6,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = ObsidianInk),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Verify Payment & Unlock PRO", fontWeight = FontWeight.Bold)
                        }
                        utrSubmittedMsg?.let { msg ->
                            Text(msg, style = MaterialTheme.typography.labelSmall, color = EmeraldBright)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        viewModel.restorePlayPurchases { _, msg ->
                            paymentStatusMessage = msg
                        }
                    },
                    enabled = !playBillingState.isRestoring,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, Color(0x30FFFFFF)),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (playBillingState.isRestoring) "Restoring..." else "Restore Purchases",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Payments go directly to $ownerPayee ($ownerUpi) · Cancel anytime",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF7D8580),
                textAlign = TextAlign.Center
            )
        }
    }

    if (showPaymentMethodDialog) {
        AlertDialog(
            onDismissRequest = { showPaymentMethodDialog = false },
            title = { Text("Choose Payment Method", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (ownerBilling.razorpayKeyId.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedPayMode = "RAZORPAY_SDK"
                                    showPaymentMethodDialog = false
                                }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Razorpay Instant Pay (UPI / Card)", fontWeight = FontWeight.SemiBold)
                            if (selectedPayMode == "RAZORPAY_SDK") {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldBright)
                            }
                        }
                    }
                    if (ownerBilling.razorpayPaymentLink.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedPayMode = "PAYMENT_LINK"
                                    showPaymentMethodDialog = false
                                }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Checkout Payment Link (Zero Decline)", fontWeight = FontWeight.SemiBold)
                            if (selectedPayMode == "PAYMENT_LINK") {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldBright)
                            }
                        }
                    }
                    (detectedUpiApps + InstalledUpiApp("Any UPI App", "")).distinctBy { it.label }.forEach { appItem ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedPayMode = "DIRECT_UPI_INTENT"
                                    selectedUpiApp = appItem
                                    showPaymentMethodDialog = false
                                }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("UPI · ${appItem.label}", fontWeight = FontWeight.SemiBold)
                            if (selectedPayMode == "DIRECT_UPI_INTENT" && selectedUpiApp.label == appItem.label) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldBright)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedPayMode = "PLAY_BILLING"
                                showPaymentMethodDialog = false
                            }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Google Play Billing", fontWeight = FontWeight.SemiBold)
                        if (selectedPayMode == "PLAY_BILLING") {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldBright)
                        }
                    }
                }
            },
            confirmButton = {
                OutlinedButton(onClick = { showPaymentMethodDialog = false }) { Text("Close") }
            },
            shape = RoundedCornerShape(22.dp)
        )
    }
}

private data class InstalledUpiApp(
    val label: String,
    val packageName: String
)

private fun detectInstalledUpiApps(context: android.content.Context): List<InstalledUpiApp> {
    return try {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("upi://pay"))
        val infos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        infos.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val lbl = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
            InstalledUpiApp(label = lbl, packageName = pkg)
        }.distinctBy { it.packageName }
    } catch (_: Exception) {
        emptyList()
    }
}
