package com.example.data.sync

import com.example.domain.admin.OwnerAdminPolicy
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class AdminUserRecord(
    val uid: String,
    val email: String,
    val displayName: String,
    val totalFocusMinutes: Long,
    val forestLevel: Int,
    val treeCount: Int,
    val proUnlocked: Boolean,
    val updatedAt: Long
)

data class OwnerBillingConfig(
    val upiId: String = OwnerAdminPolicy.DEFAULT_OWNER_UPI_ID,
    val payeeName: String = OwnerAdminPolicy.OWNER_DISPLAY_NAME,
    val merchantCode: String = "",
    val yearlyPriceInr: Int = 299,
    val monthlyPriceInr: Int = 99,
    val promoEnabled: Boolean = false,
    val promoDiscountPercent: Int = 70,
    val promoEndsAtEpochMs: Long = 0L,
    val receiptWebhookUrl: String = "",
    val ownerNotificationEmail: String = "lakshaykumar734@gmail.com",
    val razorpayKeyId: String = "",
    val razorpayPaymentLink: String = "",
    val officialQrBase64: String = ""
)

data class AdminAuditLogRecord(
    val id: String,
    val action: String,
    val actorUid: String,
    val actorEmail: String,
    val targetUid: String,
    val targetEmail: String,
    val fromUid: String = "",
    val details: String = "",
    val timestampMs: Long = 0L
)

data class AppUpdateConfig(
    val latestVersionCode: Int = 0,
    val latestVersionName: String = "",
    val apkDownloadUrl: String = "",
    val releaseNotes: String = "",
    val forceUpdate: Boolean = false,
    val updatedAtMs: Long = 0L
)

data class PendingUpiClaim(
    val claimId: String,
    val uid: String,
    val email: String,
    val displayName: String,
    val amountInr: Int,
    val planLabel: String,
    val utrNumber: String,
    val status: String,
    val createdAtMs: Long
)

class AdminFirestoreRepository {
    private val firestore: FirebaseFirestore? = try {
        FirebaseFirestore.getInstance()
    } catch (_: Exception) {
        null
    }

