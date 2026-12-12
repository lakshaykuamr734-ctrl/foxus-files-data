package com.example.domain.admin

import java.net.URLEncoder
import java.security.MessageDigest

object OwnerAdminPolicy {
    const val OWNER_DISPLAY_NAME = "Lakshay Kumar"
    const val DEFAULT_OWNER_UPI_ID = "Sunita0101@mufin"

    private val VERIFIED_OWNER_EMAILS = setOf(
        "lakshaykuamr734@gmail.com",
        "lakshaykumar734@gmail.com",
        "lakshaykumar@gmail.com"
    )

    fun isVerifiedOwnerEmail(email: String?): Boolean {
        val normalized = email?.trim()?.lowercase().orEmpty()
        return normalized.isNotBlank() && normalized in VERIFIED_OWNER_EMAILS
    }

    /**
     * Strict Role-Based Access Control gate:
     * Only authenticated verified owner emails or server-provisioned `admins/{uid}` records
     * may view or operate the Admin Console or invoke admin actions.
     */
    fun canAccessAdminConsole(
        email: String?,
        hasServerAdminRole: Boolean = false
    ): Boolean = isVerifiedOwnerEmail(email) || hasServerAdminRole

    fun buildFirestoreSecurityRules(currentEmail: String?, currentUid: String?): String {
        val normalizedEmail = currentEmail?.trim()?.lowercase().orEmpty()
        val extraEmailLine = if (normalizedEmail.isNotBlank() && normalizedEmail !in VERIFIED_OWNER_EMAILS) {
            "            request.auth.token.email == \"$normalizedEmail\" ||\n"
        } else ""
        val extraUidLine = if (!currentUid.isNullOrBlank()) {
            "          request.auth.uid == \"$currentUid\" ||\n"
        } else ""

        return """rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    function isSignedIn() {
      return request.auth != null;
    }

    function isSelf(uid) {
      return isSignedIn() && request.auth.uid == uid;
    }

    // Strict server-side Admin RBAC: verified owner email OR admin doc provisioned in admins/{uid}
    function isOwner() {
      return isSignedIn() && (
        (
          request.auth.token.email_verified == true && (
$extraEmailLine            request.auth.token.email == "lakshaykuamr734@gmail.com" ||
            request.auth.token.email == "lakshaykumar734@gmail.com" ||
            request.auth.token.email == "lakshaykumar@gmail.com"
          )
        ) ||
$extraUidLine        exists(/databases/${'$'}(database)/documents/admins/${'$'}(request.auth.uid))
      );
    }

    // Server-managed admin roster (cannot be written by any client app)
    match /admins/{uid} {
      allow read: if isSelf(uid) || isOwner();
      allow write: if false;
    }

    // Explicitly disabled legacy client PIN bypass
    match /admin_sessions/{uid} {
      allow read, write: if false;
    }

    // Authoritative Admin-only PRO entitlements collection
    match /entitlements/{uid} {
      allow read: if isSelf(uid) || isOwner();
      allow write: if isOwner();
    }

    // Append-only Admin audit trail for approvals, rejections, revocations & transfers
    match /admin_audit_logs/{logId} {
      allow read, create: if isOwner();
      allow update, delete: if false;
    }

    // Normal users can read/write their own profile & stats, EXCEPT protected PRO entitlement fields
    match /users/{userId} {
      allow read: if isSelf(userId) || isOwner();
      allow create: if isOwner() || (
        isSelf(userId) &&
        (!('proUnlocked' in request.resource.data) || request.resource.data.proUnlocked == false) &&
        (!('proRevokedByAdmin' in request.resource.data) || request.resource.data.proRevokedByAdmin == false) &&
        (!('proGrantedBy' in request.resource.data)) &&
        (!('role' in request.resource.data) || request.resource.data.role == "USER")
      );
      allow update: if isOwner() || (
        isSelf(userId) &&
        !request.resource.data.diff(resource.data).affectedKeys()
          .hasAny(['proUnlocked', 'proRevokedByAdmin', 'proGrantedBy', 'proPlanLabel', 'proUpdatedAt', 'role'])
      );
      allow delete: if isOwner();

      match /{document=**} {
        allow read, write: if isSelf(userId) || isOwner();
      }
    }

    // Play Billing verified purchase audit trail (written on legitimate Play purchase; never alters Admin entitlements)
    match /play_purchase_receipts/{tokenId} {
      allow create: if isSignedIn()
        && request.resource.data.uid == request.auth.uid
        && request.resource.data.purchaseToken is string;
      allow read: if isOwner() || (isSignedIn() && resource.data.uid == request.auth.uid);
      allow update, delete: if isOwner();
    }

    match /app_config/{docId} {
      allow read: if isSignedIn() || docId == "app_update" || docId == "billing";
      allow write: if isOwner();
    }

    // Payment claims: users may ONLY create PENDING claims for themselves; only Admin can approve/reject
    match /payment_requests/{claimId} {
      allow create: if isSignedIn()
        && request.resource.data.uid == request.auth.uid
        && request.resource.data.status == "PENDING"
        && request.resource.data.amountInr is number
        && request.resource.data.amountInr > 0
        && request.resource.data.utrNumber is string
        && request.resource.data.utrNumber.size() >= 6;
      allow read: if isOwner() || (isSignedIn() && resource.data.uid == request.auth.uid);
      allow update, delete: if isOwner();
    }

    match /study_rooms/{roomCode} {
      allow read, write: if isSignedIn();
    }

    match /mail/{docId} {
      allow create: if isSignedIn();
      allow read, update, delete: if isOwner();
    }
  }
}"""
    }

