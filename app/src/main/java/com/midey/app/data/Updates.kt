package com.midey.app.data

import android.content.Context
import android.os.SystemClock
import androidx.core.content.edit
import com.midey.app.BuildConfig
import com.midey.app.domain.isNewerVersion
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class Update(val version: String, val url: String)

data class UpdateState(
    /** Versión más nueva que la instalada, o null. */
    val available: Update? = null,
    val checking: Boolean = false,
    /** Resultado de la última búsqueda: null si aún no hubo. */
    val succeeded: Boolean? = null,
    /** Versión que el usuario dejó para después: no se vuelve a avisar al abrir. */
    val postponed: String? = null,
)

/** Busca versiones nuevas en las publicaciones de GitHub. Descargar e instalar queda en manos del usuario. */
class Updates(context: Context) {
    private val prefs = context.getSharedPreferences("actualizaciones", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(UpdateState(postponed = prefs.getString(POSTPONED, null)))
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private var lastCheck: Long? = null

    /** Al abrir la app, como mucho una vez cada pocas horas. */
    suspend fun checkIfDue() {
        val last = lastCheck
        if (last == null || SystemClock.elapsedRealtime() - last > INTERVAL_MILLIS) check()
    }

    suspend fun check() {
        if (_state.value.checking) return
        _state.update { it.copy(checking = true) }
        try {
            val latest = withContext(Dispatchers.IO) { latest() }
            lastCheck = SystemClock.elapsedRealtime()
            _state.update {
                it.copy(
                    available = latest?.takeIf { new -> isNewerVersion(new.version, BuildConfig.VERSION_NAME) },
                    succeeded = true,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _state.update { it.copy(succeeded = false) }
        } finally {
            _state.update { it.copy(checking = false) }
        }
    }

    fun postpone(version: String) {
        prefs.edit { putString(POSTPONED, version) }
        _state.update { it.copy(postponed = version) }
    }

    private fun latest(): Update? {
        val connection = URL("https://api.github.com/repos/$REPOSITORY/releases/latest").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "Midey")
            val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val assets = release.getJSONArray("assets")
            val apk = (0 until assets.length()).map { assets.getJSONObject(it).getString("browser_download_url") }
                .firstOrNull { it.startsWith("https://github.com/$REPOSITORY/") && it.endsWith(".apk") }
            return apk?.let { Update(release.getString("tag_name").removePrefix("v"), it) }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val REPOSITORY = "JhonTMich/Midey"
        const val POSTPONED = "postponed"
        const val TIMEOUT_MILLIS = 10_000
        const val INTERVAL_MILLIS = 6 * 60 * 60_000L
    }
}
