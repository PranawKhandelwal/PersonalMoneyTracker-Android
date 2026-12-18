package com.personalmoneytracker.ui.components

import android.graphics.*
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.room.withTransaction
import com.personalmoneytracker.data.local.*
import com.personalmoneytracker.domain.model.LedgerTransaction
import java.io.ByteArrayOutputStream
import java.util.Base64
import kotlinx.coroutines.*

val LocalReceiptAction = staticCompositionLocalOf<(LedgerTransaction) -> Unit> { error("Missing receipt picker") }

internal fun compressReceipt(context: Context, uri: Uri): String {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true; inSampleSize = 1 }
    fun read() = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    read()
    require(options.outWidth > 0 && options.outHeight > 0)
    while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > 1800) options.inSampleSize *= 2
    options.inJustDecodeBounds = false
    val bitmap = requireNotNull(read())
    try {
        val output = ByteArrayOutputStream()
        for (quality in listOf(88, 74, 58, 42)) {
            output.reset()
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output))
            if (output.size() <= 525000) return Base64.getEncoder().encodeToString(output.toByteArray())
        }
        error("Image too large")
    } finally { bitmap.recycle() }
}

internal suspend fun saveReceipt(context: Context, id: Long, created: Long, receipt: String?) {
    val db = AppDatabase.getInstance(context)
    db.withTransaction {
        val row = requireNotNull(db.transactionDao().getById(id))
        require(row.createdAt == created && row.voidedAt == null)
        val previous = db.details().find(id)
        db.details().save(EntryDetails(id, previous?.title, receipt))
    }
}

@Composable
fun ReceiptPanel(tx: LedgerTransaction) {
    val pick = LocalReceiptAction.current
    val context = LocalContext.current
    val db = remember { AppDatabase.getInstance(context) }
    val details by remember(tx.id) { db.details().observe(tx.id) }.collectAsState(null)
    val data = details?.receipt
    var expanded by remember { mutableStateOf(false) }
    var remove by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf(false) }
    if (data != null) {
        val image by produceState<Bitmap?>(null, data) {
            value = withContext(Dispatchers.Default) {
                runCatching {
                    val bytes = Base64.getDecoder().decode(data)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
                    require(bounds.outWidth in 1..1801 && bounds.outHeight in 1..1801)
                    BitmapFactory.decodeByteArray(bytes,0,bytes.size)
                }.getOrNull()
            }
        }
        image?.let { bitmap ->
            Image(bitmap.asImageBitmap(), "View receipt", Modifier.fillMaxWidth().height(150.dp).clickable { expanded = true })
            if (expanded) Dialog(onDismissRequest = { expanded = false }) {
                Image(bitmap.asImageBitmap(), "Receipt", Modifier.fillMaxSize().clickable { expanded = false })
            }
        }
    }
    Row {
        TextButton(onClick = { pick(tx) }) { Text(if (data == null) "Attach receipt" else "Replace receipt") }
        if (data != null) TextButton(onClick = { remove = true }) { Text("Remove") }
    }
    if (error) Text("Could not remove receipt.")
    if (remove) AlertDialog(onDismissRequest = { remove = false }, title = { Text("Remove receipt?") },
        text = { Text("The transaction will stay in your ledger.") },
        confirmButton = { TextButton(onClick = {
            remove = false
            scope.launch { error = runCatching { saveReceipt(context, tx.id, tx.createdAt, null) }.isFailure }
        }) { Text("Remove") } },
        dismissButton = { TextButton(onClick = { remove = false }) { Text("Cancel") } })
}
