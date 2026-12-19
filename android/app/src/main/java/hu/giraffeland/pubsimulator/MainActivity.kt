package hu.giraffeland.pubsimulator

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.webkit.JavascriptInterface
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
            useWideViewPort = true
            loadWithOverviewMode = true
        }
        web.webChromeClient = WebChromeClient()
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

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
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

    inner class UpdateBridge {
        /** version.json ellenőrzés, letöltés SHA-256 ellenőrzéssel, telepítés jóváhagyással. */
        @JavascriptInterface fun check(url: String) {
            thread {
                try {
                    val json = JSONObject(URL(url).readText())
                    val newVersion = json.optString("version")
                    val current = packageManager.getPackageInfo(packageName, 0).versionName
                    if (newVersion.isBlank() || newVersion == current) {
                        toastJs("Naprakész vagy: $current verzió."); return@thread
                    }
                    val changelog = json.optString("changelog")
                    val apkUrl = json.optString("apkUrl")
                    val sha = json.optString("sha256")
                    runOnUiThread {
                        android.app.AlertDialog.Builder(this@MainActivity)
                            .setTitle("Új verzió: $newVersion")
                            .setMessage("Jelenlegi: $current\n\n$changelog\n\nAPK mérete: ${json.optLong("apkSize")} bájt")
                            .setPositiveButton("Letöltés és telepítés") { _, _ -> downloadAndInstall(apkUrl, sha) }
                            .setNegativeButton("Később", null)
                            .show()
                    }
                } catch (e: Exception) {
                    toastJs("A frissítés nem ellenőrizhető: ${e.message}")
                }
            }
        }

        private fun downloadAndInstall(apkUrl: String, expectedSha: String) {
            if (apkUrl.isBlank()) { toastJs("Nincs APK letöltési cím a version.json-ban."); return }
            thread {
                try {
                    val dir = File(cacheDir, "updates").apply { mkdirs() }
                    val apk = File(dir, "giraffe-pub-update.apk")
                    URL(apkUrl).openStream().use { input -> apk.outputStream().use { input.copyTo(it) } }
                    if (expectedSha.isNotBlank()) {
                        val digest = MessageDigest.getInstance("SHA-256")
                        apk.inputStream().use { s ->
                            val buf = ByteArray(8192); var n: Int
                            while (s.read(buf).also { n = it } > 0) digest.update(buf, 0, n)
                        }
                        val actual = digest.digest().joinToString("") { "%02x".format(it) }
                        if (!actual.equals(expectedSha, ignoreCase = true)) {
                            apk.delete(); toastJs("SHA-256 ellenőrzés sikertelen, telepítés megszakítva."); return@thread
                        }
                    }
                    val uri = androidx.core.content.FileProvider.getUriForFile(
                        this@MainActivity, "hu.giraffeland.pubsimulator.fileprovider", apk
                    )
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runOnUiThread { startActivity(intent) }
                } catch (e: Exception) {
                    toastJs("Letöltési hiba: ${e.message}")
                }
            }
        }

        private fun toastJs(msg: String) {
            val safe = msg.replace("\\", "\\\\").replace("'", "\\'")
            runOnUiThread {
                web.evaluateJavascript("window.toast ? toast('$safe',5) : alert('$safe')", null)
            }
        }
    }

    override fun onDestroy() {
        player?.release(); player = null
        super.onDestroy()
    }
}
