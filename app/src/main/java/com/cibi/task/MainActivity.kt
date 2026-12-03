package com.cibi.task

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import androidx.work.WorkManager
import com.cibi.task.ui.AppleTheme
import com.cibi.task.ui.CnotHome
import com.cibi.task.ui.LoginScreen
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    private val app get() = application as CnotApplication
    private val prefs by lazy { getSharedPreferences("cnot-session", MODE_PRIVATE) }
    private var owner by mutableStateOf<String?>(null)
    private var loading by mutableStateOf(true)
    private var locked by mutableStateOf(false)
    private var signingIn = false
    private var requestedUnlock = false
    private var busy by mutableStateOf(false)
    private var message by mutableStateOf<String?>(null)
    private val credential =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == Activity.RESULT_OK) {
                unlockSuccess()
            } else {
                requestedUnlock = false
                message = "Unlock to continue."
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        owner = prefs.getString("owner", null)
        locked = owner != null
        val client = app.client
        if (client == null) {
            loading = false
        } else {
            lifecycleScope.launch {
                client.auth.sessionStatus.collect { status ->
                    when (status) {
                        is SessionStatus.Authenticated -> {
                            val newOwner = status.session.user?.id
                            if (newOwner != null) {
                                if (owner != newOwner) locked = !signingIn && prefs.getBoolean("has-session", false)
                                owner = newOwner
                                prefs
                                    .edit()
                                    .putString("owner", newOwner)
                                    .putBoolean("has-session", true)
                                    .apply()
                                signingIn = false
                                app.scheduleSync()
                            }
                            loading = false
                            maybeUnlock()
                        }
                        is SessionStatus.NotAuthenticated -> {
                            owner = null
                            locked = false
                            loading = false
                            requestedUnlock = false
                            prefs
                                .edit()
                                .remove("owner")
                                .remove("has-session")
                                .apply()
                        }
                        is SessionStatus.Initializing -> loading = owner == null
                        is SessionStatus.RefreshFailure -> {
                            loading = false
                            message = "You're offline. Changes sync when you're connected."
                            maybeUnlock()
                        }
                    }
                }
            }
        }
        setContent {
            AppleTheme {
                Surface(Modifier.fillMaxSize()) {
                    when {
                        client == null ->
                            Text(
                                "Set the Cnot Supabase project and publishable key to sign in.",
                                modifier = Modifier.padding(24.dp),
                            )
                        loading -> CircularProgressIndicator(Modifier.padding(24.dp))
                        owner == null ->
                            LoginScreen(busy, message) { email, password ->
                                lifecycleScope.launch {
                                    busy = true
                                    signingIn = true
                                    message = null
                                    try {
                                        client.auth.signInWith(Email) {
                                            this.email = email.trim()
                                            this.password = password
                                        }
                                    } catch (
                                        _: Exception,
                                    ) {
                                        signingIn = false
                                        message =
                                            "Sign-in failed. Check your email, password, and connection."
                                    } finally {
                                        busy = false
                                    }
                                }
                            }
                        locked ->
                            Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center) {
                                Text("Welcome back", style = MaterialTheme.typography.headlineMedium)
                                Text(message ?: "Unlock to open Cnot.")
                                TextButton(onClick = { unlock() }) { Text("Unlock") }
                            }
                        else -> CnotHome(app, requireNotNull(owner), ::signOut, message)
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val background = prefs.getLong("background-at", 0L)
        if (owner != null &&
            background > 0 &&
            System.currentTimeMillis() - background >= 300_000
        ) {
            locked = true
            requestedUnlock = false
        }
    }

    override fun onResume() {
        super.onResume()
        maybeUnlock()
    }

    override fun onStop() {
        prefs.edit().putLong("background-at", System.currentTimeMillis()).apply()
        super.onStop()
    }

    private fun maybeUnlock() {
        if (!loading &&
            locked &&
            !requestedUnlock &&
            lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
        ) {
            requestedUnlock = true
            unlock()
        }
    }

    private fun unlock() {
        val allowed =
            if (Build.VERSION.SDK_INT >=
                30
            ) {
                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            } else {
                BiometricManager.Authenticators.BIOMETRIC_WEAK
            }
        if (BiometricManager.from(this).canAuthenticate(allowed) == BiometricManager.BIOMETRIC_SUCCESS) {
            val prompt =
                BiometricPrompt(
                    this,
                    ContextCompat.getMainExecutor(this),
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = unlockSuccess()

                        override fun onAuthenticationError(
                            errorCode: Int,
                            errString: CharSequence,
                        ) {
                            requestedUnlock = false
                            if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) useCredential() else message = "Unlock to continue."
                        }
                    },
                )
            val builder =
                BiometricPrompt.PromptInfo
                    .Builder()
                    .setTitle("Unlock Cnot")
                    .setAllowedAuthenticators(allowed)
            if (Build.VERSION.SDK_INT < 30) builder.setNegativeButtonText("Use screen lock")
            prompt.authenticate(builder.build())
        } else {
            useCredential()
        }
    }

    private fun useCredential() {
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val intent = keyguard.createConfirmDeviceCredentialIntent("Unlock Cnot", "Confirm your phone screen lock")
        if (intent ==
            null
        ) {
            requestedUnlock = false
            message = "Set a screen lock on your phone to unlock Cnot."
        } else {
            credential.launch(intent)
        }
    }

    private fun unlockSuccess() {
        locked = false
        requestedUnlock = false
        message = null
        prefs.edit().putLong("background-at", 0L).apply()
    }

    private fun signOut() {
        val user = owner ?: return
        lifecycleScope.launch {
            busy = true
            try {
                if (app.notes.pending(user) > 0) {
                    app.notes.sync(user)
                    app.books.sync(user)
                    app.graph.sync(user)
                }
                check(app.notes.pending(user) == 0) { "Changes are waiting to sync." }
                requireNotNull(app.client).auth.signOut()
                WorkManager.getInstance(this@MainActivity).cancelUniqueWork("cnot-sync")
            } catch (_: Exception) {
                message = "Connect and sync your changes before signing out."
            } finally {
                busy = false
            }
        }
    }
}
