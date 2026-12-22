package hu.giraffeland.pubsimulator

import android.app.Activity
import android.app.ActivityManager
import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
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
    private var nativeView: NativePubView? = null
    private var nativeMode = false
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

    // --- Biztonságos grafika (1.1.1): HY320 Pro projektoron sötét volt a kép,
    // csak a hang szólt. Ok: kényszerített hardveres WebView-réteg gyenge
    // GPU-n + túl nagy canvas + átlátszó háttér. Gyenge/TV/projektor
    // eszközön szoftveres réteg, nem átlátszó háttér, JS oldalon korlátozott
    // canvas és kikapcsolt effektek (Biztonságos grafika). ---
    private var deviceLayer: String = "hardware"
    private var deviceWeak: Boolean = false
    private var deviceTv: Boolean = false
    private var deviceLeanback: Boolean = false
    private var deviceLowRam: Boolean = false
    private var deviceProjector: Boolean = false
    private var deviceMemoryClass: Int = 0
    private var webViewPackage: String = ""
    private var webViewVersion: String = ""
    private var webViewMajor: Int = 0

    private fun detectDevice() {
        val uiMode = getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        deviceTv = uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
        deviceLeanback = packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        deviceLowRam = am?.isLowRamDevice == true
        deviceMemoryClass = am?.memoryClass ?: 0
        val modelText = listOf(Build.MODEL, Build.MANUFACTURER, Build.BRAND,
            Build.DEVICE, Build.PRODUCT).joinToString(" ").lowercase()
        deviceProjector = Regex("hy320|projector|projektor").containsMatchIn(modelText)
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                val pkg = WebView.getCurrentWebViewPackage()
                webViewPackage = pkg?.packageName ?: ""
                webViewVersion = pkg?.versionName ?: ""
                webViewMajor = webViewVersion.substringBefore(".").toIntOrNull() ?: 0
            } catch (e: Exception) { /* diagnosztika nélkül is megy */ }
        }
        deviceWeak = deviceTv || deviceLeanback || deviceLowRam || deviceProjector ||
            (deviceMemoryClass in 1..128) || (webViewMajor in 1..89)
        deviceLayer = if (deviceWeak) "software" else "hardware"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Takarítás induláskor: korábbi letöltött frissítő APK nem maradhat.
        UpdateCleanupReceiver.deleteDownloadedApks(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        immersive()
        detectDevice()
        // Natív mód (v1.2.0): a HY320 Pro projektoron a WebView képe sötét
        // maradt és a hang is elment, ezért TV/projektor/gyenge eszközön
        // alapból a natív Kotlin Canvas felület indul (WebView nélkül).
        // Erős eszközön marad a WebView motor. A választás mentődik:
        // "auto" (alap) / "native" / "web" – natív menüből, WebView
        // módban a látható „Natív mód” gombbal és a Beállításokból is
        // átkapcsolható.
        val prefs = getSharedPreferences("pubsimulator", Context.MODE_PRIVATE)
        val modePref = prefs.getString("native_mode", "auto") ?: "auto"
        nativeMode = modePref == "native" || (modePref == "auto" && deviceWeak)
        if (nativeMode) {
            window.decorView.setBackgroundColor(Color.rgb(58, 36, 20))
            val nv = NativePubView(this,
                onExit = { finish() },
                onSwitchToWeb = {
                    prefs.edit().putString("native_mode", "web").apply()
                    recreate()
                },
                onCheckUpdate = { UpdateBridge().check(true, "", "") })
            nativeView = nv
            setContentView(nv)
            nv.start()
            return
        }
        // Nem átlátszó, meleg háttér minden rétegen: ha a canvas egy frame-et
        // késik, akkor se fekete/átlátszó kép látszódjon projektoron.
        window.decorView.setBackgroundColor(Color.rgb(42, 26, 14))
        web = WebView(this)
        web.setBackgroundColor(Color.rgb(42, 26, 14))
        // Gyenge/TV/projektor GPU-n a hardveres réteg fekete canvast adhat;
        // ilyenkor szoftveres rajzolás (a canvas úgyis max 1280x720).
        web.setLayerType(
            if (deviceWeak) View.LAYER_TYPE_SOFTWARE else View.LAYER_TYPE_HARDWARE, null)
        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = true
            cacheMode = WebSettings.LOAD_DEFAULT
            setGeolocationEnabled(true)
            useWideViewPort = true
            loadWithOverviewMode = false
            textZoom = 100
            setSupportZoom(false)
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onGeolocationPermissionsShowPrompt(
                origin: String?, callback: GeolocationPermissions.Callback?
            ) {
                // Csak a felhasználó kifejezett kérésére (JS geolocation hívás).
                // checkSelfPermission/requestPermissions API 23+; API 21-22-n
                // a jogosultság telepítéskor megvan.
                if (Build.VERSION.SDK_INT < 23 ||
                    checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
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
        web.addJavascriptInterface(DeviceBridge(), "AndroidDevice")
        web.addJavascriptInterface(RadioBridge(), "AndroidRadio")
        web.addJavascriptInterface(UpdateBridge(), "AndroidUpdate")
        val frame = FrameLayout(this)
        frame.addView(web, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        // Látható natív mód gomb: ha a WebView képe fekete, egy kattintással
        // át lehet kapcsolni a garantáltan megjelenő natív felületre.
        val nativeBtn = Button(this).apply {
            text = "🖥 Natív mód"
            textSize = 15f
            setTextColor(Color.rgb(255, 240, 210))
            setBackgroundColor(Color.argb(170, 60, 36, 18))
            setOnClickListener {
                getSharedPreferences("pubsimulator", Context.MODE_PRIVATE)
                    .edit().putString("native_mode", "native").apply()
                recreate()
            }
        }
        val btnParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        btnParams.gravity = Gravity.BOTTOM or Gravity.END
        btnParams.setMargins(0, 0, 18, 64)
        frame.addView(nativeBtn, btnParams)
        setContentView(frame)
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
        nativeView?.start()
        // Visszatérés a telepítési engedély beállításaiból
        if (updateAwaitingPermission) {
            updateAwaitingPermission = false
            val apk = downloadedApk
            if (apk != null && apk.exists() && canInstallPackages()) {
                launchInstaller(apk)
            } else {
                // Engedély továbbra sincs: a letöltött fájl törlődik.
                cleanupDownloadedApk("⚠ Telepítés megszakítva.")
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
        else if (deleted > 0) toastJs("Letöltött fájl törölve.")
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
        // Natív módban nincs WebView: kis alsó állapotsáv mutatja az
        // üzenetet (v1.3.6, max 2 sor) – nem óriási rendszer-toast,
        // ami projektoron kitakarta a képernyő nagy részét.
        val nv = nativeView
        if (nv != null) { runOnUiThread { nv.showStatus(msg) }; return }
        if (!::web.isInitialized) {
            runOnUiThread {
                android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()
            }
            return
        }
        val safe = msg.replace("\\", "\\\\").replace("'", "\\'")
        runOnUiThread {
            web.evaluateJavascript("window.toast ? toast('$safe',5) : alert('$safe')", null)
        }
    }

    private fun updateResultJs(status: String, message: String) {
        val obj = JSONObject().put("status", status).put("message", message).toString()
            .replace("\\", "\\\\").replace("'", "\\'")
        if (!::web.isInitialized) return
        runOnUiThread {
            web.evaluateJavascript("window.onNativeUpdateResult && window.onNativeUpdateResult('$obj')", null)
        }
    }

    /** Távirányító: a webes motor kezeli a gombokat, natív oldalon csak továbbítunk. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val nv = nativeView
        if (nv != null) {
            if (event.action == KeyEvent.ACTION_DOWN) return nv.onKeyDown(event.keyCode, event)
            return true
        }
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

    /** Eszközinfo a JS biztonságos-grafika döntéséhez és diagnosztikához. */
    inner class DeviceBridge {
        /** Natív mód kapcsoló a Beállításokból: mentés + újraindítás. */
        @JavascriptInterface fun setNativeMode(enabled: Boolean) {
            getSharedPreferences("pubsimulator", Context.MODE_PRIVATE)
                .edit().putString("native_mode", if (enabled) "native" else "web").apply()
            runOnUiThread { recreate() }
        }
        @JavascriptInterface fun getNativeMode(): String =
            getSharedPreferences("pubsimulator", Context.MODE_PRIVATE)
                .getString("native_mode", "auto") ?: "auto"

        @JavascriptInterface fun getInfo(): String {
            val dm = resources.displayMetrics
            return JSONObject()
                .put("model", Build.MODEL ?: "")
                .put("manufacturer", Build.MANUFACTURER ?: "")
                .put("device", Build.DEVICE ?: "")
                .put("androidRelease", Build.VERSION.RELEASE ?: "")
                .put("sdk", Build.VERSION.SDK_INT)
                .put("webviewPackage", webViewPackage)
                .put("webviewVersion", webViewVersion)
                .put("webviewMajor", webViewMajor)
                .put("layer", deviceLayer)
                .put("weak", deviceWeak)
                .put("tv", deviceTv)
                .put("leanback", deviceLeanback)
                .put("lowRam", deviceLowRam)
                .put("projector", deviceProjector)
                .put("memoryClass", deviceMemoryClass)
                .put("displayWidth", dm.widthPixels)
                .put("displayHeight", dm.heightPixels)
                .put("density", dm.density.toDouble())
                .toString()
        }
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
                var sourceName = "Google Drive könyvtár"
                try {
                    // 1) Drive könyvtár (elsődleges): nyilvános lista +
                    //    version.json és legújabb APK fájlnév alapján.
                    // 2) GitHub Pages version.json (tartalék).
                    // A kettő közül a frissebb verzió nyer.
                    var driveInfo: VersionInfo? = null
                    var driveError: Exception? = null
                    try {
                        val html = fetchHtml(UpdateConfig.driveFolderListUrl())
                        val entries = UpdateLogic.parseDriveFolder(html)
                        if (entries.isEmpty()) throw IllegalStateException(
                            "a Drive könyvtár üresnek látszik (megosztás?)")
                        val vj = UpdateLogic.versionJsonEntry(entries)
                        val vjText = vj?.let {
                            try { fetchText(UpdateConfig.driveDirectUrl(it.fileId)) }
                            catch (e: Exception) { null }
                        }
                        driveInfo = UpdateLogic.infoFromDriveFolder(entries, vjText)
                    } catch (e: Exception) { driveError = e }
                    var githubInfo: VersionInfo? = null
                    try {
                        val (url, _) = UpdateLogic.resolveSource(driveFileId, customUrl)
                        githubInfo = UpdateLogic.parseVersionJson(fetchText(url))
                    } catch (e: Exception) { if (driveInfo == null && driveError == null) driveError = e }
                    if (driveInfo == null && githubInfo == null) {
                        throw IllegalStateException("egyik forrás sem érhető el")
                    }
                    val pkg = packageManager.getPackageInfo(packageName, 0)
                    val currentVersion = pkg.versionName ?: ""
                    val currentCode = if (Build.VERSION.SDK_INT >= 28)
                        pkg.longVersionCode.toInt() else @Suppress("DEPRECATION") pkg.versionCode
                    // v1.3.6: jelöltlista – Drive régi/helyőrző
                    // version.json esetén a GitHub jelölt kerül előre;
                    // letöltési hibánál a következő jelölt próbálkozik.
                    val candidates = UpdateLogic.updateCandidates(
                        driveInfo, githubInfo, currentCode, currentVersion)
                    if (candidates.isEmpty()) {
                        val msg = "✅ Naprakész: $currentVersion"
                        updateResultJs("uptodate", msg)
                        if (manual) toastJs(msg)
                        return@thread
                    }
                    val info = candidates[0]
                    sourceName = if (info === driveInfo) "Google Drive könyvtár"
                        else "GitHub (tartalék)"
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
                            .setPositiveButton("Letöltés és telepítés") { _, _ -> downloadAndInstall(candidates) }
                            .setNegativeButton("Később", null)
                            .show()
                    }
                } catch (e: Exception) {
                    // Rövid üzenet projektorra (max 1 sor).
                    val msg = "⚠ Frissítés nem ellenőrizhető."
                    updateResultJs("error", msg)
                    if (manual) toastJs(msg)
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
                throw IllegalStateException("nem fájl érkezett (HTML)")
            }
            return body
        }

        /** HTML letöltése (Drive mappa nyilvános listája). */
        private fun fetchHtml(url: String): String {
            val conn = openFollowingRedirects(url)
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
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

        /**
         * Letöltés jelöltlistából (v1.3.6): ha az első forrás
         * (Drive) HTML-t ad APK helyett, helyőrző a link, vagy
         * méret/hash nem egyezik, automatikusan a következő
         * jelölt (GitHub Release) töltődik. Hiba csak akkor
         * jelenik meg – röviden –, ha minden forrás sikertelen.
         */
        private fun downloadAndInstall(candidates: List<VersionInfo>) {
            if (candidates.isEmpty()) { toastJs("⚠ Nincs letölthető frissítés."); return }
            thread {
                val dir = UpdateCleanupReceiver.updatesDir(this@MainActivity).apply { mkdirs() }
                val apk = File(dir, "giraffe.pub.simulator.update.apk")
                var lastError: Exception? = null
                for ((index, info) in candidates.withIndex()) {
                    try {
                        toastJs(if (index == 0) "⬇ Frissítés letöltése…"
                            else "⬇ Tartalék forrás (GitHub)…")
                        downloadApk(info.apkUrl, apk)
                        // HTML hibaoldal kiszűrése: APK = ZIP (PK jel).
                        val head = ByteArray(4)
                        val headLen = apk.inputStream().use { it.read(head) }
                        if (headLen < 4 || !UpdateLogic.looksLikeApk(head)) {
                            throw IllegalStateException("nem APK érkezett (HTML)")
                        }
                        if (info.apkSize > 0 && apk.length() != info.apkSize) {
                            throw IllegalStateException("méret nem egyezik")
                        }
                        if (info.sha256.isNotBlank()) {
                            val digest = MessageDigest.getInstance("SHA-256")
                            apk.inputStream().use { stream ->
                                val buf = ByteArray(8192); var n: Int
                                while (stream.read(buf).also { n = it } > 0)
                                    digest.update(buf, 0, n)
                            }
                            val actual = digest.digest()
                                .joinToString("") { "%02x".format(it) }
                            if (!UpdateLogic.hashMatches(actual, info.sha256)) {
                                throw IllegalStateException("SHA-256 nem egyezik")
                            }
                        }
                        downloadedApk = apk
                        runOnUiThread {
                            if (canInstallPackages()) {
                                launchInstaller(apk)
                            } else {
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
                                        cleanupDownloadedApk("Telepítés megszakítva.")
                                    }
                                    .show()
                            }
                        }
                        return@thread
                    } catch (e: Exception) {
                        lastError = e
                        apk.delete() // részleges/HTML fájl nem marad
                    }
                }
                toastJs("⚠ Frissítés sikertelen. Próbáld később.")
            }
        }

        /** APK letöltése; Drive vírusellenőrző köztes oldal kezelésével. */
        private fun downloadApk(url: String, dest: File) {
            var conn = openFollowingRedirects(url)
            var type = conn.contentType ?: ""
            if (type.contains("text/html")) {
                val html = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                // v1.3.6: „Download anyway” űrlap hidden mezőkkel
                // (confirm=t + uuid) – a régi confirm= keresés ezt
                // nem találta, ezért állt meg a frissítés HTML-lel.
                val formUrl = UpdateLogic.driveDownloadFormUrl(html)
                val confirm = Regex("confirm=([0-9A-Za-z_-]+)").find(html)
                    ?.groupValues?.get(1)
                val retryUrl = formUrl ?: confirm?.let {
                    val sep = if (url.contains("?")) "&" else "?"
                    "$url${sep}confirm=$it"
                } ?: throw IllegalStateException("nem APK érkezett (HTML)")
                conn = openFollowingRedirects(retryUrl)
                type = conn.contentType ?: ""
                if (type.contains("text/html")) {
                    conn.disconnect()
                    throw IllegalStateException("nem APK érkezett (HTML)")
                }
            }
            conn.inputStream.use { input -> dest.outputStream().use { input.copyTo(it) } }
            conn.disconnect()
        }
    }

    override fun onPause() {
        nativeView?.stop()
        super.onPause()
    }

    override fun onDestroy() {
        nativeView?.stop(); nativeView = null
        player?.release(); player = null
        super.onDestroy()
    }
}
