package de.quadled.nowbar.livesync.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.quadled.nowbar.livesync.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class Update(val versionCode: Int, val name: String, val notes: String, val apkUrl: String)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val update: Update) : UpdateState
    data class Downloading(val progress: Float) : UpdateState
    data object Installing : UpdateState
    data class Failed(val message: String) : UpdateState
}

/** Holt neue Versionen aus den GitHub-Releases und installiert sie ueber die alte. */
object Updater {
    private const val TAG = "Updater"
    private const val LATEST = "https://api.github.com/repos/quadled/livesync/releases/latest"
    private const val MIN_INTERVAL_MS = 5 * 60 * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var lastCheck = 0L

    var state: UpdateState by mutableStateOf(UpdateState.Idle)
        private set

    private val busy: Boolean
        get() = state is UpdateState.Checking || state is UpdateState.Downloading ||
            state is UpdateState.Installing

    /** manual = false: still im Hintergrund, Fehler werden nicht angezeigt. */
    fun check(manual: Boolean) {
        if (busy) return
        val now = System.currentTimeMillis()
        if (!manual && (state !is UpdateState.Idle || now - lastCheck < MIN_INTERVAL_MS)) return
        lastCheck = now
        state = UpdateState.Checking
        scope.launch {
            state = try {
                val update = withContext(Dispatchers.IO) { fetchLatest() }
                when {
                    update != null && update.versionCode > BuildConfig.VERSION_CODE ->
                        UpdateState.Available(update)
                    manual -> UpdateState.UpToDate
                    else -> UpdateState.Idle
                }
            } catch (e: Exception) {
                Log.w(TAG, "Update-Suche fehlgeschlagen", e)
                if (manual) UpdateState.Failed("Keine Verbindung zu GitHub") else UpdateState.Idle
            }
        }
    }

    fun install(ctx: Context, update: Update) {
        if (busy) return
        val app = ctx.applicationContext
        state = UpdateState.Downloading(0f)
        scope.launch {
            try {
                val apk = withContext(Dispatchers.IO) { download(app, update) }
                state = UpdateState.Installing
                withContext(Dispatchers.IO) { commit(app, apk) }
            } catch (e: Exception) {
                Log.e(TAG, "Update fehlgeschlagen", e)
                state = UpdateState.Failed("Update fehlgeschlagen: ${e.message}")
            }
        }
    }

    fun onInstallFailed(message: String) {
        state = UpdateState.Failed(message)
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "LiveSync")
        }

    private fun fetchLatest(): Update? {
        val con = open(LATEST)
        try {
            if (con.responseCode == 404) return null // noch kein Release
            if (con.responseCode != 200) throw IOException("HTTP ${con.responseCode}")
            val json = JSONObject(con.inputStream.bufferedReader().use { it.readText() })
            val code = json.getString("tag_name").removePrefix("build-").toIntOrNull() ?: return null
            val assets = json.getJSONArray("assets")
            val url = (0 until assets.length()).map { assets.getJSONObject(it) }
                .firstOrNull { it.getString("name") == BuildConfig.UPDATE_ASSET }
                ?.getString("browser_download_url") ?: return null
            return Update(code, json.optString("name"), json.optString("body").trim(), url)
        } finally {
            con.disconnect()
        }
    }

    private suspend fun download(ctx: Context, update: Update): File {
        val target = File(ctx.cacheDir, "update.apk")
        val con = open(update.apkUrl)
        try {
            if (con.responseCode != 200) throw IOException("HTTP ${con.responseCode}")
            val total = con.contentLengthLong
            var done = 0L
            var shown = 0
            con.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        val percent = if (total > 0) (done * 100 / total).toInt() else 0
                        if (percent != shown) {
                            shown = percent
                            withContext(Dispatchers.Main) {
                                state = UpdateState.Downloading(percent / 100f)
                            }
                        }
                    }
                }
            }
            if (total > 0 && done != total) throw IOException("Download unvollständig")
            return target
        } finally {
            con.disconnect()
        }
    }

    private fun commit(ctx: Context, apk: File) {
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(ctx.packageName)
        // Ab dem zweiten Update darf Android ohne Nachfrage installieren
        params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("livesync", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            // MUTABLE: das System traegt Status und Bestaetigungs-Intent ein
            val status = PendingIntent.getBroadcast(
                ctx, id, Intent(ctx, InstallReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            session.commit(status.intentSender)
        }
    }
}
