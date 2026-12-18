package com.personalmoneytracker

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.*
import kotlinx.coroutines.*

val LocalLedgerLock = staticCompositionLocalOf<LedgerLock> { error("Missing lock") }

class LedgerLock(private val host: FragmentActivity) {
    private val store = host.getSharedPreferences("ledger_lock", Context.MODE_PRIVATE)
    var enabled by mutableStateOf(store.contains("check"))
        private set
    var locked by mutableStateOf(enabled)
        private set
    var biometric by mutableStateOf(store.getBoolean("bio", false))
        private set
    private var generation = 0
    private var prompt: BiometricPrompt? = null
    val supported get() = BiometricManager.from(host).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    fun background() {
        generation++
        prompt?.cancelAuthentication()
        prompt = null
        locked = enabled
    }

    fun useBiometric(value: Boolean) {
        if (!enabled || locked) return
        biometric = value
        store.edit().putBoolean("bio", value).apply()
    }

    fun authenticate(failure: (String) -> Unit) {
        if (!locked || !biometric || !supported) return
        val request = generation
        prompt = BiometricPrompt(host, ContextCompat.getMainExecutor(host), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                if (generation == request && biometric) {
                    store.edit().remove("failures").remove("until").apply()
                    locked = false
                }
            }
            override fun onAuthenticationError(code: Int, message: CharSequence) {
                if (request == generation) failure(message.toString())
            }
        }).also { it.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle("Unlock Ledger")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setNegativeButtonText("Use PIN").build()) }
    }

    private fun checkBytes(pin: String, setup: Boolean): ByteArray {
        val alias = "ledger.pin.v1"
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val key = ks.getKey(alias, null) ?: run {
            check(setup)
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore").apply {
                init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN).build())
            }.generateKey()
        }
        return Mac.getInstance("HmacSHA256").apply { init(key) }.doFinal(pin.toByteArray())
    }

    private var busy = false
    suspend fun submit(pin: String, disable: Boolean): String? {
        if (busy) return "Please wait"
        if (pin.length != 6 || pin.any { it !in '0'..'9' }) return "Enter six digits"
        val wait = store.getLong("until", 0) - System.currentTimeMillis()
        if (wait > 0) return "Try again in " + (wait / 1000 + 1) + " seconds"
        val request = generation
        busy = true
        try {
            val expected = store.getString("check", null)
            val actual = withContext(Dispatchers.IO) { checkBytes(pin, expected == null) }
            if (request != generation) return "Try again"
            if (expected != null && !MessageDigest.isEqual(actual, Base64.decode(expected, Base64.NO_WRAP))) {
                val count = store.getInt("failures", 0) + 1
                store.edit().putInt("failures", count).putLong("until",
                    if (count >= 5) System.currentTimeMillis() + 30000L * (count - 4).coerceAtMost(20) else 0L).apply()
                return if (count >= 5) "Too many attempts. Try again later." else "Incorrect PIN"
            }
            if (disable && locked) return "Unlock Ledger first"
            val edit = store.edit().remove("failures").remove("until")
            if (disable) edit.clear()
            else if (expected == null) edit.putString("check", Base64.encodeToString(actual, Base64.NO_WRAP))
            edit.apply()
            enabled = !disable
            if (disable) biometric = false
            locked = false
            return null
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { return "Android Keystore unavailable. Please try again." }
        finally { busy = false }
    }
}

@Composable
private fun PinPanel(lock: LedgerLock, setup: Boolean, disable: Boolean, done: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(when { setup -> "Create a six-digit PIN"; disable -> "Turn off app lock"; else -> "Unlock Ledger" },
            style = MaterialTheme.typography.headlineSmall)
        if (setup) Text("Ledger locks when you leave. Keep your PIN safe. It cannot be recovered from a backup.")
        OutlinedTextField(pin, { pin = it.filter { c -> c in '0'..'9' }.take(6); error = null },
            label = { Text("PIN") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
        if (setup) OutlinedTextField(repeat, { repeat = it.filter { c -> c in '0'..'9' }.take(6); error = null },
            label = { Text("Confirm PIN") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = {
            if (setup && pin != repeat) error = "PINs do not match"
            else {
                pending = true
                scope.launch {
                    error = lock.submit(pin, disable)
                    pending = false
                    pin = ""
                    repeat = ""
                    if (error == null) done()
                }
            }
        }, enabled = !pending && pin.length == 6 && (!setup || repeat.length == 6)) {
            Text(if (pending) "Checking…" else if (setup) "Enable lock" else if (disable) "Disable lock" else "Unlock")
        }
        if (lock.locked && lock.biometric && lock.supported) TextButton(onClick = { lock.authenticate { error = it } }) { Text("Use biometrics") }
    }
}

@Composable
fun LockControls() {
    val lock = LocalLedgerLock.current
    var dialog by remember { mutableStateOf(false) }
    TextButton(onClick = { dialog = true }) { Text(if (lock.enabled) "Disable PIN lock" else "Set up PIN lock") }
    if (lock.enabled) {
        Text("Locks automatically when Ledger goes into the background.")
        if (lock.supported) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Biometric unlock", Modifier.weight(1f))
            Switch(lock.biometric, lock::useBiometric)
        }
        TextButton(onClick = lock::background) { Text("Lock now") }
    }
    if (dialog) AlertDialog(onDismissRequest = { dialog = false },
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        text = { PinPanel(lock, !lock.enabled, lock.enabled) { dialog = false } },
        confirmButton = { TextButton(onClick = { dialog = false }) { Text("Cancel") } })
}

@Composable
fun LockedScreen(lock: LedgerLock) {
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding().imePadding().padding(24.dp), contentAlignment = Alignment.Center) {
            PinPanel(lock, false, false) {}
        }
    }
}
