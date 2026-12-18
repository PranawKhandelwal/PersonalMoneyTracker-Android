package com.personalmoneytracker

import android.app.*
import android.app.job.*
import android.content.*
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.room.withTransaction
import com.personalmoneytracker.data.local.AppDatabase
import com.personalmoneytracker.data.repository.toDomain
import com.personalmoneytracker.domain.settlement.Obligations
import kotlinx.coroutines.*
import java.time.LocalDateTime

private const val JOB = 4210
private const val CHANNEL = "ledger_reminders"
private fun Context.options() = getSharedPreferences("ledger_alerts", Context.MODE_PRIVATE)

internal fun scheduleReminders(context: Context, enabled: Boolean): Boolean {
    val scheduler = context.getSystemService(JobScheduler::class.java)
    if (!enabled) {
        scheduler.cancel(JOB)
        context.getSystemService(NotificationManager::class.java).cancel(JOB)
        return true
    }
    val info = JobInfo.Builder(JOB, ComponentName(context, ReminderJob::class.java))
        .setPeriodic(60 * 60 * 1000L).setPersisted(true).build()
    return scheduler.schedule(info) == JobScheduler.RESULT_SUCCESS
}

class ReminderJob : JobService() {
    private var work: Job? = null
    override fun onStartJob(params: JobParameters): Boolean {
        work = CoroutineScope(Dispatchers.Main).launch {
            var retry = false
            try { withContext(Dispatchers.IO) { deliver() } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { retry = true }
            finally { if (isActive) jobFinished(params, retry) }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return false
    }

    private suspend fun deliver() {
        val prefs = options()
        val now = LocalDateTime.now()
        val day = now.toLocalDate().toString()
        if (now.hour < prefs.getInt("hour", 9) || day == prefs.getString("sent", null)) return
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return
        val db = AppDatabase.getInstance(this)
        val counts = db.withTransaction {
            val self = db.personDao().getSelf() ?: return@withTransaction null
            Obligations.alerts(self.id, db.transactionDao().getAll().map { it.toDomain() }, db.recurringTemplateDao().getAll().map { it.toDomain() },
                db.plans().all(), System.currentTimeMillis(), prefs.getInt("lead", 1))
        } ?: return
        val parts = listOf("Payments" to counts.payments, "Schedules" to counts.schedules, "Budget alerts" to counts.budgets)
            .filter { it.second > 0 && prefs.getBoolean(it.first, false) }
        if (parts.isEmpty()) return
        currentCoroutineContext().ensureActive()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Ledger reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(this, JOB, Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        val body = if (getSharedPreferences("ledger_lock", 0).contains("check")) "Open Ledger to review your reminders."
            else parts.joinToString("  ·  ") { it.first + " (" + it.second + ")" }
        manager.notify(JOB, Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Ledger reminders")
            .setContentText(body).setVisibility(Notification.VISIBILITY_PRIVATE)
            .setAutoCancel(true).setContentIntent(open).build())
        prefs.edit().putString("sent", day).apply()
    }
}

@Composable
fun ReminderControls() {
    val context = LocalContext.current
    val prefs = remember { context.options() }
    val labels = listOf("Payments", "Schedules", "Budget alerts")
    var enabled by remember { mutableStateOf(labels.filter { prefs.getBoolean(it, false) }.toSet()) }
    var lead by remember { mutableIntStateOf(prefs.getInt("lead", 1)) }
    var hour by remember { mutableIntStateOf(prefs.getInt("hour", 9)) }
    var error by remember { mutableStateOf<String?>(null) }
    var requested by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    fun update(next: Set<String>) {
        if (!scheduleReminders(context, next.isNotEmpty())) {
            error = "Android could not schedule reminders."
            return
        }
        prefs.edit().apply { labels.forEach { putBoolean(it, it in next) } }.apply()
        enabled = next
        error = null
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok && requested in labels) update(enabled + requested)
        else error = "Allow notifications in Android settings to receive reminders."
    }
    Text("Notifications", style = MaterialTheme.typography.titleMedium)
    Text("One daily summary for unpaid balances, recurring entries and budgets at 80% or more. Android may delay delivery.", style = MaterialTheme.typography.bodySmall)
    labels.forEach { label ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f))
            Switch(label in enabled, { on ->
                when {
                    !on -> update(enabled - label)
                    NotificationManagerCompat.from(context).areNotificationsEnabled() -> update(enabled + label)
                    Build.VERSION.SDK_INT >= 33 -> {
                        requested = label
                        permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    }
                    else -> error = "Allow notifications in Android settings."
                }
            })
        }
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    if (enabled.isNotEmpty()) {
        Text("Include payments and schedules due within")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0,1,3,7).forEach { n ->
                FilterChip(lead == n, { lead = n; prefs.edit().putInt("lead", n).apply() },
                    label = { Text(if (n == 0) "Today" else if (n == 1) "1 day" else n.toString() + " days") })
            }
        }
        Text("Send after")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(7,9,12,16,19).forEach { n ->
                FilterChip(hour == n, { hour = n; prefs.edit().putInt("hour", n).apply() },
                    label = { Text(n.toString() + ":00") })
            }
        }
    }
    HorizontalDivider()
}
