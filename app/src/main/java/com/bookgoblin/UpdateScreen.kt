package com.bookgoblin

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Suppress("DEPRECATION")
private fun flags() = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
@Suppress("DEPRECATION")
private fun PackageInfo.buildNumber() = if (Build.VERSION.SDK_INT >= 28) longVersionCode else versionCode.toLong()
@Suppress("DEPRECATION")
private fun PackageInfo.signers() = (if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners else signatures).orEmpty().map { it.toCharsString() }.toSet()
@Suppress("DEPRECATION")
private fun installed(context: Context) = context.packageManager.getPackageInfo(context.packageName, flags())

internal class UpdateCheckState(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("update_preferences", Context.MODE_PRIVATE)
    var channel by mutableStateOf(preferredUpdateChannel(preferences.getString("channel", null), installed(context).versionName))
        private set

    fun selectChannel(next: UpdateChannel) {
        if (checking || next == channel) return
        preferences.edit().putString("channel", next.name).apply()
        channel = next
        available = null
        status = "Channel changed. Check for updates."
    }

    var available by mutableStateOf<PublicBuild?>(null)
        private set
    var checking by mutableStateOf(false)
        private set
    var status by mutableStateOf("Check GitHub for a newer signed release.")
        private set

    suspend fun check(context: Context) {
        if (checking) return
        checking = true
        available = null
        val selectedChannel = channel
        status = "Checking for updates…"
        try {
            val current = installed(context).buildNumber()
            available = withContext(Dispatchers.IO) { findPublicBuild(current, selectedChannel) }
            status = available?.let { "${it.name.ifBlank { "Build ${it.version}" }} · build ${it.version} is available." }
                ?: "No newer release is available on this channel."
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { status = "Couldn’t check GitHub. Check your connection and try again." }
        finally { checking = false }
    }
}

@Composable
internal fun UpdatePanelContent(updateState: UpdateCheckState) {
    val context = LocalContext.current
    val app = context.applicationContext
    val scope = rememberCoroutineScope()
    val current = remember { installed(app) }
    val available = updateState.available
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf(false) }
    fun install() {
        val file = File(app.cacheDir, "updates/BookGoblin.apk")
        if (!file.isFile) { pending = false; status = "Please download the update again."; return }
        if (!app.packageManager.canRequestPackageInstalls()) {
            status = "Allow installs from BookGoblin in Android settings, then return and tap Install update."
            runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))) }
                .onFailure { status = "Allow BookGoblin to install unknown apps in Android settings, then return here." }
            return
        }
        runCatching {
            val uri = FileProvider.getUriForFile(app, "${app.packageName}.updates", file)
            context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }.onSuccess { status = "Confirm the update in Android’s installer." }.onFailure { status = "Could not open Android’s installer." }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Spacer(Modifier.height(8.dp))
        Text("App updates", style = MaterialTheme.typography.headlineSmall)
        Text("Installed version ${current.versionName} · build ${current.buildNumber()}")
        Text("Checks public BookGoblin releases on GitHub. Your library stays on this device when a compatible update is installed.")
        Text("Update channel", style = MaterialTheme.typography.titleMedium)
        UpdateChannel.entries.forEach { channel ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                RadioButton(selected = updateState.channel == channel, enabled = !busy && !updateState.checking, onClick = {
                    pending = false; status = null
                    updateState.selectChannel(channel)
                })
                Text(if (channel == UpdateChannel.STABLE) "Stable" else "Beta (early access)")
            }
        }
        Text(if (updateState.channel == UpdateChannel.BETA) "Includes beta and stable updates. Back up your library before installing early releases." else "Only stable releases. Switching channels does not downgrade the installed app.", style = MaterialTheme.typography.bodySmall)
        Button(enabled = !busy && !updateState.checking, onClick = {
            pending = false; status = null
            scope.launch { updateState.check(app) }
        }) { Text("Check for updates") }
        available?.let { release ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("What's new", style = MaterialTheme.typography.titleLarge)
                    Text(release.name.ifBlank { "Build ${release.version}" }, color = MaterialTheme.colorScheme.primary)
                    if (release.prerelease) Text("Beta release", color = MaterialTheme.colorScheme.primary)
                    if (release.notes.isNotBlank()) MarkdownPreview(release.notes)
                    else Text("No release notes were provided.")
                }
            }
            Button(enabled = !busy && !updateState.checking, onClick = {
                busy = true; pending = false; status = "Downloading update…"
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            val dir = File(app.cacheDir, "updates").apply { mkdirs() }
                            val temp = File.createTempFile("incoming-", ".apk", dir)
                            try {
                                downloadPublicBuild(release.version, temp)
                                require(sha256(temp) == release.sha256) { "The downloaded file does not match GitHub’s release metadata." }
                                val candidate = app.packageManager.getPackageArchiveInfo(temp.path, flags()) ?: error("Invalid APK")
                                require(candidate.packageName == app.packageName && candidate.buildNumber() == release.version && candidate.buildNumber() > current.buildNumber()) { "The APK does not match the listed update." }
                                require(current.signers().isNotEmpty() && candidate.signers() == current.signers()) { "The update uses a different signing key. Your library is unchanged." }
                                val staged = File(dir, "BookGoblin.apk")
                                if (!temp.renameTo(staged)) error("Could not stage update")
                            } finally { temp.delete() }
                        }
                        pending = true; install()
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) { status = e.message?.takeIf { it.startsWith("The ") } ?: "Couldn’t download or verify the update. Try again." }
                    finally { busy = false }
                }
            }) { Text("Download & install") }
        }
        if (pending) OutlinedButton(enabled = !busy, onClick = { install() }) { Text("Install update") }
        Text(status ?: updateState.status)
        Text("Updates are installed only after you confirm them in Android. A repository update needs a published, consistently signed Android release before it appears here.", style = MaterialTheme.typography.bodySmall)
    }
}
