package `in`.cloudignite.placeverify.feature.auth

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import `in`.cloudignite.placeverify.R
import `in`.cloudignite.placeverify.data.repository.UserRepository
import `in`.cloudignite.placeverify.ui.theme.HeroBannerGradient
import `in`.cloudignite.placeverify.ui.theme.VerifiedGreen
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.messaging.messaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "Auth"

data class AuthValidationResult(
    val isValid: Boolean,
    val emailError: String? = null,
    val passwordError: String? = null,
    val nameError: String? = null,
    val confirmPasswordError: String? = null,
    val termsError: String? = null
)

object AuthFormValidator {
    private val EMAIL_REGEX = Regex("""^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$""")

    fun isValidEmail(email: String): Boolean = EMAIL_REGEX.matches(email.trim())

    fun validateLogin(email: String, password: String): AuthValidationResult {
        val emailErr = if (email.isBlank()) {
            "Email is required"
        } else if (!EMAIL_REGEX.matches(email.trim())) {
            "Enter a valid email address"
        } else null

        val passErr = if (password.isBlank()) {
            "Password is required"
        } else if (password.length < 8) {
            "Password must be at least 8 characters"
        } else null

        return AuthValidationResult(
            isValid = emailErr == null && passErr == null,
            emailError = emailErr,
            passwordError = passErr
        )
    }

    fun validateRegistration(
        name: String,
        email: String,
        password: String,
        confirmPassword: String,
        acceptedTerms: Boolean
    ): AuthValidationResult {
        val base = validateLogin(email, password)
        val nameErr = if (name.trim().length < 2) "Full name is required" else null
        val confirmErr = if (confirmPassword != password) "Passwords do not match" else null
        val termsErr = if (!acceptedTerms) "Please accept the Terms and Privacy Policy" else null

        return base.copy(
            isValid = base.isValid && nameErr == null && confirmErr == null && termsErr == null,
            nameError = nameErr,
            confirmPasswordError = confirmErr,
            termsError = termsErr
        )
    }
}

