package com.anonamit.emptyjar.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.components.copyToClipboard
import com.anonamit.emptyjar.ui.glass.AmbientBackground
import com.anonamit.emptyjar.ui.glass.GlassButton
import com.anonamit.emptyjar.ui.glass.GlassTopBar
import com.anonamit.emptyjar.ui.moment.LocalUiPalette
import com.anonamit.emptyjar.ui.moment.SerifHeading
import com.anonamit.emptyjar.ui.theme.EJRadius
import com.anonamit.emptyjar.ui.theme.EJSpace
import java.security.MessageDigest
import kotlinx.coroutines.delay

/**
 * Drive sync setup guide (v4.0.3): a friendly, anyone-can-do-it
 * walkthrough for the one-time Google Cloud setup Drive sign-in
 * needs. Google only lets an app sign in when the app's owner has
 * registered it (an OAuth Android client) with the app's package
 * name and signing-certificate SHA-1, so this screen explains each
 * tap in plain words, shows this exact build's package name and
 * SHA-1 with copy buttons, and remembers which steps are ticked.
 *
 * The SHA-1 is read at runtime from PackageManager signing info, so
 * release and debug builds each show the value Google expects for
 * that build — nobody has to run keytool or guess.
 */

private data class GuideStep(
    val id: String,
    val title: String,
    val body: String,
    val linkLabel: String? = null,
    val linkUrl: String? = null,
    val showCopyFields: Boolean = false
)

private val guideSteps = listOf(
    GuideStep(
        id = "open-console",
        title = "Open Google Cloud Console",
        body = "Tap the button below. Sign in with the same Google " +
            "account you want your backup in. It is free, and you " +
            "only do this once.",
        linkLabel = "Open Google Cloud Console",
        linkUrl = "https://console.cloud.google.com/"
    ),
    GuideStep(
        id = "create-project",
        title = "Create a project",
        body = "At the top, tap the project name (next to \"Google " +
            "Cloud\"), then \"New Project\". Name it EmptyJar and tap " +
            "Create. Wait a few seconds, then select the new EmptyJar " +
            "project from the same list at the top."
    ),
    GuideStep(
        id = "enable-drive-api",
        title = "Turn on the Google Drive API",
        body = "Tap the button below — it opens the Google Drive API " +
            "page for your project. Tap the blue Enable button and " +
            "wait until it says the API is enabled.",
        linkLabel = "Open Google Drive API page",
        linkUrl = "https://console.cloud.google.com/apis/library/drive.googleapis.com"
    ),
    GuideStep(
        id = "consent-screen",
        title = "Set up the consent screen",
        body = "In the left menu, open \"APIs & Services\", then " +
            "\"OAuth consent screen\". Choose External and tap Create. " +
            "Write EmptyJar as the app name, put your own email in " +
            "\"User support email\" and \"Developer contact\", then " +
            "tap Save and continue. On the next pages just keep " +
            "tapping Save and continue — nothing to change there."
    ),
    GuideStep(
        id = "test-user",
        title = "Add yourself as a test user",
        body = "Still on the OAuth consent screen page, find " +
            "\"Test users\" and tap Add users. Type your own Gmail " +
            "address and save. This step is important: without it, " +
            "Google blocks your own sign-in."
    ),
    GuideStep(
        id = "create-client",
        title = "Create the Android key",
        body = "In the left menu, open \"APIs & Services\", then " +
            "\"Credentials\". Tap Create credentials at the top, " +
            "choose \"OAuth client ID\", then choose Android as the " +
            "application type."
    ),
    GuideStep(
        id = "package-and-sha",
        title = "Paste these two values",
        body = "Google now asks for a package name and a SHA-1 " +
            "fingerprint. Copy each value below and paste it into " +
            "the matching box. Name it EmptyJar Android, then tap " +
            "Create.",
        showCopyFields = true
    ),
    GuideStep(
        id = "wait-and-connect",
        title = "Wait a little, then connect",
        body = "Google needs about 5 to 10 minutes to activate the " +
            "new key. Then come back here and tap the Connect Drive " +
            "button below. Pick the same Google account you used in " +
            "the steps above."
    )
)

/**
 * This build's signing-certificate SHA-1, colon-separated uppercase
 * exactly as Google Cloud Console expects, or null if it cannot be
 * read. Works on API 26+ (signingInfo needs API 28, older devices
 * use the deprecated signatures array).
 */
fun signingCertificateSha1(context: Context): String? {
    return try {
        val packageManager = context.packageManager
        val certBytes: ByteArray? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                val info = packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNATURES
                )
                @Suppress("DEPRECATION")
                info.signatures?.firstOrNull()?.toByteArray()
            }
        certBytes?.let { bytes ->
            MessageDigest.getInstance("SHA-1").digest(bytes)
                .joinToString(":") { byte -> "%02X".format(byte) }
        }
    } catch (_: Throwable) {
        null
    }
}

