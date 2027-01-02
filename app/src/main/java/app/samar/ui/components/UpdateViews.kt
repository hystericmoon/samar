package app.samar.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.samar.ui.icons.SamarIcons
import app.samar.ui.theme.Samar
import app.samar.update.UpdatePreference
import app.samar.update.UpdateStatus
import app.samar.update.Updater
import kotlin.math.roundToInt

private fun UpdateStatus.message(): String? = when (this) {
    UpdateStatus.Idle -> null
    UpdateStatus.Checking -> "Checking for updates…"
    UpdateStatus.UpToDate -> "You have the latest version."
    is UpdateStatus.Available -> "samar ${release.version} is ready."
    is UpdateStatus.Downloading ->
        "Downloading samar ${release.version}" + (progress?.let { " · ${(it * 100).roundToInt()}%" } ?: "…")
    is UpdateStatus.Failed -> message
}

/** Home Butter Check banner shown only when a newer samar release is available. */
@Composable
fun UpdateBanner(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val status = Updater.status
    val release = when (status) {
        is UpdateStatus.Available -> status.release
        is UpdateStatus.Downloading -> status.release
        is UpdateStatus.Failed -> status.release
        else -> null
    } ?: return

    HahoCheckBanner(
        text = status.message() ?: "Update available.",
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        action = if (status !is UpdateStatus.Downloading) {
            {
                val reinstall = (status as? UpdateStatus.Failed)?.reinstall == true
                HahoButton(
                    text = when {
                        reinstall -> "Open GitHub"
                        status is UpdateStatus.Failed -> "Retry"
                        else -> "Update"
                    },
                    onClick = {
                        if (reinstall) Updater.openPage(context, release) else Updater.downloadAndInstall(context, release)
                    },
                    height = 36.dp,
                )
            }
        } else null,
    )
}

/** Settings screen Updates card content. */
@Composable
fun UpdateSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { UpdatePreference(context) }
    var auto by remember { mutableStateOf(prefs.autoCheck) }
    val testBuild = remember { Updater.isTestBuild(context) }
    val status = Updater.status
    val c = Samar.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Updates", style = Samar.type.title3, color = c.ink, modifier = Modifier.weight(1f))
            if (!testBuild) HahoStatusBadge(
                when (status) {
                    is UpdateStatus.Available -> "Update"
                    is UpdateStatus.Failed -> "Check"
                    else -> "Healthy"
                },
            )
        }
        Text("samar v${remember { Updater.currentVersion(context) }}", style = Samar.type.mono, color = c.inkMuted)
        if (testBuild) {
            Text("This is a test build, so it doesn't check for updates.", style = Samar.type.caption, color = c.inkMuted)
            return@Column
        }
        HahoSettingRow(
            title = "Check automatically",
            description = "Once a day from GitHub. Nothing else is sent.",
            checked = auto,
            onChange = { auto = it; prefs.autoCheck = it },
        )
        val release = (status as? UpdateStatus.Available)?.release ?: (status as? UpdateStatus.Failed)?.release
        if (release != null) {
            val reinstall = (status as? UpdateStatus.Failed)?.reinstall == true
            HahoButton(
                text = if (reinstall) "Get ${release.version} on GitHub" else "Update to ${release.version}",
                onClick = {
                    if (reinstall) Updater.openPage(context, release) else Updater.downloadAndInstall(context, release)
                },
                modifier = Modifier.fillMaxWidth(),
                height = 46.dp,
            )
        } else {
            HahoButton(
                text = "Check now",
                onClick = { Updater.check(context) },
                kind = HahoButtonKind.Outline,
                icon = SamarIcons.Refresh,
                modifier = Modifier.fillMaxWidth(),
                height = 46.dp,
            )
        }
        status.message()?.let {
            Spacer(Modifier.height(2.dp))
            Text(
                it,
                style = Samar.type.caption,
                color = c.inkMuted,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}
