package com.vintagelab.camera.config

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.vintagelab.camera.BuildConfig
import com.vintagelab.camera.monetize.AdConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Remote config from the public dazzcam-config repo: GitHub raw first, jsDelivr if raw times out, errors or serves
 * something that is not a valid config, then the last valid file kept on the phone, then the in-code defaults.
 * The cached file applies at once on launch; the fresh one replaces it when it arrives. Coming back to the app after
 * [STALE_MS] fetches again, so an edit on GitHub reaches users who keep the app in the background.
 */
class RemoteConfig(context: Context, private val scope: CoroutineScope) {
    private val cacheFile = File(context.filesDir, CACHE_NAME)
    private val _app = MutableStateFlow(AppConfig())
    val app: StateFlow<AppConfig> = _app.asStateFlow()
    /** The ad and feature knobs alone (what most screens need). */
    val config: StateFlow<AdConfig> = _app.map { it.ads }.stateIn(scope, SharingStarted.Eagerly, _app.value.ads)
    private val fetching = AtomicBoolean(false)
    @Volatile private var lastFetchMs = Long.MIN_VALUE / 2

    /** Launch: apply the cached file, then fetch. */
    fun fetch() {
        if (!fetching.compareAndSet(false, true)) return
        scope.launch(Dispatchers.IO) {
            try {
                readCache()?.let { _app.value = it }
                fetchNetwork()
            } finally {
                fetching.set(false)
            }
        }
    }

    /** Back in the foreground: fetch again when the last attempt is older than [STALE_MS]. */
    fun refreshIfStale() {
        if (SystemClock.elapsedRealtime() - lastFetchMs < STALE_MS) return
        if (!fetching.compareAndSet(false, true)) return
        scope.launch(Dispatchers.IO) {
            try { fetchNetwork() } finally { fetching.set(false) }
        }
    }

    /** Primary, then backup; the first valid file wins and is cached. */
    private fun fetchNetwork() {
        lastFetchMs = SystemClock.elapsedRealtime()
        for (url in listOf(BuildConfig.CONFIG_PRIMARY_URL, BuildConfig.CONFIG_BACKUP_URL)) {
            val text = download(url) ?: continue
            val parsed = AppConfigParser.parse(text)
            if (parsed == null) { Log.w(TAG, "invalid config from $url"); continue }
            _app.value = parsed
            writeCache(text)
            return
        }
        Log.i(TAG, "no remote config reachable; using ${if (cacheFile.exists()) "cached" else "built-in"} values")
    }

    private fun readCache(): AppConfig? = runCatching { cacheFile.takeIf { it.exists() }?.readText()?.let(AppConfigParser::parse) }.getOrNull()

    /** Write-then-rename, so a crash mid-write never leaves a broken cache. */
    private fun writeCache(text: String) {
        runCatching {
            val tmp = File(cacheFile.parentFile, "$CACHE_NAME.tmp")
            tmp.writeText(text)
            if (!tmp.renameTo(cacheFile)) { cacheFile.delete(); tmp.renameTo(cacheFile) }
        }.onFailure { Log.w(TAG, "config cache write failed", it) }
    }

    private fun download(url: String): String? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = TIMEOUT_MS
            c.readTimeout = TIMEOUT_MS
            c.useCaches = false
            c.setRequestProperty("Accept", "application/json")
            if (c.responseCode != HttpURLConnection.HTTP_OK) { Log.w(TAG, "$url -> HTTP ${c.responseCode}"); return@runCatching null }
            c.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > MAX_BYTES) { Log.w(TAG, "$url: config too large"); return@runCatching null }
                }
                out.toString(Charsets.UTF_8.name())
            }
        } finally {
            c.disconnect()
        }
    }.onFailure { Log.w(TAG, "$url: ${it.message}") }.getOrNull()

    private companion object {
        const val TAG = "RemoteConfig"
        const val CACHE_NAME = "remote_config.json"
        const val TIMEOUT_MS = 5_000
        const val MAX_BYTES = 256 * 1024
        const val STALE_MS = 15 * 60_000L
    }
}