@Composable
fun DriveGuideScreen(
    viewModel: JarViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val palette = LocalUiPalette.current

    val signInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result -> viewModel.onSignInResult(result.data) }

    val authRecoveryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result -> viewModel.onAuthRecoveryResult(result.resultCode) }

    LaunchedEffect(syncState.pendingAuthIntent) {
        val intent = syncState.pendingAuthIntent ?: return@LaunchedEffect
        viewModel.consumePendingAuthIntent()
        authRecoveryLauncher.launch(intent)
    }

    val doneSteps = settings?.driveGuideSteps ?: emptySet()
    val packageName = remember { context.packageName }
    val sha1 = remember { signingCertificateSha1(context) }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackground(
            modifier = Modifier.fillMaxSize(),
            reducedMotion = settings?.reducedMotion ?: false
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = EJSpace.screen)
        ) {
            GlassTopBar(title = "Drive sync setup", onBack = onBack)
            Spacer(Modifier.height(EJSpace.sm))

            Text(
                "Back up your jar to your own Google Drive",
                style = SerifHeading.copy(fontSize = 26.sp, lineHeight = 33.sp),
                color = palette.ink
            )
            Spacer(Modifier.height(EJSpace.sm))
            Text(
                "Your moments are saved in a private folder inside " +
                    "your own Drive. Only EmptyJar can see that folder — " +
                    "not us, not anyone else. New phone? Sign in and " +
                    "your jar comes back.",
                style = MaterialTheme.typography.bodyLarge,
                color = palette.secondary
            )
            Spacer(Modifier.height(EJSpace.sm))
            Text(
                "Google asks every app owner to register the app once " +
                    "before sign-in works. It takes about 5 minutes, " +
                    "it is free, and this guide walks you through " +
                    "every tap. Tick each step as you finish it — " +
                    "EmptyJar remembers your ticks.",
                style = MaterialTheme.typography.bodyLarge,
                color = palette.secondary
            )

            Spacer(Modifier.height(EJSpace.lg))

            // Progress
            val doneCount = guideSteps.count { it.id in doneSteps }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "$doneCount of ${guideSteps.size} steps done",
                    style = SerifHeading.copy(fontSize = 16.sp),
                    color = palette.ink,
                    modifier = Modifier.weight(1f)
                )
                if (doneCount > 0) {
                    TextButton(onClick = { viewModel.resetDriveGuideSteps() }) {
                        Text("Start again", color = palette.secondary)
                    }
                }
            }
            Spacer(Modifier.height(EJSpace.xs))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.butterSoft)
            ) {
                val fraction = doneCount.toFloat() / guideSteps.size
                if (fraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.butter)
                    )
                }
            }

            Spacer(Modifier.height(EJSpace.lg))

            guideSteps.forEachIndexed { index, step ->
                GuideStepCard(
                    number = index + 1,
                    step = step,
                    done = step.id in doneSteps,
                    packageName = packageName,
                    sha1 = sha1,
                    onToggleDone = { done ->
                        viewModel.setDriveGuideStep(step.id, done)
                    }
                )
                Spacer(Modifier.height(EJSpace.md))
            }

            Spacer(Modifier.height(EJSpace.sm))

            if (syncState.isSignedIn) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(EJRadius.lg))
                        .background(palette.surface)
                        .border(1.dp, palette.hairline, RoundedCornerShape(EJRadius.lg))
                        .padding(EJSpace.md)
                ) {
                    Icon(
                        Icons.Filled.CloudDone,
                        contentDescription = null,
                        tint = palette.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(EJSpace.sm))
                    Text(
                        "Drive is connected" +
                            (syncState.signedInEmail?.let { " as $it" } ?: "") +
                            ". Your jar backs up on its own now.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.ink
                    )
                }
            } else {
                GlassButton(
                    text = "I'm done — Connect Drive",
                    onClick = { signInLauncher.launch(viewModel.signInIntent()) },
                    modifier = Modifier.fillMaxWidth()
                )
                val signInError = syncState.errorMessage
                if (signInError != null) {
                    Spacer(Modifier.height(EJSpace.sm))
                    Text(
                        signInError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(Modifier.height(EJSpace.xl))

            // Troubleshooting
            Text(
                "If sign-in does not work",
                style = SerifHeading.copy(fontSize = 20.sp),
                color = palette.ink
            )
            Spacer(Modifier.height(EJSpace.sm))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(EJRadius.lg))
                    .background(palette.surface)
                    .border(1.dp, palette.hairline, RoundedCornerShape(EJRadius.lg))
                    .padding(EJSpace.md),
                verticalArrangement = Arrangement.spacedBy(EJSpace.md)
            ) {
                TroubleItem(
                    title = "\"Error 10\" or \"developer error\"",
                    body = "The package name or SHA-1 in Google Cloud " +
                        "does not match this app. Open Credentials, " +
                        "check both values against step 7 above — " +
                        "copy and paste them again to be safe. The " +
                        "SHA-1 shown here is for this exact build of " +
                        "the app on this phone."
                )
                TroubleItem(
                    title = "\"Access blocked\" or \"app not verified\"",
                    body = "Your email is not on the test users list " +
                        "yet. Go back to step 5 and add the same Gmail " +
                        "address you are signing in with."
                )
                TroubleItem(
                    title = "You just finished the steps",
                    body = "Google can take 5 to 10 minutes to activate " +
                        "a new key. Wait a little, then tap Connect " +
                        "Drive again."
                )
                TroubleItem(
                    title = "Wrong Google account",
                    body = "Sign in with the same account you used in " +
                        "Google Cloud Console and added as a test user."
                )
                TroubleItem(
                    title = "Still stuck?",
                    body = "Your jar is safe on this phone either way. " +
                        "You can also keep a copy any time from " +
                        "Settings → Export as text or JSON."
                )
            }

            Spacer(Modifier.height(EJSpace.xxl))
        }
    }
}

