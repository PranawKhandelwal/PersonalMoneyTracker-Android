package com.personalmoneytracker

import android.graphics.Color
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import com.personalmoneytracker.ui.components.*
import android.os.Build
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personalmoneytracker.domain.model.ThemeMode
import com.personalmoneytracker.ui.navigation.AppNavHost
import com.personalmoneytracker.ui.theme.PersonalMoneyTrackerTheme
import com.personalmoneytracker.ui.viewmodel.LedgerViewModel

class MainActivity : FragmentActivity() {
    internal val gate by lazy { LedgerLock(this) }

    override fun onStop() {
        gate.background()
        super.onStop()
    }

    private var entryId = 0L
    private var entryCreated = 0L
    private val picker = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        val id = entryId
        val created = entryCreated
        entryId = 0
        if (id != 0L && uri != null) lifecycleScope.launch {
            val message = try {
                withContext(Dispatchers.IO) {
                    saveReceipt(applicationContext, id, created, compressReceipt(applicationContext, uri))
                }
                "Receipt saved"
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { "Could not attach this image. Try a smaller photo." }
            android.widget.Toast.makeText(this@MainActivity, message, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putLong("receiptId", entryId)
        outState.putLong("receiptCreated", entryCreated)
        super.onSaveInstanceState(outState)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        entryId = savedInstanceState?.getLong("receiptId") ?: 0L
        entryCreated = savedInstanceState?.getLong("receiptCreated") ?: 0L
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.attributes = window.attributes.apply {
                preferredRefreshRate = 120f
            }
        }
        setContent {
            val viewModel: LedgerViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val display = uiState.settings.display
            androidx.compose.runtime.SideEffect {
                com.personalmoneytracker.domain.util.MoneyUtils.display = display
            }
            val systemDark = isSystemInDarkTheme()
            val isDark = when (uiState.settings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            DisposableEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
                onDispose { }
            }

            DisposableEffect(uiState.settings.hideAmountsInRecents, gate.enabled) {
                if (uiState.settings.hideAmountsInRecents || gate.enabled) {
                    window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                }
                onDispose { }
            }

            PersonalMoneyTrackerTheme(
                display = display,
                themeMode = uiState.settings.themeMode,
                glassIntensity = uiState.settings.glassIntensity,
                reducedTransparency = uiState.settings.reducedTransparency,
                highContrast = uiState.settings.highContrast
            ) {
                CompositionLocalProvider(LocalLedgerLock provides gate, LocalReceiptAction provides { tx ->
                    entryId = tx.id
                    entryCreated = tx.createdAt
                    picker.launch("image/*")
                }) {
                    if (gate.locked) LockedScreen(gate) else AppNavHost(viewModel = viewModel)
                }
            }
        }
    }
}