    const val GOOGLE_APPS_SCRIPT_EMAIL_TEMPLATE = """function doPost(e) {
  try {
    var payload = JSON.parse(e.postData.contents);
    if (!payload.to) return ContentService.createTextOutput(JSON.stringify({ok:false, error:"Missing to"})).setMimeType(ContentService.MimeType.JSON);
    MailApp.sendEmail({
      to: payload.to,
      subject: payload.subject || "FoXus PRO Notification",
      htmlBody: payload.html || ("<p>" + (payload.text || "") + "</p>")
    });
    return ContentService.createTextOutput(JSON.stringify({ok:true})).setMimeType(ContentService.MimeType.JSON);
  } catch (err) {
    return ContentService.createTextOutput(JSON.stringify({ok:false, error:String(err)})).setMimeType(ContentService.MimeType.JSON);
  }
}"""

    private fun sha256Hex(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

data class UpiPaymentResult(
    val isSuccess: Boolean,
    val statusRaw: String,
    val transactionRef: String = "",
    val message: String = ""
)

object UpiPaymentHelper {

    fun buildUpiPaymentUri(
        payeeVpa: String,
        payeeName: String,
        amountInr: Int,
        planLabel: String,
        transactionRef: String,
        merchantCode: String = ""
    ): String {
        val cleanVpa = payeeVpa.trim().ifBlank { OwnerAdminPolicy.DEFAULT_OWNER_UPI_ID }
        // NPCI UPI Intent spec prefers %20 for spaces rather than '+' from form URLEncoder.
        val encodedName = URLEncoder.encode(payeeName.ifBlank { OwnerAdminPolicy.OWNER_DISPLAY_NAME }, "UTF-8").replace("+", "%20")
        val formattedAmount = "${amountInr.coerceAtLeast(1)}.00"
        val cleanMc = merchantCode.trim()
        return if (cleanMc.isNotBlank() && transactionRef.isNotBlank()) {
            val encodedNote = URLEncoder.encode("FoXus PRO $planLabel", "UTF-8").replace("+", "%20")
            "upi://pay?pa=$cleanVpa&pn=$encodedName&tn=$encodedNote&am=$formattedAmount&cu=INR&mc=$cleanMc&tr=${transactionRef.trim()}"
        } else {
            // Minimal NPCI P2P URI without tr/mc/tn parameters avoids merchant verification blocks on personal VPAs.
            "upi://pay?pa=$cleanVpa&pn=$encodedName&am=$formattedAmount&cu=INR"
        }
    }

    /**
     * Pure personal P2P QR URI (no &am= / &tn= / &tr=) matching MufinPay/PhonePe/GPay profile QRs
     * so Indian UPI apps never flag a personal VPA as an unsigned merchant QR spoof.
     */
    fun buildSafePersonalQrUri(
        payeeVpa: String,
        payeeName: String
    ): String {
        val cleanVpa = payeeVpa.trim().ifBlank { OwnerAdminPolicy.DEFAULT_OWNER_UPI_ID }
        val encodedName = URLEncoder.encode(payeeName.ifBlank { OwnerAdminPolicy.OWNER_DISPLAY_NAME }, "UTF-8").replace("+", "%20")
        return "upi://pay?pa=$cleanVpa&pn=$encodedName&cu=INR"
    }

    fun extractUtrFromText(rawText: String): String? {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) return null
        val utr12 = Regex("\\b([0-9]{12})\\b").find(trimmed)?.groupValues?.getOrNull(1)
        if (!utr12.isNullOrBlank()) return utr12
        val labeled = Regex("(?:UTR|Ref(?:erence)?(?:\\s*No)?|Txn\\s*(?:ID|Ref)|UPI\\s*Ref)[:.#\\s-]*([A-Za-z0-9]{8,24})", RegexOption.IGNORE_CASE)
            .find(trimmed)?.groupValues?.getOrNull(1)
        if (!labeled.isNullOrBlank()) return labeled
        return if (trimmed.length in 6..24 && trimmed.all { it.isLetterOrDigit() }) trimmed else null
    }

    fun parseUpiResponse(rawResponse: String?): UpiPaymentResult {
        if (rawResponse.isNullOrBlank()) {
            return UpiPaymentResult(
                isSuccess = false,
                statusRaw = "CANCELLED",
                message = "Payment cancelled or no response received from UPI app."
            )
        }
        val params = rawResponse.split("&")
            .mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) null
                else part.substring(0, idx).lowercase() to part.substring(idx + 1)
            }
            .toMap()