@Composable
private fun GuideStepCard(
    number: Int,
    step: GuideStep,
    done: Boolean,
    packageName: String,
    sha1: String?,
    onToggleDone: (Boolean) -> Unit
) {
    val palette = LocalUiPalette.current
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(EJRadius.lg))
            .background(palette.surface)
            .border(1.dp, palette.hairline, RoundedCornerShape(EJRadius.lg))
            .padding(EJSpace.md)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Tick circle: tap to mark the step done / not done.
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (done) palette.butter else palette.butterSoft)
                    .border(
                        1.dp,
                        if (done) palette.butter else palette.hairline,
                        CircleShape
                    )
                    .clickable(role = Role.Checkbox) { onToggleDone(!done) },
                contentAlignment = Alignment.Center
            ) {
                if (done) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = "Step $number done. Tap to untick.",
                        tint = palette.ink,
                        modifier = Modifier.size(19.dp)
                    )
                } else {
                    Text(
                        number.toString(),
                        style = SerifHeading.copy(fontSize = 16.sp),
                        color = palette.ink
                    )
                }
            }
            Spacer(Modifier.width(EJSpace.sm))
            Text(
                step.title,
                style = SerifHeading.copy(fontSize = 19.sp, lineHeight = 25.sp),
                color = if (done) palette.muted else palette.ink,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(EJSpace.sm))
        Text(
            step.body,
            style = MaterialTheme.typography.bodyLarge,
            color = palette.secondary
        )

        if (step.linkLabel != null && step.linkUrl != null) {
            Spacer(Modifier.height(EJSpace.md))
            GlassButton(
                text = step.linkLabel,
                icon = Icons.AutoMirrored.Filled.OpenInNew,
                primary = false,
                onClick = {
                    try {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(step.linkUrl))
                        )
                    } catch (_: Throwable) {
                        // No browser available; the step text still
                        // names the site so it can be typed by hand.
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (step.showCopyFields) {
            Spacer(Modifier.height(EJSpace.md))
            CopyField(label = "Package name", value = packageName)
            Spacer(Modifier.height(EJSpace.sm))
            if (sha1 != null) {
                CopyField(label = "SHA-1 fingerprint", value = sha1)
            } else {
                Text(
                    "This phone could not read the app's SHA-1. " +
                        "Reinstalling the app usually fixes this.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

/** A value with a copy button and brief "Copied" feedback. */
@Composable
private fun CopyField(label: String, value: String) {
    val palette = LocalUiPalette.current
    val context = LocalContext.current
    var copied by remember(value) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2000)
            copied = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(EJRadius.md))
            .background(palette.parchment)
            .border(1.dp, palette.hairline, RoundedCornerShape(EJRadius.md))
            .padding(EJSpace.sm)
    ) {
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = palette.muted
        )
        Spacer(Modifier.height(EJSpace.xxs))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SelectionContainer(modifier = Modifier.weight(1f)) {
                Text(
                    value,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = palette.ink
                )
            }
            Spacer(Modifier.width(EJSpace.xs))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (copied) palette.butter else palette.primary)
                    .clickable(role = Role.Button) {
                        copyToClipboard(context, label, value)
                        copied = true
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(
                    if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                    contentDescription = null,
                    tint = if (copied) palette.ink else palette.onPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (copied) "Copied" else "Copy",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (copied) palette.ink else palette.onPrimary
                )
            }
        }
    }
}

@Composable
private fun TroubleItem(title: String, body: String) {
    val palette = LocalUiPalette.current
    Column {
        Text(
            title,
            style = SerifHeading.copy(fontSize = 16.sp, lineHeight = 21.sp),
            color = palette.ink
        )
        Spacer(Modifier.height(EJSpace.xxs))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondary
        )
    }
}