/**
 * Silent auto-sign-in using GetGoogleIdOption in its own GetCredentialRequest (one option per request).
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (e: Exception) {
        onUnauthenticated()
        return
    }

    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val result = credentialManager.getCredential(context, request)
            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
                val authRes = Firebase.auth.signInWithCredential(authCredential).await()
                val user = authRes.user
                if (user != null) {
                    onPostSignInSetup(context, user.displayName.orEmpty(), user.email.orEmpty())
                }
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * Interactive Google Sign-In using GetSignInWithGoogleOption in its own GetCredentialRequest.
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (e: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val activity = context as? Activity
            val result = if (activity != null) {
                credentialManager.getCredential(activity, request)
            } else {
                credentialManager.getCredential(context, request)
            }
            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
                val authRes = Firebase.auth.signInWithCredential(authCredential).await()
                val user = authRes.user
                if (user != null) {
                    onPostSignInSetup(context, user.displayName.orEmpty(), user.email.orEmpty())
                }
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type received from Google Sign-In")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed. Please try again.")
        }
    }
}

private fun onEmailSignInClicked(
    context: Context,
    email: String,
    password: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    scope.launch {
        try {
            val cleanEmail = email.trim()
            val authRes = Firebase.auth.signInWithEmailAndPassword(cleanEmail, password).await()
            val user = authRes.user
            if (user != null) {
                val fallbackName = user.displayName?.takeIf { it.isNotBlank() }
                    ?: cleanEmail.substringBefore("@").ifBlank { "Student" }
                onPostSignInSetup(context, fallbackName, user.email ?: cleanEmail)
            }
            onAuthSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Email sign-in failed", e)
            onAuthError(mapFirebaseAuthError(e))
        }
    }
}

private fun onEmailSignUpClicked(
    context: Context,
    fullName: String,
    email: String,
    password: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    scope.launch {
        try {
            val cleanName = fullName.trim().take(100)
            val cleanEmail = email.trim()
            val authRes = Firebase.auth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val user = authRes.user
            if (user != null) {
                try {
                    user.updateProfile(
                        userProfileChangeRequest {
                            displayName = cleanName
                        }
                    ).await()
                } catch (profileErr: Exception) {
                    Log.w(TAG, "Non-fatal displayName update warning: ${profileErr.message}")
                }
                onPostSignInSetup(context, cleanName, user.email ?: cleanEmail)
            }
            onAuthSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Email sign-up failed", e)
            onAuthError(mapFirebaseAuthError(e))
        }
    }
}

private fun onPasswordResetClicked(
    email: String,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope
) {
    val cleanEmail = email.trim()
    if (!AuthFormValidator.isValidEmail(cleanEmail)) {
        onError("Enter your valid email address above to receive a password reset link.")
        return
    }
    scope.launch {
        try {
            Firebase.auth.sendPasswordResetEmail(cleanEmail).await()
            onSuccess("Password reset link sent to $cleanEmail. Check your inbox or spam folder.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Password reset failed", e)
            onError(mapFirebaseAuthError(e))
        }
    }
}

private fun mapFirebaseAuthError(e: Exception): String {
    return when (e) {
        is FirebaseAuthWeakPasswordException ->
            "Password is too weak. Please use at least 8 characters with letters and numbers."
        is FirebaseAuthUserCollisionException ->
            "An account already exists with this email. Try signing in or using Google Sign-In."
        is FirebaseAuthInvalidUserException ->
            "No account found with this email address. Please create an account first."
        is FirebaseAuthInvalidCredentialsException ->
            "Invalid email or password. Please check your credentials and try again."
        is FirebaseAuthException -> when (e.errorCode) {
            "ERROR_OPERATION_NOT_ALLOWED" ->
                "Email/Password sign-in is not enabled in Firebase Console yet."
            "ERROR_TOO_MANY_REQUESTS" ->
                "Too many attempts. Please wait a few minutes before trying again."
            "ERROR_NETWORK_REQUEST_FAILED" ->
                "Network error. Please check your internet connection."
            else -> e.localizedMessage ?: "Authentication failed. Please try again."
        }
        else -> e.localizedMessage ?: "Authentication failed. Please try again."
    }
}

private suspend fun onPostSignInSetup(
    context: Context,
    displayName: String,
    email: String
) {
    try {
        val userRepo = UserRepository(context.applicationContext)
        userRepo.ensureUserProfileExists(displayName = displayName, email = email)
        val fcmToken = try {
            Firebase.messaging.token.await()
        } catch (_: Exception) {
            null
        }
        if (!fcmToken.isNullOrBlank()) {
            userRepo.registerDeviceToken(fcmToken)
        }
        try {
            Firebase.messaging.subscribeToTopic("new_opportunities").await()
        } catch (_: Exception) {
        }
    } catch (e: Exception) {
        Log.w(TAG, "Post-sign-in profile/token setup non-fatal warning: ${e.message}")
    }
}

fun signOutUser(
    context: Context,
    credentialManager: CredentialManager,
    onSignOutComplete: () -> Unit,
    scope: CoroutineScope
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                UserRepository(context.applicationContext).unregisterCurrentDeviceToken()
            } catch (_: Exception) {
            }
            Firebase.auth.signOut()
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.e(TAG, "Failed to clear credential state", e)
            }
        }
        onSignOutComplete()
    }
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isGoogleLoading by rememberSaveable { mutableStateOf(false) }
    var isEmailLoading by rememberSaveable { mutableStateOf(false) }
    var isSignUpMode by rememberSaveable { mutableStateOf(false) }

    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var confirmPasswordVisible by rememberSaveable { mutableStateOf(false) }

    var validation by remember { mutableStateOf(AuthValidationResult(isValid = true)) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var infoMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var acceptedTerms by rememberSaveable { mutableStateOf(true) }

    val isBusy = isGoogleLoading || isEmailLoading

    val primaryGlow = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    val secondaryGlow = MaterialTheme.colorScheme.secondary.copy(alpha = 0.10f)

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawCircle(
                        color = primaryGlow,
                        radius = size.width * 0.65f,
                        center = Offset(size.width * 0.85f, size.height * 0.12f)
                    )
                    drawCircle(
                        color = secondaryGlow,
                        radius = size.width * 0.55f,
                        center = Offset(size.width * 0.15f, size.height * 0.88f)
                    )
                }
                .padding(innerPadding)
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Hero Brand Crest with outer halo
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(brush = HeroBannerGradient)
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(20.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = stringResource(R.string.app_name),
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    color = VerifiedGreen.copy(alpha = 0.12f),
                    contentColor = VerifiedGreen,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, VerifiedGreen.copy(alpha = 0.30f))
                ) {
                    Text(
                        text = "CAMPUS PLACEMENT INTELLIGENCE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(R.string.auth_headline),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Main Authentication Card (Google + Email/Password)
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Primary One-Tap Google Sign-In Button
                        Button(
                            onClick = {
                                if (!acceptedTerms) {
                                    errorMessage = "Please accept the Terms of Service and Privacy Policy to continue."
                                    return@Button
                                }
                                errorMessage = null
                                infoMessage = null
                                isGoogleLoading = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isGoogleLoading = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { errMsg ->
                                        isGoogleLoading = false
                                        errorMessage = errMsg
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        isGoogleLoading = false
                                    }
                                )
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("google_sign_in_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            if (isGoogleLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(text = stringResource(R.string.signing_in))
                            } else {
                                Text(
                                    text = stringResource(R.string.sign_in_with_google),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Divider
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f))
                            Text(
                                text = stringResource(R.string.auth_or_continue_email),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            HorizontalDivider(modifier = Modifier.weight(1f))
                        }

                        // Sign In / Create Account Mode Switcher
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            SegmentedButton(
                                selected = !isSignUpMode,
                                onClick = {
                                    isSignUpMode = false
                                    validation = AuthValidationResult(isValid = true)
                                    errorMessage = null
                                    infoMessage = null
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                modifier = Modifier.testTag("auth_mode_sign_in")
                            ) {
                                Text(text = stringResource(R.string.auth_tab_sign_in))
                            }
                            SegmentedButton(
                                selected = isSignUpMode,
                                onClick = {
                                    isSignUpMode = true
                                    validation = AuthValidationResult(isValid = true)
                                    errorMessage = null
                                    infoMessage = null
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                modifier = Modifier.testTag("auth_mode_sign_up")
                            ) {
                                Text(text = stringResource(R.string.auth_tab_create_account))
                            }
                        }

                        // Full Name (Create Account only)
                        AnimatedVisibility(visible = isSignUpMode) {
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = {
                                    fullName = it
                                    validation = validation.copy(nameError = null)
                                    errorMessage = null
                                },
                                label = { Text(stringResource(R.string.auth_full_name_label)) },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Outlined.Person, contentDescription = null)
                                },
                                singleLine = true,
                                enabled = !isBusy,
                                isError = validation.nameError != null,
                                supportingText = validation.nameError?.let { msg -> { Text(msg) } },
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_name_input")
                            )
                        }

                        // Email Address
                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                validation = validation.copy(emailError = null)
                                errorMessage = null
                                infoMessage = null
                            },
                            label = { Text(stringResource(R.string.auth_email_label)) },
                            leadingIcon = {
                                Icon(imageVector = Icons.Outlined.Email, contentDescription = null)
                            },
                            singleLine = true,
                            enabled = !isBusy,
                            isError = validation.emailError != null,
                            supportingText = validation.emailError?.let { msg -> { Text(msg) } },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_email_input")
                        )

                        // Password
                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                validation = validation.copy(passwordError = null)
                                errorMessage = null
                            },
                            label = { Text(stringResource(R.string.auth_password_label)) },
                            leadingIcon = {
                                Icon(imageVector = Icons.Outlined.Lock, contentDescription = null)
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier.testTag("auth_password_visibility_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) {
                                            Icons.Outlined.VisibilityOff
                                        } else {
                                            Icons.Outlined.Visibility
                                        },
                                        contentDescription = stringResource(
                                            if (passwordVisible) R.string.auth_hide_password else R.string.auth_show_password
                                        )
                                    )
                                }
                            },
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            singleLine = true,
                            enabled = !isBusy,
                            isError = validation.passwordError != null,
                            supportingText = validation.passwordError?.let { msg -> { Text(msg) } },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = if (isSignUpMode) ImeAction.Next else ImeAction.Done
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_password_input")
                        )

                        // Confirm Password (Create Account only)
                        AnimatedVisibility(visible = isSignUpMode) {
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = {
                                    confirmPassword = it
                                    validation = validation.copy(confirmPasswordError = null)
                                    errorMessage = null
                                },
                                label = { Text(stringResource(R.string.auth_confirm_password_label)) },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Outlined.Lock, contentDescription = null)
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { confirmPasswordVisible = !confirmPasswordVisible }
                                    ) {
                                        Icon(
                                            imageVector = if (confirmPasswordVisible) {
                                                Icons.Outlined.VisibilityOff
                                            } else {
                                                Icons.Outlined.Visibility
                                            },
                                            contentDescription = stringResource(
                                                if (confirmPasswordVisible) R.string.auth_hide_password else R.string.auth_show_password
                                            )
                                        )
                                    }
                                },
                                visualTransformation = if (confirmPasswordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                singleLine = true,
                                enabled = !isBusy,
                                isError = validation.confirmPasswordError != null,
                                supportingText = validation.confirmPasswordError?.let { msg -> { Text(msg) } },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_confirm_password_input")
                            )
                        }

                        // Forgot Password link (Sign In only)
                        if (!isSignUpMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        errorMessage = null
                                        infoMessage = null
                                        onPasswordResetClicked(
                                            email = email,
                                            onSuccess = { msg -> infoMessage = msg },
                                            onError = { err -> errorMessage = err },
                                            scope = scope
                                        )
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("forgot_password_button")
                                ) {
                                    Text(text = stringResource(R.string.auth_forgot_password))
                                }
                            }
                        }

                        // Terms & Privacy Policy Checkbox
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = acceptedTerms,
                                onCheckedChange = {
                                    acceptedTerms = it
                                    if (it) {
                                        errorMessage = null
                                        validation = validation.copy(termsError = null)
                                    }
                                },
                                modifier = Modifier.testTag("terms_checkbox")
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.auth_terms_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (infoMessage != null) {
                            Surface(
                                color = VerifiedGreen.copy(alpha = 0.14f),
                                contentColor = VerifiedGreen,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, VerifiedGreen.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_info_banner")
                            ) {
                                Text(
                                    text = infoMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }

                        if (errorMessage != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_error_banner")
                            ) {
                                Text(
                                    text = errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }

                        // Email Submit Button (Sign In or Create Account)
                        OutlinedButton(
                            onClick = {
                                errorMessage = null
                                infoMessage = null
                                if (isSignUpMode) {
                                    val result = AuthFormValidator.validateRegistration(
                                        name = fullName,
                                        email = email,
                                        password = password,
                                        confirmPassword = confirmPassword,
                                        acceptedTerms = acceptedTerms
                                    )
                                    validation = result
                                    if (!result.isValid) {
                                        if (result.termsError != null) {
                                            errorMessage = result.termsError
                                        }
                                        return@OutlinedButton
                                    }
                                    isEmailLoading = true
                                    onEmailSignUpClicked(
                                        context = context,
                                        fullName = fullName,
                                        email = email,
                                        password = password,
                                        onAuthSuccess = {
                                            isEmailLoading = false
                                            onAuthSuccess()
                                        },
                                        onAuthError = { err ->
                                            isEmailLoading = false
                                            errorMessage = err
                                        },
                                        scope = scope
                                    )
                                } else {
                                    if (!acceptedTerms) {
                                        errorMessage = "Please accept the Terms of Service and Privacy Policy to continue."
                                        return@OutlinedButton
                                    }
                                    val result = AuthFormValidator.validateLogin(email, password)
                                    validation = result
                                    if (!result.isValid) return@OutlinedButton
                                    isEmailLoading = true
                                    onEmailSignInClicked(
                                        context = context,
                                        email = email,
                                        password = password,
                                        onAuthSuccess = {
                                            isEmailLoading = false
                                            onAuthSuccess()
                                        },
                                        onAuthError = { err ->
                                            isEmailLoading = false
                                            errorMessage = err
                                        },
                                        scope = scope
                                    )
                                }
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag(if (isSignUpMode) "email_sign_up_button" else "email_sign_in_button")
                        ) {
                            if (isEmailLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = stringResource(
                                        if (isSignUpMode) R.string.auth_creating_account else R.string.signing_in
                                    )
                                )
                            } else {
                                Text(
                                    text = stringResource(
                                        if (isSignUpMode) R.string.auth_create_account_cta else R.string.auth_sign_in_email_cta
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Value Proposition Highlights
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ),
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        TrustHighlightRow(
                            icon = Icons.Default.AutoAwesome,
                            text = stringResource(R.string.auth_trust_badge_1),
                            subtitle = "Extract CTC, CGPA cutoffs & branches from PDFs or photos"
                        )
                        TrustHighlightRow(
                            icon = Icons.Default.CheckCircle,
                            text = stringResource(R.string.auth_trust_badge_2),
                            subtitle = "Zero spam — every drive verified against official sources"
                        )
                        TrustHighlightRow(
                            icon = Icons.Default.NotificationsActive,
                            text = stringResource(R.string.auth_trust_badge_3),
                            subtitle = "Automated alerts before application windows close"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = {
                            openCustomTab(context, "https://gen-lang-client-0663467023.web.app/privacy-policy.html")
                        },
                        modifier = Modifier.testTag("privacy_policy_link")
                    ) {
                        Text(text = stringResource(R.string.privacy_policy))
                    }
                    TextButton(
                        onClick = {
                            openCustomTab(context, "https://gen-lang-client-0663467023.web.app/delete-account.html")
                        },
                        modifier = Modifier.testTag("account_deletion_link")
                    ) {
                        Text(text = stringResource(R.string.terms_of_service))
                    }
                }
            }
        }
    }
}

@Composable
private fun TrustHighlightRow(
    icon: ImageVector,
    text: String,
    subtitle: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

fun openCustomTab(context: Context, url: String) {
    if (!url.startsWith("https://", ignoreCase = true)) return
    try {
        val customTabsIntent = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
        customTabsIntent.launchUrl(context, Uri.parse(url))
    } catch (_: Exception) {
    }
}