        val status = params["status"].orEmpty().trim()
        val txnRef = params["txnref"] ?: params["approvalrefno"] ?: params["txnid"].orEmpty()
        val isSuccess = status.equals("SUCCESS", ignoreCase = true) ||
            status.equals("COMPLETED", ignoreCase = true) ||
            rawResponse.trim().equals("SUCCESS", ignoreCase = true)
        return UpiPaymentResult(
            isSuccess = isSuccess,
            statusRaw = status.ifBlank { "UNKNOWN" },
            transactionRef = txnRef,
            message = when {
                isSuccess -> "UPI payment verified ($txnRef)."
                status.equals("SUBMITTED", ignoreCase = true) -> "Payment pending confirmation from bank."
                else -> "Payment did not complete (${status.ifBlank { "CANCELLED" }})."
            }
        )
    }
}

object OtaUpdateUrlHelper {
    private val DRIVE_FILE_ID_REGEX = Regex("drive\\.google\\.com/file/d/([a-zA-Z0-9_-]+)")
    private val DRIVE_OPEN_ID_REGEX = Regex("drive\\.(?:usercontent\\.)?google\\.com/(?:open|uc|download)\\?(?:[^#]*&)?id=([a-zA-Z0-9_-]+)")

    fun extractGoogleDriveFileId(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        return (DRIVE_FILE_ID_REGEX.find(trimmed) ?: DRIVE_OPEN_ID_REGEX.find(trimmed))
            ?.groupValues?.getOrNull(1)
    }

    fun normalizeFreeHostUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""
        val driveId = extractGoogleDriveFileId(trimmed)
        if (!driveId.isNullOrBlank()) {
            return "https://drive.usercontent.google.com/download?id=$driveId&export=download&confirm=t"
        }
        if (trimmed.contains("github.com", ignoreCase = true) && trimmed.contains("/blob/", ignoreCase = true)) {
            return trimmed.replace("/blob/", "/raw/")
        }
        if (trimmed.contains("dropbox.com", ignoreCase = true) && trimmed.contains("dl=0")) {
            return trimmed.replace("dl=0", "dl=1")
        }
        return trimmed
    }

    fun toDirectDownloadUrl(rawUrl: String): String = normalizeFreeHostUrl(rawUrl)

    fun isDirectDownloadableApk(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.contains(".apk") ||
            lower.contains("dl=1") ||
            lower.contains("export=download") ||
            lower.contains("drive.usercontent.google.com") ||
            lower.contains("objects.githubusercontent.com") ||
            lower.contains("/releases/download/")
    }
}
