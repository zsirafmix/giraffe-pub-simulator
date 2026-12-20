package hu.giraffeland.pubsimulator

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.GeolocationPermissions
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Metadata
import androidx.media3.extractor.metadata.icy.IcyInfo
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.concurrent.thread

/**
 * GIRAFFE PUB SIMULATOR natív héj.
 * A szimulációs motor assets-ből fut (nem távoli oldal), a rádiót
 * natív Media3/ExoPlayer játssza, JS híddal.
 */
class MainActivity : Activity() {
    private lateinit var web: WebView
    private var player: ExoPlayer? = null
    private var radioUrl: String = ""
    private var radioName: String = ""
    private var retryCount = 0

    // Frissítés állapota: telepítés indult / engedélyre várunk / letöltött fájl
    private var updateInstallLaunched = false
    private var updateAwaitingPermission = false
    private var downloadedApk: File? = null
    // Geolocation engedélykérés állapota (valós időjárás, csak kérésre)
    private var geoOrigin: String? = null
    private var geoCallback: GeolocationPermissions.Callback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Takarítás induláskor: korábbi letöltött frissítő APK nem maradhat.
        UpdateCleanupReceiver.deleteDownloadedApks(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        immersive()
        web = WebView(this)
        web.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = true
            cacheMode = WebSettings.LOAD_DEFAULT
            setGeolocationEnabled(true)
            useWideViewPort = true
            loadWithOverviewMode = true
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onGeolocationPermissionsShowPrompt(
                origin: String?, callback: GeolocationPermissions.Callback?
            ) {
                // Csak a felhasználó kifejezett kérésére (JS geolocation hívás).
                if (checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    callback?.invoke(origin, true, false)
                } else {
                    geoOrigin = origin; geoCallback = callback
                    requestPermissions(
                        arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION), 4711)
                }
            }
        }
        web.webViewClient = WebViewClient()
        web.addJavascriptInterface(RadioBridge(), "AndroidRadio")
        web.addJavascriptInterface(UpdateBridge(), "AndroidUpdate")
        setContentView(web)
        web.loadUrl("file:///android_asset/web/index.html")
    }

    private fun immersive() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 4711) {
            val granted = grantResults.isNotEmpty() &&
                grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED
            geoCallback?.invoke(geoOrigin, granted, false)
            geoOrigin = null; geoCallback = null
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }

    override fun onResume() {
        super.onResume()
        // Visszatérés a telepítési engedély beállításaiból
        if (updateAwaitingPermission) {
            updateAwaitingPermission = false
            val apk = downloadedApk
            if (apk != null && apk.exists() && canInstallPackages()) {
                launchInstaller(apk)
            } else {
                // Engedély továbbra sincs: a letöltött fájl törlődik.
                cleanupDownloadedApk("Telepítési engedély nélkül a frissítés nem telepíthető. A letöltött fájlt töröltem.")
            }
            return
        }
        // Visszatérés a telepítőből (kész vagy megszakítva): fájl törlése.
        // Sikeres telepítéskor az új verzió induláskor és a
        // MY_PACKAGE_REPLACED vevő is takarít.
        if (UpdateLogic.shouldDeleteDownload(updateInstallLaunched, updateAwaitingPermission, false)) {
            updateInstallLaunched = false
            cleanupDownloadedApk(null)
        }
    }

    private fun canInstallPackages(): Boolean =
        Build.VERSION.SDK_INT < 26 || packageManager.canRequestPackageInstalls()

    private fun cleanupDownloadedApk(message: String?) {
        val deleted = UpdateCleanupReceiver.deleteDownloadedApks(this)
        downloadedApk = null
        if (message != null) toastJs(message)
        else if (deleted > 0) toastJs("A letöltött frissítő fájlt töröltem.")
    }

    private fun launchInstaller(apk: File) {
        val uri = androidx.core.content.FileProvider.getUriForFile(
            this, "hu.giraffeland.pubsimulator.fileprovider", apk
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        updateInstallLaunched = true
        startActivity(intent)
    }

    private fun toastJs(msg: String) {
        val safe = msg.replace("\\", "\\\\").replace("'", "\\'")
        runOnUiThread {
            web.evaluateJavascript("window.toast ? toast('$safe',5) : alert('$safe')", null)
        }
    }

    private fun updateResultJs(status: String, message: String) {
        val obj = JSONObject().put("status", status).put("message", message).toString()
            .replace("\\", "\\\\").replace("'", "\\'")
        runOnUiThread {
            web.evaluateJavascript("window.onNativeUpdateResult && window.onNativeUpdateResult('$obj')", null)
        }
    }

    /** Távirányító: a webes motor kezeli a gombokat, natív oldalon csak továbbítunk. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val handled = setOf(
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE
        )
        if (event.keyCode in handled) {
            val jsKey = when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> "ArrowLeft"
                KeyEvent.KEYCODE_DPAD_RIGHT -> "ArrowRight"
                KeyEvent.KEYCODE_DPAD_UP -> "ArrowUp"
                KeyEvent.KEYCODE_DPAD_DOWN -> "ArrowDown"
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> "Enter"
                KeyEvent.KEYCODE_BACK -> "Escape"
                KeyEvent.KEYCODE_MENU -> "ContextMenu"
                else -> "MediaPlayPause"
            }
            val type = if (event.action == KeyEvent.ACTION_DOWN) "keydown" else "keyup"
            // document-re küldjük buborékolással, mert a motor document keydown-t figyel;
            // window-ra küldve (bubbles nélkül) az esemény sosem érte el a handlert.
            web.evaluateJavascript(
                "document.dispatchEvent(new KeyboardEvent('$type',{key:'$jsKey',repeat:${event.repeatCount > 0},bubbles:true,cancelable:true}))",
                null
            )
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun ensurePlayer(): ExoPlayer {
        if (player == null) {
            player = ExoPlayer.Builder(this).build().apply {
                addListener(object : Player.Listener {
                    override fun onMediaMetadataChanged(metadata: MediaMetadata) {
                        val title = listOfNotNull(metadata.artist, metadata.title)
                            .joinToString(" – ").ifBlank { metadata.title?.toString() ?: "" }
                        if (title.isNotBlank()) jsMeta(title)
                    }
                    override fun onMetadata(metadata: Metadata) {
                        // ICY StreamTitle közvetlenül az adásból
                        for (i in 0 until metadata.length()) {
                            val entry = metadata.get(i)
                            if (entry is IcyInfo) {
                                val t = entry.title?.trim().orEmpty()
                                if (t.isNotBlank()) jsMeta(t)
                            }
                        }
                    }
                    override fun onPlayerError(error: PlaybackException) {
                        if (retryCount < 5 && radioUrl.isNotBlank()) {
                            retryCount++
                            web.postDelayed({ playRadio(radioUrl, radioName) }, 2000L * retryCount)
                        } else {
                            jsState(false)
                        }
                    }
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        // Csak a tényleges indulást jelezzük; a pufferelés alatti false
                        // nem kapcsolhatja ki a UI-t. Végleges hibánál onPlayerError jelez.
                        if (isPlaying) { retryCount = 0; jsState(true) }
                    }
                })
            }
        }
        return player!!
    }

    private fun jsMeta(title: String) {
        val safe = title.replace("\\", "\\\\").replace("'", "\\'")
        runOnUiThread { web.evaluateJavascript("window.onNativeRadioMetadata && window.onNativeRadioMetadata('$safe')", null) }
    }

    private fun jsState(playing: Boolean) {
        runOnUiThread { web.evaluateJavascript("window.onNativeRadioState && window.onNativeRadioState($playing)", null) }
    }

    private fun playRadio(url: String, name: String) {
        radioUrl = url; radioName = name
        val p = ensurePlayer()
        p.setMediaItem(MediaItem.fromUri(url))
        p.prepare(); p.play()
        // Háttérlejátszás foreground service-szel
        val intent = Intent(this, RadioService::class.java).putExtra("name", name)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
    }

    inner class RadioBridge {
        @JavascriptInterface fun play(url: String, name: String) { retryCount = 0; runOnUiThread { playRadio(url, name) } }
        @JavascriptInterface fun pause() { runOnUiThread { player?.pause() } }
        @JavascriptInterface fun resume() { runOnUiThread { player?.play() } }
        @JavascriptInterface fun stop() { runOnUiThread { player?.stop(); stopService(Intent(this@MainActivity, RadioService::class.java)) } }
        @JavascriptInterface fun setVolume(v: Float) { runOnUiThread { player?.volume = v.coerceIn(0f, 1f) } }
        @JavascriptInterface fun getState(): String =
            JSONObject().put("playing", player?.isPlaying ?: false).put("name", radioName).put("url", radioUrl).toString()
    }

    /**
     * Drive-alapú frissítés: version.json ellenőrzés (Drive, tartalék GitHub Pages),
     * letöltés SHA-256 ellenőrzéssel, telepítés jóváhagyással, letöltött fájl törlése.
     * A Drive version.json azonosítója: UpdateConfig.DRIVE_VERSION_JSON_FILE_ID
     * (UpdateLogic.kt), vagy futásidőben a Beállításokból.
     */
    inner class UpdateBridge {
        /** Régi hívási forma kompatibilitása. */
        @JavascriptInterface fun check(url: String) = check(false, url, "")

        @JavascriptInterface fun check(manual: Boolean, customUrl: String, driveFileId: String) {
            thread {
                val (sourceUrl, sourceName) = UpdateLogic.resolveSource(driveFileId, customUrl)
                try {
                    val text = fetchText(sourceUrl)
                    val info = UpdateLogic.parseVersionJson(text)
                        ?: throw IllegalStateException("hibás version.json tartalom")
                    val pkg = packageManager.getPackageInfo(packageName, 0)
                    val currentVersion = pkg.versionName ?: ""
                    val currentCode = if (Build.VERSION.SDK_INT >= 28)
                        pkg.longVersionCode.toInt() else @Suppress("DEPRECATION") pkg.versionCode
                    if (!UpdateLogic.isNewer(currentCode, currentVersion, info)) {
                        val msg = "Naprakész vagy: $currentVersion verzió (forrás: $sourceName)."
                        updateResultJs("uptodate", msg)
                        if (manual) toastJs("✅ $msg")
                        return@thread
                    }
                    val sizeMb = if (info.apkSize > 0)
                        String.format("%.1f MB", info.apkSize / 1048576.0) else "ismeretlen méret"
                    updateResultJs("available",
                        "Új verzió elérhető: ${info.version} (jelenlegi: $currentVersion, forrás: $sourceName).")
                    runOnUiThread {
                        android.app.AlertDialog.Builder(this@MainActivity)
                            .setTitle("🆕 Új verzió: ${info.version}")
                            .setMessage(
                                "Jelenlegi verzió: $currentVersion\n" +
                                "Új verzió: ${info.version}\n" +
                                "Forrás: $sourceName\n" +
                                "APK mérete: $sizeMb\n\n" +
                                info.changelog.ifBlank { "Nincs változásleírás." } +
                                "\n\nLetöltés után SHA-256 ellenőrzés történik, " +
                                "telepítés után a letöltött fájl törlődik. A mentéseid megmaradnak."
                            )
                            .setPositiveButton("Letöltés és telepítés") { _, _ -> downloadAndInstall(info) }
                            .setNegativeButton("Később", null)
                            .show()
                    }
                } catch (e: Exception) {
                    val msg = "A frissítés nem ellenőrizhető ($sourceName): ${friendlyError(e)}"
                    updateResultJs("error", msg)
                    if (manual) toastJs("⚠ $msg")
                }
            }
        }

        private fun friendlyError(e: Exception): String = when (e) {
            is java.net.UnknownHostException -> "nincs internetkapcsolat"
            is java.net.SocketTimeoutException -> "időtúllépés, próbáld újra később"
            else -> e.message ?: e.javaClass.simpleName
        }

        /** Szöveg letöltése átirányítás-követéssel; Drive HTML-válasz = hiba. */
        private fun fetchText(url: String): String {
            val conn = openFollowingRedirects(url)
            val type = conn.contentType ?: ""
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            if (type.contains("text/html") || body.trimStart().startsWith("<")) {
                throw IllegalStateException(
                    "a Drive nem a fájlt adta vissza (megosztás vagy azonosító hibás lehet)")
            }
            return body
        }

        private fun openFollowingRedirects(url: String): HttpURLConnection {
            var current = url
            repeat(6) {
                val conn = URL(current).openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 15000
                conn.readTimeout = 30000
                conn.setRequestProperty("User-Agent", "GiraffePubSimulator-Update")
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location")
                        ?: throw IllegalStateException("átirányítás cím nélkül (HTTP $code)")
                    conn.disconnect()
                    current = URL(URL(current), loc).toString()
                } else if (code in 200..299) {
                    return conn
                } else {
                    conn.disconnect()
                    throw IllegalStateException("HTTP $code")
                }
            }
            throw IllegalStateException("túl sok átirányítás")
        }

        private fun downloadAndInstall(info: VersionInfo) {
            if (info.apkUrl.isBlank()) {
                toastJs("Nincs APK letöltési cím a version.json-ban."); return
            }
            thread {
                val dir = UpdateCleanupReceiver.updatesDir(this@MainActivity).apply { mkdirs() }
                val apk = File(dir, "giraffe-pub-update.apk")
                try {
                    toastJs("⬇ Frissítés letöltése…")
                    downloadApk(info.apkUrl, apk)
                    if (info.apkSize > 0 && apk.length() != info.apkSize) {
                        apk.delete()
                        toastJs("⚠ A letöltött fájl mérete nem egyezik, telepítés megszakítva. A fájlt töröltem.")
                        return@thread
                    }
                    if (info.sha256.isNotBlank()) {
                        val digest = MessageDigest.getInstance("SHA-256")
                        apk.inputStream().use { s ->
                            val buf = ByteArray(8192); var n: Int
                            while (s.read(buf).also { n = it } > 0) digest.update(buf, 0, n)
                        }
                        val actual = digest.digest().joinToString("") { "%02x".format(it) }
                        if (!UpdateLogic.hashMatches(actual, info.sha256)) {
                            apk.delete()
                            toastJs("⚠ SHA-256 ellenőrzés sikertelen, telepítés megszakítva. A fájlt töröltem.")
                            return@thread
                        }
                    }
                    downloadedApk = apk
                    runOnUiThread {
                        if (canInstallPackages()) {
                            launchInstaller(apk)
                        } else {
                            // REQUEST_INSTALL_PACKAGES engedély kérése a beállításokban;
                            // visszatéréskor onResume folytatja vagy törli a fájlt.
                            updateAwaitingPermission = true
                            android.app.AlertDialog.Builder(this@MainActivity)
                                .setTitle("Telepítési engedély kell")
                                .setMessage(
                                    "A frissítés telepítéséhez engedélyezd az " +
                                    "„Ismeretlen alkalmazások telepítése” lehetőséget ehhez az apphoz. " +
                                    "Visszatéréskor folytatom a telepítést.")
                                .setPositiveButton("Beállítások megnyitása") { _, _ ->
                                    val intent = Intent(
                                        android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        android.net.Uri.parse("package:$packageName")
                                    )
                                    startActivity(intent)
                                }
                                .setNegativeButton("Mégse") { _, _ ->
                                    updateAwaitingPermission = false
                                    cleanupDownloadedApk("Telepítés megszakítva, a letöltött fájlt töröltem.")
                                }
                                .show()
                        }
                    }
                } catch (e: Exception) {
                    apk.delete()
                    toastJs("⚠ Letöltési hiba: ${friendlyError(e)}. A részleges fájlt töröltem, mentéseid épek.")
                }
            }
        }

        /** APK letöltése; Drive vírusellenőrző köztes oldal kezelésével. */
        private fun downloadApk(url: String, dest: File) {
            var conn = openFollowingRedirects(url)
            var type = conn.contentType ?: ""
            if (type.contains("text/html")) {
                val html = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val confirm = Regex("confirm=([0-9A-Za-z_-]+)").find(html)?.groupValues?.get(1)
                    ?: throw IllegalStateException(
                        "a Drive nem a fájlt adta vissza (megosztás vagy azonosító hibás lehet)")
                val sep = if (url.contains("?")) "&" else "?"
                conn = openFollowingRedirects("$url${sep}confirm=$confirm")
                type = conn.contentType ?: ""
                if (type.contains("text/html")) {
                    conn.disconnect()
                    throw IllegalStateException("a Drive letöltése nem sikerült (köztes oldal)")
                }
            }
            conn.inputStream.use { input -> dest.outputStream().use { input.copyTo(it) } }
            conn.disconnect()
        }
    }

    override fun onDestroy() {
        player?.release(); player = null
        super.onDestroy()
    }
}
