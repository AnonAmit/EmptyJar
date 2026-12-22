package com.anonamit.emptyjar.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anonamit.emptyjar.diagnostics.CrashReports
import com.anonamit.emptyjar.ui.theme.EJRadius
import com.anonamit.emptyjar.ui.theme.EJSpace
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Crash-report UI (v3.0.2): launch dialog for an unviewed report,
 * monospace viewer with wrap toggle, copy/share — all on-device, so a
 * crash can be pasted back to the developer without a laptop or any
 * third-party logging app.
 */

fun copyToClipboard(context: Context, label: String, text: String) {
    try {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
    } catch (_: Throwable) {
    }
}

fun shareText(context: Context, text: String) {
    try {
        context.startActivity(
            android.content.Intent.createChooser(CrashReports.shareIntent(text), "Share crash report")
        )
    } catch (_: Throwable) {
    }
}

/** Shown once on launch when a crash report hasn't been viewed yet. */
@Composable
fun CrashOnLaunchDialog(report: File, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var viewing by remember { mutableStateOf(false) }
    if (viewing) {
        CrashReportViewerDialog(
            title = "Crash report",
            text = remember(report) { CrashReports.read(report) },
            onDismiss = {
                CrashReports.markViewed(report)
                onDismiss()
            }
        )
        return
    }
    AlertDialog(
        onDismissRequest = {
            CrashReports.markViewed(report)
            onDismiss()
        },
        shape = RoundedCornerShape(EJRadius.lg),
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("EmptyJar crashed last time") },
        text = {
            Text(
                "Sorry about that. A crash report was saved on this phone — " +
                    "you can view, copy or share it to help fix the problem. " +
                    "Your memories are safe."
            )
        },
        confirmButton = {
            TextButton(onClick = { viewing = true }) { Text("View report") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    copyToClipboard(context, "EmptyJar crash report", CrashReports.read(report))
                    CrashReports.markViewed(report)
                    onDismiss()
                }) { Text("Copy") }
                TextButton(onClick = {
                    CrashReports.markViewed(report)
                    onDismiss()
                }) { Text("Dismiss") }
            }
        }
    )
}

/** Monospace report viewer with wrap toggle + copy/share. */
@Composable
fun CrashReportViewerDialog(title: String, text: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var wrap by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(EJRadius.lg),
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title) },
        text = {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Wrap text",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = wrap, onCheckedChange = { wrap = it })
                }
                Spacer(Modifier.height(EJSpace.xs))
                val vertical = rememberScrollState()
                val horizontal = rememberScrollState()
                SelectionContainer {
                    Text(
                        text = text,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        softWrap = wrap,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .verticalScroll(vertical)
                            .then(if (wrap) Modifier else Modifier.horizontalScroll(horizontal))
                            .padding(vertical = EJSpace.xs)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { copyToClipboard(context, title, text) }) { Text("Copy") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { shareText(context, text) }) { Text("Share") }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

/** Settings → Developer → Crash reports: list with view/copy/share/delete. */
@Composable
fun CrashReportsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var reports by remember { mutableStateOf(CrashReports.list(context)) }
    var viewing by remember { mutableStateOf<File?>(null) }
    val dateFormat = remember { SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()) }

    viewing?.let { file ->
        CrashReportViewerDialog(
            title = "Crash report",
            text = remember(file) { CrashReports.read(file) },
            onDismiss = {
                CrashReports.markViewed(file)
                viewing = null
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(EJRadius.lg),
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Crash reports") },
        text = {
            if (reports.isEmpty()) {
                Text("No crash reports. Good — nothing has crashed.")
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    reports.forEach { file ->
                        Column(modifier = Modifier.padding(vertical = EJSpace.xs)) {
                            Text(
                                dateFormat.format(Date(file.lastModified())),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                file.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row {
                                TextButton(onClick = { viewing = file }) { Text("View") }
                                TextButton(onClick = {
                                    copyToClipboard(
                                        context,
                                        "EmptyJar crash report",
                                        CrashReports.read(file)
                                    )
                                }) { Text("Copy") }
                                TextButton(onClick = {
                                    shareText(context, CrashReports.read(file))
                                }) { Text("Share") }
                                TextButton(onClick = {
                                    CrashReports.delete(file)
                                    reports = CrashReports.list(context)
                                }) { Text("Delete") }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
