package com.cibi.task

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.cibi.task.ui.*
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val client = if (BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_KEY.isNotBlank())
            createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY) { install(Auth) }
        else null
        setContent {
            var session by remember { mutableStateOf(false) }
            var loading by remember { mutableStateOf(client != null) }
            var busy by remember { mutableStateOf(false) }
            var message by remember { mutableStateOf<String?>(null) }
            var settings by remember { mutableStateOf(false) }
            LaunchedEffect(client) {
                client?.auth?.sessionStatus?.collect { status ->
                    session = status is SessionStatus.Authenticated
                    loading = status is SessionStatus.Initializing
                }
            }
            AppleTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    when {
                        client == null -> Text("Set CNOT_SUPABASE_URL and CNOT_SUPABASE_PUBLISHABLE_KEY to build Cnot.", modifier = Modifier.padding(24.dp))
                        loading -> Box(Modifier.fillMaxSize()) { CircularProgressIndicator(Modifier.padding(24.dp)) }
                        !session -> LoginScreen(busy, message) { email, password ->
                            lifecycleScope.launch {
                                busy = true
                                message = null
                                try { client.auth.signInWith(Email) { this.email = email; this.password = password } }
                                catch (e: Exception) { message = "Could not sign in. Check your details and connection." }
                                finally { busy = false }
                            }
                        }
                        else -> Column(Modifier.fillMaxSize().padding(horizontal = Apple.gutter)) {
                            Spacer(Modifier.height(28.dp))
                            LargeTitle(if (settings) "Settings" else "Cnot", if (settings) "Your space, your records." else "Your private space.")
                            if (settings) {
                                SectionHeader("Your data")
                                InsetGroup { CellRow { Text("Cnot features and data will be planned next.") } }
                                SectionHeader("Account")
                                InsetGroup { ActionCell("Sign out", { lifecycleScope.launch { try { client.auth.signOut() } catch (e: Exception) { message = "Could not sign out. Try again." } } }) }
                                message?.let { Text(it) }
                            }
                            Spacer(Modifier.height(24.dp))
                            TextButton(onClick = { settings = !settings }) { Text(if (settings) "Home" else "Settings") }
                        }
                    }
                }
            }
        }
    }
}
