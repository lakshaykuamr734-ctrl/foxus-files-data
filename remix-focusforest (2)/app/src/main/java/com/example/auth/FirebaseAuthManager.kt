package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.data.local.DataStoreManager
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.UUID

data class AuthUser(
    val uid: String,
    val email: String? = null,
    val displayName: String? = null,
    val isAnonymous: Boolean = false,
    val isEmailVerified: Boolean = false,
    val providerId: String = "password", // "google.com", "password", "anonymous"
    val photoUrl: String? = null
)

data class AuthUserState(
    val user: AuthUser? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class FirebaseAuthManager(
    private val context: Context
) {
    private val dataStoreManager = DataStoreManager(context)
    private val scope = CoroutineScope(Dispatchers.IO)

    private val auth: FirebaseAuth? = try {
        FirebaseAuth.getInstance()
    } catch (_: Exception) {
        null
    }

    private val _authState = MutableStateFlow(AuthUserState())
    val authState: StateFlow<AuthUserState> = _authState.asStateFlow()

    init {
        val fbUser = auth?.currentUser
        if (fbUser != null) {
            _authState.value = AuthUserState(user = fbUser.toAuthUser())
        }

        auth?.addAuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            if (user != null) {
                val authUser = user.toAuthUser()
                _authState.value = _authState.value.copy(user = authUser, isLoading = false, errorMessage = null)
                scope.launch {
                    dataStoreManager.saveAuthSession(
                        uid = authUser.uid,
                        email = authUser.email,
                        displayName = authUser.displayName,
                        provider = authUser.providerId,
                        isAnonymous = authUser.isAnonymous,
                        photoUrl = authUser.photoUrl
                    )
                }
            } else {
                _authState.value = _authState.value.copy(user = null, isLoading = false)
            }
        }
    }

    val currentUser: AuthUser?
        get() = _authState.value.user

    val isUserSignedIn: Boolean
        get() = _authState.value.user != null

    /**
     * Genuine Firebase Anonymous Sign-In (requires Anonymous provider enabled in Firebase Console).
     */
    suspend fun signInAnonymously(): Result<AuthUser> {
        val firebaseAuth = auth ?: return failAuth("Firebase Auth is not initialized.")
        _authState.value = _authState.value.copy(isLoading = true, errorMessage = null)
        return try {
            val result: AuthResult = firebaseAuth.signInAnonymously().await()
            val fbUser = result.user ?: return failAuth("Anonymous sign-in returned no user.")
            val authUser = fbUser.toAuthUser().copy(
                displayName = fbUser.displayName ?: "Guest Focus Seeker",
                isAnonymous = true,
                providerId = "anonymous"
            )
            persistUser(authUser)
            Result.success(authUser)
        } catch (e: Exception) {
            failAuth(mapFriendlyAuthError(e))
        }
    }

    /**
     * Genuine Firebase Email & Password Sign-In.
     */
    suspend fun signInWithEmail(email: String, pass: String): Result<AuthUser> {
        val firebaseAuth = auth ?: return failAuth("Firebase Auth is not initialized.")
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank() || pass.isBlank()) {
            return failAuth("Please enter both email and password.")
        }
        _authState.value = _authState.value.copy(isLoading = true, errorMessage = null)
        return try {
            val result = firebaseAuth.signInWithEmailAndPassword(trimmedEmail, pass).await()
            val fbUser = result.user ?: return failAuth("Sign-in succeeded without a user profile.")
            val authUser = fbUser.toAuthUser()
            persistUser(authUser)
            Result.success(authUser)
        } catch (e: Exception) {
            failAuth(mapFriendlyAuthError(e))
        }
    }

    /**
     * Genuine Firebase Email & Password Registration.
     */
    suspend fun signUpWithEmail(email: String, pass: String): Result<AuthUser> {
        val firebaseAuth = auth ?: return failAuth("Firebase Auth is not initialized.")
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank() || pass.length < 6) {
            return failAuth("Enter a valid email and a password of at least 6 characters.")
        }
        _authState.value = _authState.value.copy(isLoading = true, errorMessage = null)
        return try {
            val result = firebaseAuth.createUserWithEmailAndPassword(trimmedEmail, pass).await()
            val fbUser = result.user ?: return failAuth("Account creation returned no user profile.")
            val authUser = fbUser.toAuthUser()
            persistUser(authUser)
            Result.success(authUser)
        } catch (e: Exception) {
            failAuth(mapFriendlyAuthError(e))
        }
    }

    /**
     * Genuine Google Sign-In via Android Credential Manager + Firebase GoogleAuthProvider.
     * Never bypasses authentication or synthesizes mock accounts on error.
     */
    suspend fun signInWithGoogle(context: Context, serverClientId: String): Result<AuthUser> {
        val firebaseAuth = auth ?: return failAuth("Firebase Auth is not initialized.")
        if (serverClientId.isBlank()) {
            return failAuth("Missing Web OAuth client ID in google-services.json.")
        }
        _authState.value = _authState.value.copy(isLoading = true, errorMessage = null)
        val startedAtMs = System.currentTimeMillis()
        val activity = context.findActivity()
        return try {
            val uiContext = activity ?: context
            val credentialManager = CredentialManager.create(uiContext)
            val hashedNonce = generateHashedNonce()

            val response: GetCredentialResponse = try {
                val explicitSignInOption = GetSignInWithGoogleOption.Builder(serverClientId)
                    .setNonce(hashedNonce)
                    .build()
                val explicitRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(explicitSignInOption)
                    .build()
                credentialManager.getCredential(context = uiContext, request = explicitRequest)
            } catch (_: NoCredentialException) {
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(serverClientId)
                    .setAutoSelectEnabled(false)
                    .setNonce(hashedNonce)
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()
                credentialManager.getCredential(context = uiContext, request = request)
            }

            val credential = response.credential
            if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                return failAuth("Unsupported credential type returned by Google Sign-In.")
            }

            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val idToken = googleIdTokenCredential.idToken
            val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = firebaseAuth.signInWithCredential(firebaseCredential).await()
            val fbUser = authResult.user
                ?: return failAuth("Firebase did not return an authenticated Google user.")

            val resolvedUser = fbUser.toAuthUser().copy(
                displayName = fbUser.displayName?.takeIf { it.isNotBlank() }
                    ?: googleIdTokenCredential.displayName
                    ?: googleIdTokenCredential.givenName,
                email = fbUser.email?.takeIf { it.isNotBlank() } ?: googleIdTokenCredential.id,
                isEmailVerified = fbUser.isEmailVerified || true,
                providerId = "google.com",
                photoUrl = fbUser.photoUrl?.toString()
                    ?: googleIdTokenCredential.profilePictureUri?.toString()
            )
            persistUser(resolvedUser)
            Result.success(resolvedUser)
        } catch (cancel: GetCredentialCancellationException) {
            val elapsedMs = System.currentTimeMillis() - startedAtMs
            val detail = cancel.errorMessage?.toString().orEmpty()
            // Play Services CredentialManager immediately returns RESULT_CANCELED ("activity is cancelled")
            // without showing an account chooser if the APK SHA-1 isn't registered on Google Cloud OAuth yet.
            // Fall back to real Firebase Web OAuth (Custom Tabs) so Google Sign-In still works cleanly.
            val looksLikeSystemAbort = elapsedMs < 1500L || detail.contains("activity is cancelled", ignoreCase = true)
            if (activity != null && looksLikeSystemAbort) {
                signInWithGoogleWebOAuth(firebaseAuth, activity)
            } else {
                failAuth("Google Sign-In was cancelled.")
            }
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: ""
            val shouldFallbackWeb = activity != null && (
                e is NoCredentialException ||
                    msg.contains("NoCredential", ignoreCase = true) ||
                    msg.contains("10:", ignoreCase = true) ||
                    msg.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                    msg.contains("Cannot find a matching credential", ignoreCase = true)
                )
            if (shouldFallbackWeb) {
                signInWithGoogleWebOAuth(firebaseAuth, activity!!)
            } else {
                failAuth(mapFriendlyAuthError(e))
            }
        }
    }

    private suspend fun signInWithGoogleWebOAuth(
        firebaseAuth: FirebaseAuth,
        activity: Activity
    ): Result<AuthUser> {
        return try {
            val pendingTask = firebaseAuth.pendingAuthResult
            val authResult = withContext(Dispatchers.Main) {
                if (pendingTask != null) {
                    pendingTask.await()
                } else {
                    val provider = OAuthProvider.newBuilder("google.com", firebaseAuth)
                        .addCustomParameter("prompt", "select_account")
                        .build()
                    firebaseAuth.startActivityForSignInWithProvider(activity, provider).await()
                }
            }
            val fbUser = authResult.user
                ?: return failAuth("Google OAuth completed without returning a user.")
            val resolvedUser = fbUser.toAuthUser().copy(
                providerId = "google.com",
                isEmailVerified = true
            )
            persistUser(resolvedUser)
            Result.success(resolvedUser)
        } catch (oauthErr: Exception) {
            failAuth(mapFriendlyAuthError(oauthErr))
        }
    }

    private suspend fun persistUser(user: AuthUser) {
        dataStoreManager.saveAuthSession(
            uid = user.uid,
            email = user.email,
            displayName = user.displayName,
            provider = user.providerId,
            isAnonymous = user.isAnonymous,
            photoUrl = user.photoUrl
        )
        _authState.value = AuthUserState(user = user, isLoading = false, errorMessage = null)
    }

    private fun failAuth(message: String): Result<AuthUser> {
        _authState.value = _authState.value.copy(isLoading = false, errorMessage = message)
        return Result.failure(IllegalStateException(message))
    }

    /**
     * Sign out of Firebase Auth and clear local auth session (cloud data stays safely in Firestore).
     */
    fun signOut() {
        auth?.signOut()
        scope.launch {
            dataStoreManager.clearAuthSession()
        }
        _authState.value = AuthUserState(user = null, isLoading = false, errorMessage = null)
    }

    fun clearError() {
        _authState.value = _authState.value.copy(errorMessage = null)
    }

    private fun FirebaseUser.toAuthUser(): AuthUser {
        val resolvedProvider = providerData
            .firstOrNull { !it.providerId.equals("firebase", ignoreCase = true) }
            ?.providerId
            ?: providerData.firstOrNull()?.providerId
            ?: if (isAnonymous) "anonymous" else "password"
        return AuthUser(
            uid = uid,
            email = email,
            displayName = displayName,
            isAnonymous = isAnonymous,
            isEmailVerified = isEmailVerified || resolvedProvider == "google.com",
            providerId = resolvedProvider,
            photoUrl = photoUrl?.toString()
        )
    }

    private fun generateHashedNonce(): String {
        val rawNonce = UUID.randomUUID().toString()
        val digest = MessageDigest.getInstance("SHA-256").digest(rawNonce.toByteArray())
        return digest.fold("") { str, byte -> str + "%02x".format(byte) }
    }

    private fun Context.findActivity(): Activity? {
        var current: Context? = this
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    private fun mapFriendlyAuthError(e: Exception): String {
        val raw = e.localizedMessage ?: e.message ?: "Authentication failed."
        return when {
            raw.contains("10:", ignoreCase = true) ||
                raw.contains("DEVELOPER_ERROR", ignoreCase = true) ->
                "Google Sign-In configuration mismatch (check SHA-1 & Web Client ID in Firebase Console)."
            raw.contains("NoCredentialException", ignoreCase = true) ||
                raw.contains("Cannot find a matching credential", ignoreCase = true) ->
                "No Google account is signed in on this device or Google Play Services needs updating."
            raw.contains("operation is not allowed", ignoreCase = true) ||
                raw.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
                "Enable this sign-in provider in Firebase Console -> Authentication -> Sign-in method."
            raw.contains("network", ignoreCase = true) ->
                "Network connection required to sign in with your account."
            else -> raw
        }
    }
}