    private val transferClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(180, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    suspend fun verifyServerAdminRole(uid: String, email: String?): Boolean {
        if (uid.isBlank()) return false
        if (OwnerAdminPolicy.isVerifiedOwnerEmail(email)) return true
        val db = firestore ?: return false
        return try {
            withTimeout(5_000L) {
                val doc = db.collection("admins").document(uid).get().await()
                doc.exists()
            }
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun requireVerifiedAdmin(): Pair<String, String> {
        val currentUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
            ?: throw SecurityException("Sign in with an authorized Admin account first.")
        val email = currentUser.email.orEmpty()
        val allowed = verifyServerAdminRole(currentUser.uid, email)
        if (!allowed) {
            throw SecurityException("Access denied: Administrative role is required for this operation.")
        }
        return currentUser.uid to email
    }

    private suspend fun writeAuditLog(
        action: String,
        actorUid: String,
        actorEmail: String,
        targetUid: String,
        targetEmail: String,
        fromUid: String = "",
        details: String
    ) {
        val db = firestore ?: return
        runCatching {
            val now = System.currentTimeMillis()
            val logId = "${action}_${now}_${targetUid.take(6)}"
            db.collection("admin_audit_logs").document(logId)
                .set(
                    mapOf(
                        "id" to logId,
                        "action" to action,
                        "actorUid" to actorUid,
                        "actorEmail" to actorEmail,
                        "targetUid" to targetUid,
                        "targetEmail" to targetEmail,
                        "fromUid" to fromUid,
                        "details" to details,
                        "timestampMs" to now
                    )
                )
                .await()
        }
    }

    suspend fun fetchAdminAuditLogs(limit: Long = 50L): Result<List<AdminAuditLogRecord>> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        return try {
            requireVerifiedAdmin()
            withTimeout(10_000L) {
                val snap = db.collection("admin_audit_logs")
                    .orderBy("timestampMs", com.google.firebase.firestore.Query.Direction.DESCENDING)
                    .limit(limit)
                    .get()
                    .await()
                val logs = snap.documents.map { doc ->
                    val d = doc.data.orEmpty()
                    AdminAuditLogRecord(
                        id = (d["id"] as? String) ?: doc.id,
                        action = (d["action"] as? String).orEmpty(),
                        actorUid = (d["actorUid"] as? String).orEmpty(),
                        actorEmail = (d["actorEmail"] as? String).orEmpty(),
                        targetUid = (d["targetUid"] as? String).orEmpty(),
                        targetEmail = (d["targetEmail"] as? String).orEmpty(),
                        fromUid = (d["fromUid"] as? String).orEmpty(),
                        details = (d["details"] as? String).orEmpty(),
                        timestampMs = (d["timestampMs"] as? Number)?.toLong() ?: 0L
                    )
                }
                Result.success(logs)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAllUsers(): Result<List<AdminUserRecord>> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        return try {
            requireVerifiedAdmin()
            withTimeout(12_000L) {
                val snap = db.collection("users").get().await()
                val users = snap.documents.map { doc ->
                    val data = doc.data.orEmpty()
                    AdminUserRecord(
                        uid = doc.id,
                        email = (data["email"] as? String).orEmpty(),
                        displayName = (data["displayName"] as? String).orEmpty().ifBlank { "FoXus User" },
                        totalFocusMinutes = (data["totalFocusMinutes"] as? Number)?.toLong() ?: 0L,
                        forestLevel = (data["forestLevel"] as? Number)?.toInt() ?: 1,
                        treeCount = (data["treeCount"] as? Number)?.toInt() ?: 0,
                        proUnlocked = (data["proUnlocked"] as? Boolean) ?: false,
                        updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: 0L
                    )
                }.sortedByDescending { it.updatedAt }
                Result.success(users)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setUserProStatus(
        targetUid: String,
        unlocked: Boolean,
        explicitAdminRevoke: Boolean = !unlocked,
        planLabel: String = "ADMIN_GRANT",
        note: String = ""
    ): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        if (targetUid.isBlank()) return Result.failure(IllegalArgumentException("Target UID is required."))
        return try {
            val (actorUid, actorEmail) = requireVerifiedAdmin()
            withTimeout(10_000L) {
                val now = System.currentTimeMillis()
                val targetSnap = db.collection("users").document(targetUid).get().await()
                if (!targetSnap.exists()) {
                    throw IllegalArgumentException("Destination user account not found.")
                }
                val targetEmail = (targetSnap.getString("email")).orEmpty()
                val batch = db.batch()
                batch.set(
                    db.collection("users").document(targetUid),
                    mapOf(
                        "proUnlocked" to unlocked,
                        "proRevokedByAdmin" to (!unlocked && explicitAdminRevoke),
                        "proGrantedBy" to if (unlocked) actorEmail.ifBlank { actorUid } else "",
                        "proPlanLabel" to if (unlocked) planLabel else "",
                        "proUpdatedAt" to now,
                        "updatedAt" to now
                    ),
                    SetOptions.merge()
                )
                batch.set(
                    db.collection("entitlements").document(targetUid),
                    mapOf(
                        "uid" to targetUid,
                        "email" to targetEmail,
                        "proUnlocked" to unlocked,
                        "revoked" to (!unlocked && explicitAdminRevoke),
                        "source" to if (unlocked) "ADMIN_GRANT" else "ADMIN_REVOKE",
                        "planLabel" to if (unlocked) planLabel else "",
                        "grantedByUid" to actorUid,
                        "grantedByEmail" to actorEmail,
                        "note" to note,
                        "updatedAtMs" to now
                    ),
                    SetOptions.merge()
                )
                batch.commit().await()
                writeAuditLog(
                    action = if (unlocked) "PRO_GRANTED" else "PRO_REVOKED",
                    actorUid = actorUid,
                    actorEmail = actorEmail,
                    targetUid = targetUid,
                    targetEmail = targetEmail,
                    details = note.ifBlank { if (unlocked) "Admin enabled PRO ($planLabel)" else "Admin revoked PRO" }
                )
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Admin-only PRO Transfer between accounts.
     * Validates caller RBAC, verifies destination user exists, prevents self-transfer / duplicate grants,
     * updates entitlements & users collections atomically, and appends an immutable audit log.
     */
    suspend fun transferProAccess(
        fromUidOrEmail: String?,
        toEmailOrUid: String,
        note: String = ""
    ): Result<String> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        val destQuery = toEmailOrUid.trim()
        if (destQuery.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter destination user's email or UID."))
        }
        return try {
            val (actorUid, actorEmail) = requireVerifiedAdmin()
            withTimeout(12_000L) {
                val usersSnap = db.collection("users").get().await()
                val destDoc = usersSnap.documents.firstOrNull { doc ->
                    doc.id.equals(destQuery, ignoreCase = false) ||
                        (doc.getString("email")?.trim().orEmpty().equals(destQuery, ignoreCase = true))
                } ?: throw IllegalArgumentException("Destination account \"$destQuery\" not found in FoXus users.")

                val toUid = destDoc.id
                val toEmail = destDoc.getString("email").orEmpty()
                val alreadyPro = destDoc.getBoolean("proUnlocked") == true

                val sourceQuery = fromUidOrEmail?.trim().orEmpty()
                val sourceDoc = if (sourceQuery.isNotBlank()) {
                    usersSnap.documents.firstOrNull { doc ->
                        doc.id.equals(sourceQuery, ignoreCase = false) ||
                            (doc.getString("email")?.trim().orEmpty().equals(sourceQuery, ignoreCase = true))
                    } ?: throw IllegalArgumentException("Source account \"$sourceQuery\" not found.")
                } else null

                if (sourceDoc != null && sourceDoc.id == toUid) {
                    throw IllegalArgumentException("Source and destination accounts cannot be the same.")
                }
                if (alreadyPro && sourceDoc == null) {
                    throw IllegalStateException("Destination account already has active PRO access.")
                }

                val now = System.currentTimeMillis()
                val batch = db.batch()
                if (sourceDoc != null) {
                    batch.set(
                        db.collection("users").document(sourceDoc.id),
                        mapOf(
                            "proUnlocked" to false,
                            "proRevokedByAdmin" to true,
                            "proPlanLabel" to "",
                            "proUpdatedAt" to now,
                            "updatedAt" to now
                        ),
                        SetOptions.merge()
                    )
                    batch.set(
                        db.collection("entitlements").document(sourceDoc.id),
                        mapOf(
                            "uid" to sourceDoc.id,
                            "email" to sourceDoc.getString("email").orEmpty(),
                            "proUnlocked" to false,
                            "revoked" to true,
                            "source" to "ADMIN_TRANSFER_OUT",
                            "grantedByUid" to actorUid,
                            "grantedByEmail" to actorEmail,
                            "note" to "Transferred to ${toEmail.ifBlank { toUid }}",
                            "updatedAtMs" to now
                        ),
                        SetOptions.merge()
                    )
                }

                batch.set(
                    db.collection("users").document(toUid),
                    mapOf(
                        "proUnlocked" to true,
                        "proRevokedByAdmin" to false,
                        "proGrantedBy" to actorEmail.ifBlank { actorUid },
                        "proPlanLabel" to "ADMIN_TRANSFER",
                        "proUpdatedAt" to now,
                        "updatedAt" to now
                    ),
                    SetOptions.merge()
                )
                batch.set(
                    db.collection("entitlements").document(toUid),
                    mapOf(
                        "uid" to toUid,
                        "email" to toEmail,
                        "proUnlocked" to true,
                        "revoked" to false,
                        "source" to "ADMIN_TRANSFER",
                        "planLabel" to "PRO_TRANSFER",
                        "grantedByUid" to actorUid,
                        "grantedByEmail" to actorEmail,
                        "note" to note.ifBlank { "Admin transferred PRO${sourceDoc?.let { " from ${it.getString("email") ?: it.id}" }.orEmpty()}" },
                        "updatedAtMs" to now
                    ),
                    SetOptions.merge()
                )
                batch.commit().await()

                val summary = if (sourceDoc != null) {
                    "Transferred PRO from ${sourceDoc.getString("email") ?: sourceDoc.id} to ${toEmail.ifBlank { toUid }}"
                } else {
                    "Granted transferred PRO to ${toEmail.ifBlank { toUid }}"
                }
                writeAuditLog(
                    action = "PRO_TRANSFER",
                    actorUid = actorUid,
                    actorEmail = actorEmail,
                    targetUid = toUid,
                    targetEmail = toEmail,
                    fromUid = sourceDoc?.id.orEmpty(),
                    details = if (note.isNotBlank()) "$summary ($note)" else summary
                )
                Result.success(summary)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordVerifiedPlayPurchaseReceipt(
        uid: String,
        email: String,
        purchaseToken: String,
        orderId: String,
        productId: String,
        planLabel: String
    ): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        if (uid.isBlank() || purchaseToken.isBlank()) {
            return Result.failure(IllegalArgumentException("Missing Play receipt metadata"))
        }
        return try {
            withTimeout(8_000L) {
                val safeId = purchaseToken.replace("/", "_").take(120)
                db.collection("play_purchase_receipts").document(safeId)
                    .set(
                        mapOf(
                            "uid" to uid,
                            "email" to email,
                            "purchaseToken" to purchaseToken,
                            "orderId" to orderId,
                            "productId" to productId,
                            "planLabel" to planLabel,
                            "recordedAtMs" to System.currentTimeMillis()
                        ),
                        SetOptions.merge()
                    )
                    .await()
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchActiveStudyRooms(): Result<List<GroupStudyRoomState>> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        return try {
            withTimeout(10_000L) {
                val snap = db.collection("study_rooms").get().await()
                val rooms = snap.documents.map { doc ->
                    val data = doc.data.orEmpty()
                    GroupStudyRoomState(
                        roomCode = (data["roomCode"] as? String) ?: doc.id,
                        roomName = (data["roomName"] as? String) ?: "Study Room",
                        hostUid = (data["hostUid"] as? String).orEmpty(),
                        hostName = (data["hostName"] as? String).orEmpty(),
                        durationMinutes = (data["durationMinutes"] as? Number)?.toInt() ?: 25,
                        status = GroupRoomStatus.fromString(data["status"] as? String),
                        updatedAtMs = (data["updatedAtMs"] as? Number)?.toLong() ?: 0L
                    )
                }
                Result.success(rooms)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchBillingConfig(): Result<OwnerBillingConfig> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        return try {
            withTimeout(10_000L) {
                val doc = db.collection("app_config").document("billing").get().await()
                if (!doc.exists()) return@withTimeout Result.success(OwnerBillingConfig())
                val d = doc.data.orEmpty()
                Result.success(
                    OwnerBillingConfig(
                        upiId = (d["upiId"] as? String).orEmpty().ifBlank { OwnerAdminPolicy.DEFAULT_OWNER_UPI_ID },
                        payeeName = (d["payeeName"] as? String).orEmpty().ifBlank { OwnerAdminPolicy.OWNER_DISPLAY_NAME },
                        merchantCode = (d["merchantCode"] as? String).orEmpty(),
                        yearlyPriceInr = (d["yearlyPriceInr"] as? Number)?.toInt() ?: 299,
                        monthlyPriceInr = (d["monthlyPriceInr"] as? Number)?.toInt() ?: 99,
                        promoEnabled = (d["promoEnabled"] as? Boolean) ?: false,
                        promoDiscountPercent = (d["promoDiscountPercent"] as? Number)?.toInt() ?: 70,
                        promoEndsAtEpochMs = (d["promoEndsAtEpochMs"] as? Number)?.toLong() ?: 0L,
                        receiptWebhookUrl = (d["receiptWebhookUrl"] as? String).orEmpty(),
                        ownerNotificationEmail = (d["ownerNotificationEmail"] as? String).orEmpty().ifBlank { "lakshaykumar734@gmail.com" },
                        razorpayKeyId = (d["razorpayKeyId"] as? String).orEmpty(),
                        razorpayPaymentLink = (d["razorpayPaymentLink"] as? String).orEmpty(),
                        officialQrBase64 = (d["officialQrBase64"] as? String).orEmpty()
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeBillingConfig(onUpdate: (OwnerBillingConfig) -> Unit): ListenerRegistration? {
        val db = firestore ?: return null
        return db.collection("app_config").document("billing")
            .addSnapshotListener { doc, _ ->
                if (doc != null && doc.exists()) {
                    val d = doc.data.orEmpty()
                    onUpdate(
                        OwnerBillingConfig(
                            upiId = (d["upiId"] as? String).orEmpty().ifBlank { OwnerAdminPolicy.DEFAULT_OWNER_UPI_ID },
                            payeeName = (d["payeeName"] as? String).orEmpty().ifBlank { OwnerAdminPolicy.OWNER_DISPLAY_NAME },
                            merchantCode = (d["merchantCode"] as? String).orEmpty(),
                            yearlyPriceInr = (d["yearlyPriceInr"] as? Number)?.toInt() ?: 299,
                            monthlyPriceInr = (d["monthlyPriceInr"] as? Number)?.toInt() ?: 99,
                            promoEnabled = (d["promoEnabled"] as? Boolean) ?: false,
                            promoDiscountPercent = (d["promoDiscountPercent"] as? Number)?.toInt() ?: 70,
                            promoEndsAtEpochMs = (d["promoEndsAtEpochMs"] as? Number)?.toLong() ?: 0L,
                            receiptWebhookUrl = (d["receiptWebhookUrl"] as? String).orEmpty(),
                            ownerNotificationEmail = (d["ownerNotificationEmail"] as? String).orEmpty().ifBlank { "lakshaykumar734@gmail.com" },
                            razorpayKeyId = (d["razorpayKeyId"] as? String).orEmpty(),
                            razorpayPaymentLink = (d["razorpayPaymentLink"] as? String).orEmpty(),
                            officialQrBase64 = (d["officialQrBase64"] as? String).orEmpty()
                        )
                    )
                }
            }
    }

    fun observeUserProStatus(uid: String, onProChanged: (unlocked: Boolean, explicitlyRevoked: Boolean) -> Unit): ListenerRegistration? {
        val db = firestore ?: return null
        if (uid.isBlank()) return null
        val userReg = db.collection("users").document(uid)
            .addSnapshotListener { doc, _ ->
                if (doc != null && doc.exists()) {
                    val unlocked = (doc.get("proUnlocked") as? Boolean) ?: false
                    val revoked = (doc.get("proRevokedByAdmin") as? Boolean) ?: false
                    onProChanged(unlocked, revoked)
                }
            }
        val entReg = db.collection("entitlements").document(uid)
            .addSnapshotListener { doc, _ ->
                if (doc != null && doc.exists()) {
                    val unlocked = (doc.get("proUnlocked") as? Boolean) ?: false
                    val revoked = (doc.get("revoked") as? Boolean) ?: false
                    onProChanged(unlocked, revoked)
                }
            }
        return ListenerRegistration {
            userReg.remove()
            entReg.remove()
        }
    }

    fun observeAppUpdateConfig(onUpdate: (AppUpdateConfig) -> Unit): ListenerRegistration? {
        val db = firestore ?: return null
        return db.collection("app_config").document("app_update")
            .addSnapshotListener { doc, _ ->
                if (doc != null && doc.exists()) {
                    val d = doc.data.orEmpty()
                    onUpdate(
                        AppUpdateConfig(
                            latestVersionCode = (d["latestVersionCode"] as? Number)?.toInt() ?: 0,
                            latestVersionName = (d["latestVersionName"] as? String).orEmpty(),
                            apkDownloadUrl = (d["apkDownloadUrl"] as? String).orEmpty(),
                            releaseNotes = (d["releaseNotes"] as? String).orEmpty(),
                            forceUpdate = (d["forceUpdate"] as? Boolean) ?: false,
                            updatedAtMs = (d["updatedAt"] as? Number)?.toLong() ?: 0L
                        )
                    )
                }
            }
    }

    suspend fun saveAppUpdateConfig(config: AppUpdateConfig): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        return try {
            requireVerifiedAdmin()
            withTimeout(10_000L) {
                db.collection("app_config").document("app_update")
                    .set(
                        mapOf(
                            "latestVersionCode" to config.latestVersionCode,
                            "latestVersionName" to config.latestVersionName.trim(),
                            "apkDownloadUrl" to config.apkDownloadUrl.trim(),
                            "releaseNotes" to config.releaseNotes.trim(),
                            "forceUpdate" to config.forceUpdate,
                            "updatedAt" to System.currentTimeMillis()
                        ),
                        SetOptions.merge()
                    )
                    .await()
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveBillingConfig(config: OwnerBillingConfig): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        return try {
            requireVerifiedAdmin()
            withTimeout(10_000L) {
                db.collection("app_config").document("billing")
                    .set(
                        mapOf(
                            "upiId" to config.upiId.trim().ifBlank { OwnerAdminPolicy.DEFAULT_OWNER_UPI_ID },
                            "payeeName" to config.payeeName.trim().ifBlank { OwnerAdminPolicy.OWNER_DISPLAY_NAME },
                            "merchantCode" to config.merchantCode.trim(),
                            "yearlyPriceInr" to config.yearlyPriceInr,
                            "monthlyPriceInr" to config.monthlyPriceInr,
                            "promoEnabled" to config.promoEnabled,
                            "promoDiscountPercent" to config.promoDiscountPercent.coerceIn(5, 95),
                            "promoEndsAtEpochMs" to config.promoEndsAtEpochMs,
                            "receiptWebhookUrl" to config.receiptWebhookUrl.trim(),
                            "ownerNotificationEmail" to config.ownerNotificationEmail.trim().ifBlank { "lakshaykumar734@gmail.com" },
                            "razorpayKeyId" to config.razorpayKeyId.trim(),
                            "razorpayPaymentLink" to config.razorpayPaymentLink.trim(),
                            "officialQrBase64" to config.officialQrBase64.trim(),
                            "updatedAt" to System.currentTimeMillis()
                        ),
                        SetOptions.merge()
                    )
                    .await()
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun submitUpiPaymentClaim(
        uid: String,
        email: String,
        displayName: String,
        amountInr: Int,
        planLabel: String,
        utrNumber: String
    ): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        val cleanUtr = utrNumber.trim()
        if (cleanUtr.length < 6) {
            return Result.failure(IllegalArgumentException("Enter a valid UPI Transaction ID / 12-digit UTR number."))
        }
        return try {
            withTimeout(10_000L) {
                val id = "${uid.take(8)}_${System.currentTimeMillis()}"
                db.collection("payment_requests").document(id)
                    .set(
                        mapOf(
                            "claimId" to id,
                            "uid" to uid,
                            "email" to email,
                            "displayName" to displayName.ifBlank { email.ifBlank { "FoXus User" } },
                            "amountInr" to amountInr,
                            "planLabel" to planLabel,
                            "utrNumber" to cleanUtr,
                            "status" to "PENDING",
                            "createdAtMs" to System.currentTimeMillis()
                        )
                    )
                    .await()
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchPendingUpiClaims(): Result<List<PendingUpiClaim>> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        return try {
            requireVerifiedAdmin()
            withTimeout(10_000L) {
                val snap = db.collection("payment_requests").get().await()
                val claims = snap.documents.mapNotNull { doc ->
                    val d = doc.data ?: return@mapNotNull null
                    PendingUpiClaim(
                        claimId = (d["claimId"] as? String) ?: doc.id,
                        uid = (d["uid"] as? String).orEmpty(),
                        email = (d["email"] as? String).orEmpty(),
                        displayName = (d["displayName"] as? String).orEmpty(),
                        amountInr = (d["amountInr"] as? Number)?.toInt() ?: 0,
                        planLabel = (d["planLabel"] as? String).orEmpty(),
                        utrNumber = (d["utrNumber"] as? String).orEmpty(),
                        status = (d["status"] as? String) ?: "PENDING",
                        createdAtMs = (d["createdAtMs"] as? Number)?.toLong() ?: 0L
                    )
                }.sortedByDescending { it.createdAtMs }
                Result.success(claims)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun matchAndApproveUpiCredit(amountInr: Int, extractedUtr: String?): Boolean {
        return matchAndApproveUpiCreditClaim(amountInr, extractedUtr) != null
    }

    suspend fun matchAndApproveUpiCreditClaim(amountInr: Int, extractedUtr: String?): PendingUpiClaim? {
        val db = firestore ?: return null
        return try {
            requireVerifiedAdmin()
            withTimeout(10_000L) {
                val snap = db.collection("payment_requests")
                    .whereEqualTo("status", "PENDING")
                    .get()
                    .await()
                val recentCutoff = System.currentTimeMillis() - 30L * 60L * 1000L
                val pending = snap.documents.mapNotNull { doc ->
                    val d = doc.data ?: return@mapNotNull null
                    PendingUpiClaim(
                        claimId = (d["claimId"] as? String) ?: doc.id,
                        uid = (d["uid"] as? String).orEmpty(),
                        email = (d["email"] as? String).orEmpty(),
                        displayName = (d["displayName"] as? String).orEmpty(),
                        amountInr = (d["amountInr"] as? Number)?.toInt() ?: 0,
                        planLabel = (d["planLabel"] as? String).orEmpty(),
                        utrNumber = (d["utrNumber"] as? String).orEmpty(),
                        status = (d["status"] as? String) ?: "PENDING",
                        createdAtMs = (d["createdAtMs"] as? Number)?.toLong() ?: 0L
                    )
                }.sortedByDescending { it.createdAtMs }

                val matched = pending.firstOrNull { claim ->
                    !extractedUtr.isNullOrBlank() && claim.utrNumber.equals(extractedUtr, ignoreCase = true)
                } ?: pending.firstOrNull { claim ->
                    claim.amountInr == amountInr && claim.createdAtMs >= recentCutoff
                } ?: return@withTimeout null

                if (resolveUpiClaim(matched.claimId, matched.uid, approve = true).isSuccess) {
                    matched
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun resolveUpiClaim(claimId: String, targetUid: String, approve: Boolean): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        return try {
            val (actorUid, actorEmail) = requireVerifiedAdmin()
            withTimeout(10_000L) {
                val claimDoc = db.collection("payment_requests").document(claimId).get().await()
                if (!claimDoc.exists()) {
                    throw IllegalArgumentException("Payment claim record not found.")
                }
                val currentStatus = claimDoc.getString("status").orEmpty()
                if (currentStatus == "APPROVED" || currentStatus == "REJECTED") {
                    throw IllegalStateException("Payment claim already resolved ($currentStatus).")
                }
                val verifiedUid = targetUid.ifBlank { claimDoc.getString("uid").orEmpty() }
                val claimEmail = claimDoc.getString("email").orEmpty()
                val claimPlan = claimDoc.getString("planLabel").orEmpty().ifBlank { "PRO" }
                val claimUtr = claimDoc.getString("utrNumber").orEmpty()
                val claimAmt = (claimDoc.get("amountInr") as? Number)?.toInt() ?: 0
                val now = System.currentTimeMillis()

                val batch = db.batch()
                batch.set(
                    db.collection("payment_requests").document(claimId),
                    mapOf(
                        "status" to if (approve) "APPROVED" else "REJECTED",
                        "resolvedAtMs" to now,
                        "resolvedByUid" to actorUid,
                        "resolvedByEmail" to actorEmail
                    ),
                    SetOptions.merge()
                )
                if (approve && verifiedUid.isNotBlank()) {
                    batch.set(
                        db.collection("users").document(verifiedUid),
                        mapOf(
                            "proUnlocked" to true,
                            "proRevokedByAdmin" to false,
                            "proGrantedBy" to actorEmail.ifBlank { actorUid },
                            "proPlanLabel" to claimPlan,
                            "proUpdatedAt" to now,
                            "updatedAt" to now
                        ),
                        SetOptions.merge()
                    )
                    batch.set(
                        db.collection("entitlements").document(verifiedUid),
                        mapOf(
                            "uid" to verifiedUid,
                            "email" to claimEmail,
                            "proUnlocked" to true,
                            "revoked" to false,
                            "source" to "ADMIN_PAYMENT_APPROVED",
                            "planLabel" to claimPlan,
                            "claimId" to claimId,
                            "utrNumber" to claimUtr,
                            "amountInr" to claimAmt,
                            "grantedByUid" to actorUid,
                            "grantedByEmail" to actorEmail,
                            "updatedAtMs" to now
                        ),
                        SetOptions.merge()
                    )
                }
                batch.commit().await()
                writeAuditLog(
                    action = if (approve) "PAYMENT_APPROVED" else "PAYMENT_REJECTED",
                    actorUid = actorUid,
                    actorEmail = actorEmail,
                    targetUid = verifiedUid,
                    targetEmail = claimEmail,
                    details = "Claim $claimId ($claimPlan, ₹$claimAmt, UTR: $claimUtr) ${if (approve) "approved" else "rejected"}"
                )
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Live listener for PENDING student UPI / QR payment requests so the Owner gets instant
     * popup + push notifications without polling.
     */
    fun observePendingUpiClaims(onClaims: (List<PendingUpiClaim>) -> Unit): ListenerRegistration? {
        val db = firestore ?: return null
        return db.collection("payment_requests")
            .whereEqualTo("status", "PENDING")
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                val claims = snap.documents.mapNotNull { doc ->
                    val d = doc.data ?: return@mapNotNull null
                    PendingUpiClaim(
                        claimId = (d["claimId"] as? String) ?: doc.id,
                        uid = (d["uid"] as? String).orEmpty(),
                        email = (d["email"] as? String).orEmpty(),
                        displayName = (d["displayName"] as? String).orEmpty(),
                        amountInr = (d["amountInr"] as? Number)?.toInt() ?: 0,
                        planLabel = (d["planLabel"] as? String).orEmpty(),
                        utrNumber = (d["utrNumber"] as? String).orEmpty(),
                        status = (d["status"] as? String) ?: "PENDING",
                        createdAtMs = (d["createdAtMs"] as? Number)?.toLong() ?: 0L
                    )
                }.sortedByDescending { it.createdAtMs }
                onClaims(claims)
            }
    }

    /**
     * Dispatches real transactional emails (customer PRO order receipt or owner waiting-approval alert)
     * via BOTH free Google Apps Script Web App webhook (when configured) AND Firestore `mail` collection.
     */
    suspend fun dispatchOrderEmailNotification(
        webhookUrl: String,
        toEmail: String,
        subject: String,
        htmlBody: String,
        plainText: String
    ): Boolean {
        val cleanEmail = toEmail.trim()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) return false
        var anyDelivered = false

        // 1. Best-effort Firestore `mail` collection entry (works if Trigger Email or backend listens)
        runCatching {
            firestore?.collection("mail")?.add(
                mapOf(
                    "to" to cleanEmail,
                    "message" to mapOf(
                        "subject" to subject,
                        "text" to plainText,
                        "html" to htmlBody
                    ),
                    "createdAtMs" to System.currentTimeMillis()
                )
            )?.await()
        }

        // 2. Free Google Apps Script Web App Webhook (100% free Gmail delivery with zero server)
        val cleanHook = webhookUrl.trim()
        if (cleanHook.startsWith("https://")) {
            runCatching {
                val payload = JSONObject().apply {
                    put("to", cleanEmail)
                    put("subject", subject)
                    put("html", htmlBody)
                    put("text", plainText)
                }.toString()
                val req = Request.Builder()
                    .url(cleanHook)
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                transferClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        anyDelivered = true
                    }
                }
            }
        }
        return anyDelivered
    }

    suspend fun fetchAppUpdateConfig(): Result<AppUpdateConfig> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        return try {
            withTimeout(10_000L) {
                val doc = db.collection("app_config").document("app_update").get().await()
                if (!doc.exists()) return@withTimeout Result.success(AppUpdateConfig())
                val d = doc.data.orEmpty()
                Result.success(
                    AppUpdateConfig(
                        latestVersionCode = (d["latestVersionCode"] as? Number)?.toInt() ?: 0,
                        latestVersionName = (d["latestVersionName"] as? String).orEmpty(),
                        apkDownloadUrl = (d["apkDownloadUrl"] as? String).orEmpty(),
                        releaseNotes = (d["releaseNotes"] as? String).orEmpty(),
                        forceUpdate = (d["forceUpdate"] as? Boolean) ?: false,
                        updatedAtMs = (d["updatedAt"] as? Number)?.toLong() ?: 0L
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Uploads a signed APK directly from Owner Admin Console to a public GitHub Release
     * (100% free CDN hosting up to 2GB per file) and returns its direct browser_download_url.
     */
    suspend fun uploadApkToGitHubRelease(
        repoSlug: String,
        githubToken: String,
        versionName: String,
        releaseNotes: String,
        apkFile: File,
        onProgress: (Float) -> Unit
    ): Result<String> {
        val cleanRepo = repoSlug.trim().removePrefix("https://github.com/").trim('/')
        val cleanToken = githubToken.trim()
        if (!cleanRepo.contains("/")) {
            return Result.failure(IllegalArgumentException("Enter GitHub repo as username/repo (e.g. lakshay/foxus-releases)"))
        }
        if (cleanToken.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter your GitHub Personal Access Token (classic/fine-grained with Contents: Read & Write)."))
        }
        if (!apkFile.exists() || apkFile.length() < 100_000L) {
            return Result.failure(IllegalArgumentException("Selected APK file is missing or invalid."))
        }
        val tagName = "v${versionName.trim().ifBlank { System.currentTimeMillis().toString() }}"
        val assetName = "FoXus-$tagName-Release.apk"
        return try {
            // 1. Check if tag release already exists; otherwise create it
            val getReleaseReq = Request.Builder()
                .url("https://api.github.com/repos/$cleanRepo/releases/tags/$tagName")
                .header("Authorization", "Bearer $cleanToken")
                .header("Accept", "application/vnd.github+json")
                .build()
            var releaseJson: JSONObject? = null
            transferClient.newCall(getReleaseReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    releaseJson = JSONObject(resp.body?.string().orEmpty())
                }
            }
            if (releaseJson == null) {
                val createPayload = JSONObject().apply {
                    put("tag_name", tagName)
                    put("name", "FoXus $tagName")
                    put("body", releaseNotes.ifBlank { "FoXus release $tagName" })
                    put("draft", false)
                    put("prerelease", false)
                }.toString()
                val createReq = Request.Builder()
                    .url("https://api.github.com/repos/$cleanRepo/releases")
                    .header("Authorization", "Bearer $cleanToken")
                    .header("Accept", "application/vnd.github+json")
                    .post(createPayload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                transferClient.newCall(createReq).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return Result.failure(IllegalStateException("GitHub Release create failed (${resp.code}): $raw"))
                    }
                    releaseJson = JSONObject(raw)
                }
            }
            val rel = releaseJson ?: return Result.failure(IllegalStateException("Missing release metadata from GitHub"))
            // Delete duplicate asset if re-uploading same version tag
            val assetsArr = rel.optJSONArray("assets")
            if (assetsArr != null) {
                for (i in 0 until assetsArr.length()) {
                    val asset = assetsArr.optJSONObject(i) ?: continue
                    if (asset.optString("name") == assetName) {
                        val assetId = asset.optLong("id", 0L)
                        if (assetId > 0L) {
                            val delReq = Request.Builder()
                                .url("https://api.github.com/repos/$cleanRepo/releases/assets/$assetId")
                                .header("Authorization", "Bearer $cleanToken")
                                .header("Accept", "application/vnd.github+json")
                                .delete()
                                .build()
                            runCatching { transferClient.newCall(delReq).execute().close() }
                        }
                    }
                }
            }
            val uploadTemplate = rel.optString("upload_url").substringBefore("{")
            if (uploadTemplate.isBlank()) {
                return Result.failure(IllegalStateException("GitHub upload_url missing."))
            }
            val totalBytes = apkFile.length().coerceAtLeast(1L)
            val streamingBody = object : RequestBody() {
                override fun contentType() = "application/vnd.android.package-archive".toMediaType()
                override fun contentLength() = totalBytes
                override fun writeTo(sink: BufferedSink) {
                    val buf = ByteArray(16 * 1024)
                    var uploaded = 0L
                    FileInputStream(apkFile).use { input ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            sink.write(buf, 0, read)
                            uploaded += read
                            onProgress((uploaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            val uploadReq = Request.Builder()
                .url("$uploadTemplate?name=$assetName")
                .header("Authorization", "Bearer $cleanToken")
                .header("Accept", "application/vnd.github+json")
                .post(streamingBody)
                .build()
            transferClient.newCall(uploadReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return Result.failure(IllegalStateException("GitHub APK upload failed (${resp.code}): $raw"))
                }
                val assetJson = JSONObject(raw)
                val downloadUrl = assetJson.optString("browser_download_url")
                if (downloadUrl.isBlank()) {
                    return Result.failure(IllegalStateException("Uploaded but missing browser_download_url"))
                }
                Result.success(downloadUrl)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Streams the binary APK directly via OkHttp (handling GitHub & Google Drive redirects cleanly)
     * and validates the ZIP/APK magic header (`PK`) before launching Android installer.
     */
    suspend fun downloadApkWithProgress(
        rawUrl: String,
        destFile: File,
        onProgress: (Float) -> Unit
    ): Result<File> {
        val directUrl = OwnerAdminPolicy.let { com.example.domain.admin.OtaUpdateUrlHelper.toDirectDownloadUrl(rawUrl) }
        if (directUrl.isBlank()) return Result.failure(IllegalArgumentException("Blank APK download URL"))
        return try {
            destFile.parentFile?.mkdirs()
            if (destFile.exists()) destFile.delete()
            val req = Request.Builder()
                .url(directUrl)
                .header("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
                .build()
            transferClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return Result.failure(IllegalStateException("Download HTTP ${resp.code}"))
                }
                val body = resp.body ?: return Result.failure(IllegalStateException("Empty download body"))
                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                if (contentType.contains("text/html")) {
                    return Result.failure(IllegalStateException("Link returned a web page instead of the APK binary. Check Drive 'Anyone with link' or GitHub Release asset URL."))
                }
                val total = body.contentLength()
                val buf = ByteArray(16 * 1024)
                var downloaded = 0L
                body.byteStream().use { input ->
                    FileOutputStream(destFile).use { output ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            downloaded += read
                            if (total > 0L) {
                                onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
            }
            if (destFile.length() < 500_000L) {
                destFile.delete()
                return Result.failure(IllegalStateException("Downloaded file is too small to be a valid FoXus APK."))
            }
            val header = ByteArray(2)
            FileInputStream(destFile).use { it.read(header) }
            if (header[0] != 0x50.toByte() || header[1] != 0x4B.toByte()) {
                destFile.delete()
                return Result.failure(IllegalStateException("Downloaded file is not a valid APK package (may be a Drive permission page)."))
            }
            onProgress(1f)
            Result.success(destFile)
        } catch (e: Exception) {
            runCatching { destFile.delete() }
            Result.failure(e)
        }
    }
}
