package com.example.notifications

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.data.sync.AdminFirestoreRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

data class ParsedUpiCreditNotification(
    val amountInr: Int,
    val utrNumber: String?,
    val sourcePackage: String
)

/**
 * Genuine Android NotificationListenerService for the Owner's phone (optional, enabled in Admin Console).
 * Listens for MufinPay, GPay, PhonePe, Paytm, BHIM, or bank credit notifications confirming an incoming
 * UPI payment (e.g. "You received ₹299.00 via MufinPay"), automatically approves the matching waiting student
 * claim in Firestore so FoXus PRO unlocks automatically, and dispatches confirmation receipt emails.
 */
class OwnerUpiNotificationListener : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val adminRepo = AdminFirestoreRepository()

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName.orEmpty()
        val extras = sbn?.notification?.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val text = extras.getCharSequence("android.text")?.toString().orEmpty()
        val bigText = extras.getCharSequence("android.bigText")?.toString().orEmpty()

        val parsed = parseCreditNotification(
            packageName = pkg,
            title = title,
            text = text,
            bigText = bigText
        ) ?: return

        serviceScope.launch {
            val approved = adminRepo.matchAndApproveUpiCreditClaim(
                amountInr = parsed.amountInr,
                extractedUtr = parsed.utrNumber
            ) ?: return@launch

            val billingCfg = adminRepo.fetchBillingConfig().getOrNull() ?: return@launch
            val customerName = approved.displayName.ifBlank { "FoXus PRO Member" }
            val receiptPlain = "FoXus PRO Order Confirmed via MufinPay Auto-Verify! Customer: $customerName, Plan: ${approved.planLabel}, Amount: ₹${approved.amountInr} INR, UTR: ${approved.utrNumber}."
            val receiptHtml = """
                <div style="font-family:sans-serif;padding:20px;background:#0a0f0c;color:#eef6f0;border-radius:12px;">
                  <h2 style="color:#10b981;margin:0 0 8px;">FoXus PRO — Order Confirmed!</h2>
                  <p>Hi <b>$customerName</b>, your UPI payment has been auto-verified cleanly.</p>
                  <p><b>Plan:</b> ${approved.planLabel} • <b>Amount Paid:</b> ₹${approved.amountInr} INR</p>
                  <p><b>UTR / Ref:</b> ${approved.utrNumber}</p>
                </div>
            """.trimIndent()
            if (approved.email.isNotBlank()) {
                adminRepo.dispatchOrderEmailNotification(
                    webhookUrl = billingCfg.receiptWebhookUrl,
                    toEmail = approved.email,
                    subject = "FoXus PRO Order Receipt — ₹${approved.amountInr} (${approved.planLabel})",
                    htmlBody = receiptHtml,
                    plainText = receiptPlain
                )
            }
            adminRepo.dispatchOrderEmailNotification(
                webhookUrl = billingCfg.receiptWebhookUrl,
                toEmail = billingCfg.ownerNotificationEmail,
                subject = "[FoXus Auto-Verified Sale] ₹${approved.amountInr} from $customerName",
                htmlBody = receiptHtml,
                plainText = receiptPlain
            )
        }
    }

    companion object {
        private val PAYMENT_PACKAGES = setOf(
            "com.mufinpay",
            "com.mufinpay.app",
            "com.mufin.pay",
            "com.mufin.app",
            "com.hindon.mufinpay",
            "com.google.android.apps.nbu.paisa.user",
            "com.phonepe.app",
            "net.one97.paytm",
            "in.org.npci.upiapp",
            "com.amazon.mShop.android.shopping",
            "com.whatsapp",
            "com.csam.icici.bank.imobile",
            "com.sbi.lotusintouch"
        )

        private val EXCLUDED_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.aistudio.focusforest.urlfep"
        )

        private val INCOMING_KEYWORDS = listOf(
            "received",
            "credited",
            "paid you",
            "sent you",
            "deposited",
            "added to",
            "wallet credited",
            "upi credit",
            "a/c credited",
            "money received",
            "payment received"
        )

        private val OUTGOING_ONLY_KEYWORDS = listOf(
            "debited",
            "paid to",
            "sent to",
            "withdrawn"
        )

        private val AMOUNT_REGEX = Regex("(?:₹|Rs\\.?|INR)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)", RegexOption.IGNORE_CASE)
        private val FALLBACK_AMOUNT_REGEX = Regex("\\b([0-9,]+(?:\\.[0-9]{1,2})?)\\s*(?:received|credited)\\b", RegexOption.IGNORE_CASE)
        private val UTR_12_REGEX = Regex("\\b([0-9]{12})\\b")
        private val LABELED_REF_REGEX = Regex("(?:UTR|Ref(?:erence)?|Txn\\s*ID)[:#\\s-]*([A-Za-z0-9]{8,24})", RegexOption.IGNORE_CASE)

        fun isSupportedPaymentPackage(packageName: String): Boolean {
            val pkg = packageName.trim().lowercase()
            if (pkg.isBlank() || pkg in EXCLUDED_PACKAGES) return false
            if (pkg in PAYMENT_PACKAGES) return true
            return pkg.contains("mufin") ||
                pkg.contains("hindon") ||
                pkg.contains("upi") ||
                pkg.contains("pay") ||
                pkg.contains("wallet") ||
                pkg.contains("sms") ||
                pkg.contains("messaging") ||
                pkg.contains("bank")
        }

        fun parseCreditNotification(
            packageName: String,
            title: String,
            text: String,
            bigText: String = ""
        ): ParsedUpiCreditNotification? {
            if (!isSupportedPaymentPackage(packageName)) return null
            val combined = "$title $text $bigText".trim()
            if (combined.isBlank()) return null
            val lower = combined.lowercase()

            val hasIncoming = INCOMING_KEYWORDS.any { lower.contains(it) }
            val hasOutgoingOnly = OUTGOING_ONLY_KEYWORDS.any { lower.contains(it) } && !hasIncoming
            if (!hasIncoming || hasOutgoingOnly) return null

            val amountMatch = AMOUNT_REGEX.find(combined) ?: FALLBACK_AMOUNT_REGEX.find(combined) ?: return null
            val amountDouble = amountMatch.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
            val amountInr = amountDouble.toInt()
            if (amountInr <= 0) return null

            val utr = UTR_12_REGEX.find(combined)?.groupValues?.getOrNull(1)
                ?: LABELED_REF_REGEX.find(combined)?.groupValues?.getOrNull(1)

            return ParsedUpiCreditNotification(
                amountInr = amountInr,
                utrNumber = utr,
                sourcePackage = packageName
            )
        }

        fun findInstalledMufinPayPackage(context: Context): String? {
            return runCatching {
                val pm = context.packageManager
                @Suppress("DEPRECATION")
                val apps = pm.getInstalledApplications(0)
                apps.firstOrNull { appInfo ->
                    val pkg = appInfo.packageName.lowercase()
                    val label = pm.getApplicationLabel(appInfo).toString().lowercase()
                    pkg.contains("mufin") || label.contains("mufinpay") || label.contains("mufin pay")
                }?.packageName
            }.getOrNull()
        }

        fun isNotificationAccessEnabled(context: Context): Boolean {
            return try {
                val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
                val cn = ComponentName(context, OwnerUpiNotificationListener::class.java).flattenToString()
                flat.contains(cn)
            } catch (_: Exception) {
                false
            }
        }
    }
}
