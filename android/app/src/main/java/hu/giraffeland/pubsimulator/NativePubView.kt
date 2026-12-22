package hu.giraffeland.pubsimulator

import android.app.ActivityManager
import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * GIRAFFE PUB SIMULATOR – natív mód (v1.3.5).
 *
 * WebView nélkül, natív Kotlin Canvas-szal rajzolja a kocsmát.
 * v1.3.5 teljesítmény: a jelenet offscreen bitmapbe készül a profil
 * belső felbontásán (Szép 1280x720/30 FPS, Gyors 960x540/25 FPS,
 * projektor 854x480/20 FPS, vészhelyzet 640x360/15 FPS), a statikus
 * háttér előrenderelt bitmap, képkockánként csak a mozgó elemek
 * rajzolódnak, allokáció nélkül. Lassú képkockák esetén automatikus
 * minőség-csökkentés (felbontás/vendégszám/részlet), watchdog védelem. Azért készült, mert a HY320 Pro projektoron a
 * WebView képe sötét/fekete maradt (v1.1.1-ben már hang sem volt).
 * A natív rajzolás minden Android eszközön megjelenik: világos színek,
 * minimum fényerő, nincs GPU-réteg- és WebView-függőség.
 *
 * Tartalom: élő kocsma (pult + csapos felsőtesttel, asztalok vendégekkel,
 * vendégek bejönnek/leülnek/beszélgetnek magyar buborékokkal), TV focival
 * és hírcsíkkal, zenegép, ablak valós időjárással (Open-Meteo, Berhida;
 * hiba esetén szimulált), állatok néha, verekedés néha, óra, verzió.
 * Hang: generált háttérzaj/pohárcsörgés (AudioTrack) + rádió
 * (MediaPlayer). 1.3.2-től natív módban is mind a 624 beépített
 * állomás elérhető (243 magyar + 381 népszerű nemzetközi, ugyanaz az
 * adat, mint a web motorban; assets/radio/stations.json, a
 * tools/generate-native-stations.js generálja a web/index.html-ből),
 * kategóriás/műfajos böngészővel és kedvencekkel. Ha egy állomás nem
 * indul, jelzés után automatikusan a következőre ugrik; a kép és a
 * háttérhang akkor is megy.
 */
class NativePubView(
    context: Context,
    private val onExit: () -> Unit,
    private val onSwitchToWeb: () -> Unit,
    private val onCheckUpdate: () -> Unit = {}
) : View(context) {

    companion object {
        const val W = 1280f
        const val H = 720f
        // --- Teljesítmény-szintek (v1.3.5) ---
        // 0 Szép, 1 Gyors, 2 Projektor, 3 Vészhelyzet
        val PERF_W = intArrayOf(1280, 960, 854, 640)
        val PERF_H = intArrayOf(720, 540, 480, 360)
        val PERF_FPS = intArrayOf(30, 25, 20, 15)
        val PERF_MAX_GUESTS = intArrayOf(16, 8, 6, 5)
        val PERF_NAMES = arrayOf("Szép", "Gyors (projektor)", "Projektor", "Vészhelyzet")
        val LAMP_X = floatArrayOf(180f, 520f, 860f, 1160f)
        val BOTTLE_COLORS = intArrayOf(0xFF2E7D32.toInt(), 0xFF8E24AA.toInt(),
            0xFFC62828.toInt(), 0xFF1565C0.toInt(), 0xFFEF6C00.toInt(), 0xFF00838F.toInt())
        val JUKE_COLORS = intArrayOf(0xFFFF5A5A.toInt(), 0xFF5ADC78.toInt(), 0xFF5AA0FF.toInt())
        val LEG_DX = floatArrayOf(-28f, -10f, 16f, 32f)
        val DEAD_LEG_DX = floatArrayOf(-30f, -10f, 14f, 30f)
        val STRIKE_AT = floatArrayOf(4.8f, 3.4f, 2.0f)
        // Tartalék, ha az assets/radio/stations.json valamiért nem olvasható:
        // a korábbi 7 magyar állomás, hogy rádió akkor is legyen.
        val FALLBACK_STATIONS = listOf(
            "Retro Rádió" to "https://icast.connectmedia.hu/5001/live.mp3",
            "Rádió 1" to "https://icast.connectmedia.hu/5201/live.mp3",
            "Sláger FM" to "https://slagerfm.netregator.hu:7813/slagerfm256.mp3",
            "Petőfi Rádió" to "https://mr-stream.connectmedia.hu/4738/mr2.mp3",
            "Kossuth Rádió" to "https://mr-stream.connectmedia.hu/4736/mr1.mp3",
            "Danubius Rádió" to "https://stream.danubiusradio.hu/danubius_192k",
            "Jazzy Rádió" to "https://radio.musorok.org/listen/jazzy/jazzy.mp3"
        )
        // Rádióböngésző kategóriák és műfajok (mint a web motorban)
        val RADIO_CATS = listOf(
            "hu" to "🇭🇺 Magyar", "top" to "⭐ Népszerű",
            "all" to "🌍 Összes", "fav" to "❤️ Kedvencek")
        val RADIO_GENRES = listOf(
            "" to "Minden műfaj", "pop" to "Pop", "rock" to "Rock",
            "dance" to "Dance", "80s" to "80-as évek", "90s" to "90-es évek",
            "oldies" to "Oldies", "jazz" to "Jazz", "classical" to "Komolyzene",
            "folk" to "Népzene", "news" to "Hírek", "talk" to "Beszélgetős",
            "electronic" to "Elektronikus", "chillout" to "Chillout",
            "hits" to "Slágerek")
        const val RADIO_ROWS = 11 // egyszerre látható sor a böngészőben
        const val RADIO_MAX_SKIP = 8 // ennyi sikertelen állomás után megáll
        val NAMES = listOf("Pista", "Józsi", "Laci", "Feri", "Sanyi", "Géza", "Béla", "Karcsi",
            "Marika", "Erzsi", "Juli", "Piroska", "Zoli", "Tibi", "Imre", "Gyuri")
        val LINES = listOf(
            "Egy fröccsöt, csapos!", "Hallottad a meccset?", "Ma is jó napunk van.",
            "A szomszéd megint fúr.", "Emlékszel, amikor…?", "Ez a sör hideg, jó.",
            "Holnap falunap lesz.", "A vonat megint késett.", "Kérsz egy kört?",
            "A kertben érik a szőlő.", "Ez a nóta a kedvencem!", "Hétvégén bográcsozunk.",
            "A kutya megint elszökött.", "Szép idő van ma.", "Még egy kört mindenkinek!",
            "A csapos ma jókedvű.", "Nyertem a lottón… majdnem.", "Ülj le közénk!",
            "A bíró ma vak volt, mondom!", "A kapus mindent fogott ma.",
            "Hétfőn megint korán kelek.", "A főnök túlórát kért megint.",
            "A szél ma minden kalapot elvitt.", "Holnapra esőt mond a rádió.",
            "Ez a poén aranyat ér!", "A nevetéstől fáj az oldalam.",
            "Ebben nem értünk egyet, komám.", "A vita végén koccintunk egyet.",
            "Énekeljünk még egyet!", "A nóta végén mindenki tapsol.",
            "A szokásosat kérem, barátom!", "Hideg sört kérek, habbal!",
            "Itt mindig jó a társaság.", "Ez a hely második otthon.",
            "A régi asztalunk még megvan.", "A falu hírei itt érnek össze.",
            "A traktorom megint megállt.", "Az MTZ ma is dolgozott.",
            "A harcsa ekkora volt, esküszöm!", "Hajnalban a legjobb horgászni.",
            "A nagymama receptje verhetetlen.", "Az unokák hétvégén jönnek.",
            "A lottószelvényt megint elfelejtettem.", "Az árak az egekben vannak.",
            "A derékfájásom ma jobb egy kicsit.", "A gyógytea csodát tesz.",
            "A busz megint késett reggel.", "Az útépítés hónapokig tart még.",
            "A paradicsom idén bőséges.", "A szőlő cukorfoka magas idén.",
            "A macska megint a tetőn ül.", "A fecskék visszatértek végre.",
            "Az okostelefonom megint lemerült.", "Az internet ma lassú a faluban.",
            "A falunap szombaton lesz a téren.", "A kultúrházat felújítják végre.",
            "A gulyásleves ma különösen jó.", "A lángos fokhagymával az igazi.",
            "A régi téeszben minden más volt.", "A katonaságnál sokat tanultam.",
            "Az élet értelme a jó társaság.", "A szerencse forgandó, komám.",
            "A szomszéd kerítése megint dől.", "A kakas hajnalban ébreszt mindenkit.",
            "A holdraszállásról ma is vitatkozunk.", "A falu alatt kincs van, mondják.",
            "A kecske és a létra története jó!", "A beszélő korsó viccét ismered?",
            "Egészségünkre, barátaim!", "Koccintsunk a barátságra!",
            "Így van, egyetértek veled!", "És aztán mi történt? Mesélj!",
            "Komolyan mondod? Ezt nem hiszem!", "A csapos ismeri mindenki szokását.",
            "Itt a történetek sosem fogynak el.", "A zenegép jó számokat játszik ma."
        )
        val HORROR_LINES = listOf(
            "Hallottátok azt a sikolyt? 😱", "Világos van, mégis mindenki egymást öli!",
            "Vér van a padlón, csapos, felmosót!", "A kutya rátámadt valakire, segítség!",
            "Csapos, zárd be az ajtót!", "A szellem fényes nappal is itt lebeg!",
            "Ne állj a zsiráf feje közelébe!", "A macska karmol, a tyúk csőröz!",
            "Láttátok? Korsóval ütötték fejbe!", "Ki kopog az ablakon ilyenkor?",
            "Vér fröccsent a ruhámra, úristen!", "Ez már nem játék, komolyan!",
            "A szellem a zenegépnél áll!", "A ló rúg, a kecske öklel, fussatok!",
            "A vérfolt egyre nagyobb a padlón!", "Segítség! Valaki segítsen! 😱"
        )
        // 1.3.1: változatos horror támadásmódok (ember/állat, vérrel)
        val HORROR_ATTACKS = listOf(
            "knife" to "🔪 Késelés! Folyik a vér!",
            "mug" to "🍺 Korsó fejbe! Vér és sör fröccsen!",
            "chair" to "🪑 Székkel ütés! Folyik a vér!",
            "cue" to "🎱 Biliárddákó! Vér a padlón!",
            "bottle" to "🍾 Üveggel ütés! Folyik a vér!",
            "choke" to "😱 Fojtogatás! Valaki segítsen!",
            "bite" to "🦷 Harapás! Vérig harapta!",
            "gore" to "🐐 Öklelés! Folyik a vér!",
            "kick" to "🐴 Rúgás! Vér fakadt!",
            "peck" to "🐔 Csőrözés! Véresre csípte!",
            "giraffe-head" to "🦒 A zsiráf fejjel ütött! Folyik a vér!",
            "scratch" to "🐱 Karmolás! Véres karmok!",
            "monkey-hit" to "🐒 Majomütés! Vér mindenütt!",
            "trample" to "🐾 Taposás! Folyik a vér!"
        )
        val ANIMAL_NAMES = listOf("macska", "kutya", "kecske", "tyúk", "ló", "pingvin", "zsiráf")
        val DRUNK_LINES = listOf(
            "Hoppá, a padló megmozdult! 🥴", "A korsóm magától esett le!",
            "Szeretlek benneteket mind!", "Énekeljünk még egy nótát!",
            "Az asztal közelebb jött, mint gondoltam.", "A csapos a legjobb barátom!",
            "Még egy kör, aztán haza!", "A szék megint elszaladt alólam!",
            "Ölelj meg, komám!", "A világ forog, de a sör stabil.",
            "Ezt a poharat a gravitáció törte el.", "Aludtam egyet az asztalon, friss vagyok!",
            "Koccintsunk az egészségre!", "A kabátomat megint nem találom.",
            "Ma este mindenki a barátom!", "A korsó üres, ez tragédia, csapos!"
        )
        val NEWS_TICKER = "Falunap szombaton a főtéren   •   Új buszjárat indul a megyeszékhelyre   •   " +
            "Rekordtermés várható szőlőből   •   Felújítják a kultúrházat   •   " +
            "Helyi csapat nyerte a megyei kupát   •   Eső várható a hétvégén   •   "
        val NEWS = listOf(
            "Falunap szombaton a főtéren", "Új buszjárat indul a megyeszékhelyre",
            "Rekordtermés várható szőlőből", "Felújítják a kultúrházat",
            "Helyi csapat nyerte a megyei kupát", "Eső várható a hétvégén"
        )
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = android.graphics.Typeface.DEFAULT_BOLD }
    private val handler = Handler(Looper.getMainLooper())
    private val rnd = Random(System.nanoTime())
    private var running = false
    private var lastMs = System.currentTimeMillis()
    private var t = 0f // eltelt idő mp

    // --- Vendégek ---
    private class Guest(val name: String, val shirt: Int, val skin: Int, val hair: Int) {
        var x = 60f; var y = 640f; var tx = 60f; var ty = 640f
        var state = 0 // 0 bejön, 1 ül, 2 távozik, 3 verekedik
        var seat = -1
        var bubble = ""; var bubbleUntil = 0f
        var nextTalk = 0f; var leaveAt = 0f; var phase = 0f
        var hat = false
        var fallUntil = 0f; var sleepUntil = 0f; var hugUntil = 0f; var collapsed = false; var wound = false
    }
    private val guests = mutableListOf<Guest>()
    // Ülőhelyek: 4 asztal x 3 szék + 4 bárszék
    private val seats = mutableListOf<Pair<Float, Float>>()
    private val tables = listOf(240f to 520f, 470f to 560f, 720f to 530f, 960f to 565f)
    private var bartenderX = 1050f
    private var nextGuestAt = 1f
    private var nextAnimalAt = 25f
    private var animalKind = 0; private var animalX = -80f; private var animalY = 648f
    private var animalActive = false; private var animalWound = false; private var animalDead = false
    private var animalDeadUntil = 0f
    private var nextFightAt = 70f
    private var fightUntil = 0f; private var fightA: Guest? = null; private var fightB: Guest? = null
    private var mugX = 0f; private var mugY = 0f; private var mugVx = 0f; private var mugVy = 0f
    private var mugActive = false
    // --- 1.3.0: buborékok, horror, részeg; 1.3.1: világos horror vérrel ---
    private val prefs = context.getSharedPreferences("giraffe_pub_native", Context.MODE_PRIVATE)
    private var bubblesOn = prefs.getBoolean("bubbles", true)
    private var maxBubbles = prefs.getInt("maxBubbles", 6).coerceIn(0, 12)
    private var horrorOn = prefs.getBoolean("horror", false)
    private var drunkOn = prefs.getBoolean("drunk", false)
    private val recentLines = mutableListOf<String>()
    private var nextHorrorAt = 8f
    private var horrorUntil = 0f; private var horrorA: Guest? = null; private var horrorB: Guest? = null
    private var horrorKill = false
    private var severeOn = prefs.getBoolean("severe", true)
    // --- Teljesítmény (v1.3.5): 0 Automatikus, 1 Gyors, 2 Szép ---
    private var perfMode = prefs.getInt("perfMode", 0).coerceIn(0, 2)
    private var weakDevice = false
    private var projectorDevice = false
    private var baseLevel = 0
    private var qualityLevel = 0
    private var frameIntervalMs = 33L
    private var frameBitmap: Bitmap? = null
    private var bgBitmap: Bitmap? = null
    private var frameCanvas: Canvas? = null
    private var bgDirty = true
    private var bgKey = ""
    private val tmpRect = RectF()
    private val tmpPath = Path()
    private val bitmapPaint = Paint().apply { isFilterBitmap = true; isDither = false }
    private var emaFrameMs = 16f
    private var slowStreak = 0
    private var goodStreak = 0
    private var lastQualityAt = 0L
    private var perfLabel = ""
    private val clockFmt = SimpleDateFormat("HH:mm", Locale("hu"))
    private var clockCache = ""
    private var clockCacheMinute = -1L
    private var hourCache = 12
    private var radioBarCache = ""
    private var radioBarKey = ""
    private var filteredCache: List<Int> = emptyList()
    private var filteredKey = ""
    private var favVersion = 0
    private var huCount = 0
    private var topCount = 0
    private var horrorAttackKind = "knife"
    private var horrorAnimalAttacker = false; private var horrorAnimalVictim = false
    private var horrorMx = 640f; private var horrorMy = 560f; private var horrorStrikes = 0
    private val bloodStains = mutableListOf<FloatArray>() // x, y, sugár, élet, maxÉlet
    private val bloodDrops = mutableListOf<FloatArray>() // x, y, vx, vy, élet
    private val ghosts = mutableListOf<FloatArray>() // x, y, születés, élettartam
    private var nextDrunkAt = 5f
    private val tippedTables = mutableMapOf<Int, Float>()

    // --- TV ---
    private var scoreHome = 0; private var scoreAway = 0; private var matchMin = 12
    private var nextGoalAt = 90f; private var tickerX = W

    // --- Időjárás (valós Open-Meteo, tartalék szimulált) ---
    @Volatile private var weatherTemp: Double? = null
    @Volatile private var weatherCode = -1
    @Volatile private var weatherReal = false
    private var nextWeatherFetch = 0f

    // --- Menü / hang ---
    private var menuOpen = false
    private var menuSel = 0
    private var soundOn = true
    private var ambienceOn = true
    private var toastText = ""; private var toastUntil = 0f
    private var mediaPlayer: MediaPlayer? = null
    private var ambience: AmbienceSynth? = null

    // --- Rádió: 624 beépített állomás (1.3.2) ---
    private class Station(val name: String, val uuid: String, val url: String,
                          val tags: String, val country: String, val codec: String,
                          val bitrate: Int, val cat: String) {
        // előre összefűzött meta-sor: rajzoláskor nincs string-munka
        val meta: String = listOf(country, codec +
            (if (bitrate > 0) " ${bitrate}k" else ""), tags)
            .filter { it.isNotBlank() }.joinToString(" · ")
    }
    private val stations: List<Station> = loadStations()
    private val favoriteUuids: MutableSet<String> =
        (prefs.getStringSet("radio_favorites", emptySet()) ?: emptySet()).toMutableSet()
    private var radioIdx = 0
    private var radioState = "indul…"
    private var radioGen = 0 // generáció: elavult callback/timeout kiszűrésére
    private var radioSkipCount = 0
    // böngésző állapota
    private var radioBrowserOpen = false
    private var rbCat = 0 // RADIO_CATS index
    private var rbGenre = 0 // RADIO_GENRES index
    private var rbSel = 0 // kijelölt sor a szűrt listában
    private var rbScroll = 0 // első látható sor

    private fun loadStations(): List<Station> {
        try {
            val body = context.assets.open("radio/stations.json")
                .bufferedReader().use { it.readText() }
            val arr = JSONArray(body)
            val list = ArrayList<Station>(arr.length())
            for (i in 0 until arr.length()) {
                val r = arr.getJSONArray(i)
                list.add(Station(r.optString(0), r.optString(1), r.optString(2),
                    r.optString(3), r.optString(4), r.optString(5),
                    r.optInt(6), r.optString(7)))
            }
            if (list.isNotEmpty()) return list
        } catch (e: Exception) { /* tartalék lista alább */ }
        return FALLBACK_STATIONS.map {
            Station(it.first, "", it.second, "", "HU", "MP3", 0, "hu")
        }
    }

    private fun currentStation(): Station = stations[radioIdx.coerceIn(0, stations.size - 1)]

    /** Szűrt lista a böngészőhöz: kategória + műfaj (mint a web motorban). */
    private fun filteredStations(): List<Int> {
        val key = "$rbCat/$rbGenre/$favVersion"
        if (key == filteredKey) return filteredCache
        val cat = RADIO_CATS[rbCat].first
        val genre = RADIO_GENRES[rbGenre].first
        val result = stations.indices.filter { i ->
            val st = stations[i]
            when (cat) {
                "hu" -> st.cat == "hu"
                "top" -> st.cat == "top"
                "fav" -> st.uuid.isNotEmpty() && st.uuid in favoriteUuids
                else -> true
            } && (genre.isEmpty() || st.tags.lowercase().contains(genre))
        }
        filteredCache = result; filteredKey = key
        return result
    }

    private fun saveRadioPrefs() {
        prefs.edit()
            .putString("radio_last_uuid", currentStation().uuid)
            .putStringSet("radio_favorites", favoriteUuids.toSet())
            .apply()
    }

    private fun toggleFavorite(idx: Int) {
        val st = stations[idx]
        if (st.uuid.isEmpty()) { toast("⭐ Ez az állomás nem jelölhető kedvencnek."); return }
        if (st.uuid in favoriteUuids) {
            favoriteUuids.remove(st.uuid); toast("☆ Kedvenc eltávolítva: ${st.name}")
        } else {
            favoriteUuids.add(st.uuid); toast("⭐ Kedvenc: ${st.name}")
        }
        favVersion++
        saveRadioPrefs()
    }

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        setBackgroundColor(Color.rgb(58, 36, 20))
        for ((tx, ty) in tables) {
            seats.add(tx - 78f to ty + 6f); seats.add(tx + 78f to ty + 6f); seats.add(tx to ty + 58f)
        }
        for (i in 0..3) seats.add(930f + i * 82f to 352f)
        huCount = stations.count { it.cat == "hu" }
        topCount = stations.count { it.cat == "top" }
        detectWeakDevice()
        baseLevel = baseLevelForMode()
        applyQuality(baseLevel, announce = false)
        repeat(minOf(7, PERF_MAX_GUESTS[qualityLevel])) { spawnGuest(instant = true) }
        // legutóbbi állomás visszaállítása (uuid alapján)
        val lastUuid = prefs.getString("radio_last_uuid", "") ?: ""
        val lastIdx = stations.indexOfFirst { it.uuid.isNotEmpty() && it.uuid == lastUuid }
        if (lastIdx >= 0) radioIdx = lastIdx
    }

    // ================= teljesítmény (v1.3.5) =================
    private fun detectWeakDevice() {
        try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val ui = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
            val tv = ui?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
            val leanback = context.packageManager
                .hasSystemFeature(PackageManager.FEATURE_LEANBACK)
            val lowRam = am?.isLowRamDevice == true
            val memClass = am?.memoryClass ?: 0
            val model = listOf(Build.MODEL, Build.MANUFACTURER, Build.BRAND,
                Build.DEVICE, Build.PRODUCT).joinToString(" ").lowercase()
            projectorDevice = model.contains("hy320") || model.contains("projector") ||
                model.contains("projektor")
            weakDevice = tv || leanback || lowRam || projectorDevice ||
                (memClass in 1..128)
            // nagyon gyenge: projektor vagy kevés memória -> 854x480 indulás
            if (projectorDevice || lowRam || (memClass in 1..96)) baseLevel = 2
            else if (weakDevice) baseLevel = 1
        } catch (e: Exception) { /* észlelés nélkül Szép profil */ }
    }

    private fun baseLevelForMode(): Int = when (perfMode) {
        1 -> if (projectorDevice) 2 else 1 // Gyors (projektor)
        2 -> 0 // Szép
        else -> baseLevel // Automatikus: eszköz alapján
    }

    private fun applyQuality(level: Int, announce: Boolean) {
        qualityLevel = level.coerceIn(0, 3)
        frameIntervalMs = 1000L / PERF_FPS[qualityLevel]
        paint.isAntiAlias = qualityLevel == 0
        bitmapPaint.isFilterBitmap = qualityLevel < 3
        // bitmapok újrahasznosítása: régi felszabadítása, új a szint méretén
        frameBitmap?.recycle(); bgBitmap?.recycle()
        frameBitmap = Bitmap.createBitmap(PERF_W[qualityLevel],
            PERF_H[qualityLevel], Bitmap.Config.ARGB_8888)
        bgBitmap = Bitmap.createBitmap(PERF_W[qualityLevel],
            PERF_H[qualityLevel], Bitmap.Config.ARGB_8888)
        frameCanvas = Canvas(frameBitmap!!)
        bgDirty = true
        perfLabel = "${PERF_W[qualityLevel]}×${PERF_H[qualityLevel]} · " +
            "${PERF_FPS[qualityLevel]} FPS · ${PERF_NAMES[qualityLevel]}"
        lastQualityAt = System.currentTimeMillis()
        slowStreak = 0; goodStreak = 0
        // vendégszám a szint korlátjára: a felesleg fokozatosan távozik
        val maxG = PERF_MAX_GUESTS[qualityLevel]
        if (guests.size > maxG) {
            var excess = guests.size - maxG
            for (g in guests) {
                if (excess <= 0) break
                if (g.state == 1 && g !== fightA && g !== fightB &&
                    g !== horrorA && g !== horrorB) {
                    g.leaveAt = minOf(g.leaveAt, t + 4f + excess * 3f); excess--
                }
            }
        }
        if (announce) toast("⚡ Teljesítmény: $perfLabel")
    }

    /** Képkocka-idő mérése és automatikus minőség-állítás.
     *  Tartósan lassú -> szint lejjebb; tartósan gyors és Automatikus
     *  módban a bázisszint fölött vagyunk -> szint feljebb (hiszterézis). */
    private fun noteFrameTime(ms: Float) {
        emaFrameMs = emaFrameMs * 0.85f + ms * 0.15f
        val now = System.currentTimeMillis()
        if (now - lastQualityAt < 4000) return // váltás után megnyugvás
        if (emaFrameMs > frameIntervalMs * 1.35f) {
            goodStreak = 0
            if (++slowStreak >= 30 && qualityLevel < 3) {
                applyQuality(qualityLevel + 1, announce = true)
            }
        } else if (emaFrameMs < frameIntervalMs * 0.45f) {
            slowStreak = 0
            if (++goodStreak >= 500 && perfMode == 0 &&
                qualityLevel > baseLevel) {
                applyQuality(qualityLevel - 1, announce = false)
            }
        } else { slowStreak = 0; goodStreak = 0 }
    }

    // ================= életciklus =================
    fun start() {
        if (running) return
        running = true
        lastMs = System.currentTimeMillis()
        handler.post(loop)
        if (soundOn && ambienceOn) startAmbience()
        if (soundOn) startRadio()
        fetchWeather()
        requestFocus()
    }

    fun stop() {
        running = false
        handler.removeCallbacks(loop)
        frameBitmap?.recycle(); frameBitmap = null
        bgBitmap?.recycle(); bgBitmap = null
        frameCanvas = null; bgDirty = true
        stopAmbience()
        mediaPlayer?.let { try { it.stop() } catch (e: Exception) {}; it.release() }
        mediaPlayer = null
    }

    private val loop = object : Runnable {
        override fun run() {
            if (!running) return
            val start = System.currentTimeMillis()
            // dt korlátozva: lassú frame után sem ugrik a szimuláció,
            // nem torlódik fel a munka (fagyásvédelem)
            val dt = ((start - lastMs) / 1000f).coerceIn(0f, 0.05f)
            lastMs = start
            try {
                update(dt)
            } catch (e: Exception) {
                // watchdog: egy hibás/lassú lépés ne fagyassza le az appot
                if (qualityLevel < 3) applyQuality(qualityLevel + 1, announce = true)
            }
            invalidate()
            val work = System.currentTimeMillis() - start
            // képkocka-korlát: csak a maradék időt várjuk; ha a munka
            // hosszabb az intervallumnál, azonnal jön a következő, de
            // a rajzolás nem torlódik (invalidate összevonódik)
            val delay = (frameIntervalMs - work).coerceIn(1L, frameIntervalMs)
            handler.postDelayed(this, delay)
        }
    }

    // ================= szimuláció =================
    private fun freeSeat(): Int {
        val taken = guests.map { it.seat }.toSet()
        val free = seats.indices.filter { it !in taken }
        return if (free.isEmpty()) -1 else free[rnd.nextInt(free.size)]
    }

    private fun spawnGuest(instant: Boolean = false) {
        if (guests.size >= PERF_MAX_GUESTS[qualityLevel]) return
        val seat = freeSeat(); if (seat < 0) return
        val shirts = intArrayOf(0xFFB03A2E.toInt(), 0xFF2471A3.toInt(), 0xFF229954.toInt(),
            0xFFCA6F1E.toInt(), 0xFF7D3C98.toInt(), 0xFF117A65.toInt(), 0xFFB7950B.toInt())
        val skins = intArrayOf(0xFFF1C27D.toInt(), 0xFFE0AC69.toInt(), 0xFFC68642.toInt(), 0xFFFFDBAC.toInt())
        val hairs = intArrayOf(0xFF2C1A0E.toInt(), 0xFF5D4037.toInt(), 0xFF9E9E9E.toInt(), 0xFF000000.toInt())
        val g = Guest(NAMES[rnd.nextInt(NAMES.size)], shirts[rnd.nextInt(shirts.size)],
            skins[rnd.nextInt(skins.size)], hairs[rnd.nextInt(hairs.size)])
        g.seat = seat; g.hat = rnd.nextFloat() < 0.3f; g.phase = rnd.nextFloat() * 6.28f
        g.tx = seats[seat].first; g.ty = seats[seat].second
        if (instant) { g.x = g.tx; g.y = g.ty; g.state = 1 } else { g.x = 70f; g.y = 650f; g.state = 0 }
        g.nextTalk = t + 2f + rnd.nextFloat() * 8f
        g.leaveAt = t + 90f + rnd.nextFloat() * 240f
        guests.add(g)
    }

    private fun update(dt: Float) {
        t += dt
        // vendégforgalom
        if (t > nextGuestAt) { spawnGuest(); nextGuestAt = t + 8f + rnd.nextFloat() * 18f }
        val it = guests.iterator()
        while (it.hasNext()) {
            val g = it.next()
            when (g.state) {
                0, 2 -> {
                    val dx = g.tx - g.x; val dy = g.ty - g.y
                    val d = kotlin.math.hypot(dx, dy)
                    if (d < 6f) {
                        if (g.state == 0) { g.state = 1; say(g, "Szervusztok!", 3f) }
                        else it.remove()
                    } else { val sp = 95f * dt / d; g.x += dx * sp; g.y += dy * sp }
                }
                1 -> {
                    if (t > g.leaveAt && g !== fightA && g !== fightB) {
                        g.state = 2; g.tx = 60f; g.ty = 650f; g.seat = -1
                        say(g, "Na, én megyek.", 2.5f)
                    } else if (t > g.nextTalk) {
                        say(g, pickLine(when {
                            horrorOn && rnd.nextFloat() < 0.5f -> HORROR_LINES
                            drunkOn && rnd.nextFloat() < 0.5f -> DRUNK_LINES
                            else -> LINES
                        }))
                        g.nextTalk = t + 6f + rnd.nextFloat() * 14f
                    }
                }
                3 -> { // verekedés: rázkódás
                    g.x += (rnd.nextFloat() - 0.5f) * 7f
                    g.y += (rnd.nextFloat() - 0.5f) * 4f
                }
            }
        }
        // csapos sétál a pult mögött
        bartenderX += sin(t * 0.35f) * 22f * dt
        bartenderX = bartenderX.coerceIn(920f, 1180f)
        // állat (horror módban gyakrabban és változatos fajokkal jön)
        if (!animalActive && t > nextAnimalAt) {
            animalActive = true; animalKind = rnd.nextInt(ANIMAL_NAMES.size)
            animalX = -70f; animalY = 600f + rnd.nextFloat() * 55f
            animalWound = false; animalDead = false
            toast("🐾 Egy ${ANIMAL_NAMES[animalKind]} tévedt be a kocsmába!")
        }
        if (animalActive && horrorUntil == 0f && !animalDead) {
            animalX += 55f * dt
            if (animalX > W + 80f) {
                animalActive = false
                nextAnimalAt = t + if (horrorOn) 4f + rnd.nextFloat() * 8f
                                   else 40f + rnd.nextFloat() * 70f
            }
        }
        if (animalDead && t > animalDeadUntil) {
            animalActive = false; animalDead = false
            nextAnimalAt = t + if (horrorOn) 4f + rnd.nextFloat() * 8f else 40f
        }
        // vérfoltok öregedése; a csapos felmosása gyorsítja
        val mopping = bloodStains.isNotEmpty() && horrorUntil == 0f
        run {
            val bi = bloodStains.iterator()
            while (bi.hasNext()) {
                val st = bi.next()
                st[3] -= dt * if (mopping) 7f else 1f
                if (st[3] <= 0f) bi.remove()
            }
        }
        val dropIt = bloodDrops.iterator()
        while (dropIt.hasNext()) {
            val d = dropIt.next()
            d[0] += d[2] * dt; d[1] += d[3] * dt; d[3] += 620f * dt; d[4] -= dt
            if (d[4] <= 0f) dropIt.remove()
        }
        // verekedés
        if (fightUntil == 0f && t > nextFightAt) {
            val seated = guests.filter { it.state == 1 }
            if (seated.size >= 2) {
                fightA = seated[rnd.nextInt(seated.size)]
                fightB = seated.firstOrNull { s -> s !== fightA }
                if (fightB != null) {
                    fightA!!.state = 3; fightB!!.state = 3
                    say(fightA!!, "Ezt visszavonom?!", 3f)
                    say(fightB!!, "Gyere csak!", 3f)
                    fightUntil = t + 9f
                    mugActive = true
                    mugX = fightA!!.x; mugY = fightA!!.y - 90f
                    mugVx = (fightB!!.x - fightA!!.x) / 1.1f; mugVy = -260f
                    toast("🥊 Verekedés tört ki!")
                }
            }
            nextFightAt = t + 90f + rnd.nextFloat() * 140f
        }
        if (fightUntil > 0f && t > fightUntil) {
            listOf(fightA, fightB).forEach { g ->
                if (g != null && g.seat >= 0) {
                    g.state = 1; g.x = seats[g.seat].first; g.y = seats[g.seat].second
                    say(g, "Bocs, haver.", 3f)
                }
            }
            fightA = null; fightB = null; fightUntil = 0f
            toast("🍺 Kibékültek egy kör felett.")
        }
        if (mugActive) {
            mugX += mugVx * dt; mugY += mugVy * dt; mugVy += 620f * dt
            if (mugY > 640f) mugActive = false
        }
        // --- horror mód (1.3.1): VILÁGOS kocsma, emberek és állatok
        //     változatos módon gyilkolják egymást, folyik a vér ---
        run {
            val gi = ghosts.iterator()
            while (gi.hasNext()) { val gh = gi.next(); if (t - gh[2] > gh[3]) gi.remove() }
        }
        if (horrorOn && horrorUntil == 0f && t > nextHorrorAt && fightUntil == 0f) {
            val seated = guests.filter { it.state == 1 && !it.collapsed }
            val animalReady = animalActive && !animalDead
            // párosítás: vendég-vendég, vendég-állat, állat-vendég
            val combo = when {
                seated.size >= 2 && animalReady -> rnd.nextInt(3)
                animalReady && seated.isNotEmpty() -> 1 + rnd.nextInt(2)
                seated.size >= 2 -> 0
                else -> -1
            }
            if (combo >= 0) {
                horrorAnimalAttacker = combo == 2
                horrorAnimalVictim = combo == 1
                horrorA = if (horrorAnimalAttacker) null else seated[rnd.nextInt(seated.size)]
                horrorB = when {
                    horrorAnimalVictim -> null
                    horrorA != null -> seated.firstOrNull { it !== horrorA }
                    else -> seated[rnd.nextInt(seated.size)]
                }
                if (horrorAnimalAttacker || horrorA != null) {
                    if (horrorAnimalVictim || horrorB != null) {
                        horrorKill = severeOn && rnd.nextFloat() < 0.5f
                        horrorAttackKind = when {
                            horrorAnimalAttacker -> when (animalKind) {
                                0 -> "scratch"; 1 -> "bite"; 2 -> "gore"
                                3, 5 -> "peck"; 4 -> if (rnd.nextBoolean()) "kick" else "trample"
                                else -> "giraffe-head"
                            }
                            horrorAnimalVictim -> listOf("knife", "mug", "chair", "cue", "bottle")
                                .let { it[rnd.nextInt(it.size)] }
                            else -> listOf("knife", "mug", "chair", "cue", "bottle", "choke")
                                .let { it[rnd.nextInt(it.size)] }
                        }
                        horrorA?.state = 3; horrorB?.state = 3
                        val ax = if (horrorAnimalAttacker) animalX else horrorA!!.x
                        val ay = if (horrorAnimalAttacker) animalY else horrorA!!.y
                        val bx = if (horrorAnimalVictim) animalX else horrorB!!.x
                        val by = if (horrorAnimalVictim) animalY else horrorB!!.y
                        horrorMx = ((ax + bx) / 2f).coerceIn(300f, 980f)
                        horrorMy = maxOf(ay, by).coerceIn(500f, 640f)
                        horrorStrikes = 0
                        horrorA?.let { say(it, pickLine(HORROR_LINES), 3.5f) }
                        horrorB?.let { say(it, "Segítség! 😱", 3f) }
                        horrorUntil = t + 7f
                        val label = HORROR_ATTACKS.firstOrNull { it.first == horrorAttackKind }?.second
                        toast(if (severeOn) (label ?: "👻 Horror támadás!")
                              else "👻 Horror: ijesztő támadás, de senki nem hal meg és vér sem folyik!")
                    }
                }
            }
            nextHorrorAt = t + 9f + rnd.nextFloat() * 12f
        }
        if (horrorUntil > 0f) {
            val remain = horrorUntil - t
            val lunge = maxOf(0f, sin((7f - remain) * 5.2f)) * 22f
            if (horrorAnimalAttacker) { animalX = horrorMx - 52f + lunge; animalY = horrorMy }
            else horrorA?.let { it.x = horrorMx - 42f + lunge; it.y = horrorMy }
            if (horrorAnimalVictim) { animalX = horrorMx + 52f; animalY = horrorMy }
            else horrorB?.let { it.x = horrorMx + 42f; it.y = horrorMy }
            // csapások: vérfröccsenés + padlófolt (csak súlyos eseményekkel)
            val strikeAt = STRIKE_AT
            if (horrorStrikes < strikeAt.size && remain < strikeAt[horrorStrikes]) {
                horrorStrikes++
                if (severeOn) {
                    val vx = horrorMx + 42f; val vy = horrorMy
                    if (horrorAnimalVictim) animalWound = true else horrorB?.wound = true
                    if (!horrorAnimalAttacker) horrorA?.wound = true
                    repeat(when (qualityLevel) { 0 -> 22; 1 -> 12; 2 -> 8; else -> 5 }) {
                        bloodDrops.add(floatArrayOf(vx, vy - 70f,
                            (rnd.nextFloat() - 0.5f) * 320f, -60f - rnd.nextFloat() * 190f,
                            0.6f + rnd.nextFloat() * 0.7f))
                    }
                    bloodStains.add(floatArrayOf(vx + (rnd.nextFloat() - 0.5f) * 36f,
                        vy + 8f, 34f + rnd.nextFloat() * 22f, 65f, 65f))
                    val stainCap = if (qualityLevel == 0) 14 else 8
                    while (bloodStains.size > stainCap) bloodStains.removeAt(0)
                    while (bloodDrops.size > 90) bloodDrops.removeAt(0)
                }
                if (horrorKill && horrorStrikes >= 2) {
                    if (horrorAnimalVictim) animalDead = true
                    else horrorB?.let { it.collapsed = true }
                }
            }
            if (t > horrorUntil) {
                val victimName = if (horrorAnimalVictim) "a ${ANIMAL_NAMES[animalKind]}"
                                 else horrorB?.name ?: "valaki"
                ghosts.add(floatArrayOf(horrorMx + 42f, horrorMy - 90f, t, 9f))
                if (horrorKill) {
                    toast("👻 $victimName szelleme felszállt a világos kocsma fölé...")
                    if (horrorAnimalVictim) {
                        animalDead = true; animalDeadUntil = t + 5.2f
                    } else horrorB?.let { b ->
                        b.collapsed = true; b.state = 4
                        handler.postDelayed({ guests.remove(b) }, 5200)
                    }
                } else {
                    horrorB?.let { b ->
                        if (b.seat >= 0) { b.state = 1; b.x = seats[b.seat].first; b.y = seats[b.seat].second }
                        say(b, if (severeOn) "Élek... de folyik a vérem! 🩸"
                               else "Élek... de a szellemet láttam! 👻", 3.5f)
                    }
                    if (horrorAnimalVictim) animalY = 620f
                    toast(if (severeOn) "🩸 $victimName életben maradt, de véresen. A csapos felmossa a vért."
                          else "👻 Szellem jelent meg, de $victimName életben maradt.")
                }
                horrorA?.let { a ->
                    if (a.seat >= 0) { a.state = 1; a.x = seats[a.seat].first; a.y = seats[a.seat].second }
                }
                if (bloodStains.isNotEmpty()) toast("🧹 A csapos felmossa a vért a padlóról...")
                horrorA = null; horrorB = null; horrorUntil = 0f
                horrorAnimalAttacker = false; horrorAnimalVictim = false
            }
        }
        if (horrorOn && ghosts.size < 3 && rnd.nextFloat() < dt * 0.03f)
            ghosts.add(floatArrayOf(180f + rnd.nextFloat() * 920f, 320f + rnd.nextFloat() * 200f, t, 8f))
        // --- részeg mód: esés, asztalborulás, éneklés, ölelés, alvás ---
        if (drunkOn && t > nextDrunkAt) {
            nextDrunkAt = t + 5f + rnd.nextFloat() * 7f
            val cand = guests.filter { it.state == 1 && !it.collapsed }
            if (cand.isNotEmpty()) {
                val g = cand[rnd.nextInt(cand.size)]
                when (rnd.nextInt(6)) {
                    0 -> { g.fallUntil = t + 3.5f; say(g, pickLine(DRUNK_LINES)); toast("🥴 ${g.name} elesett, de kel is fel!") }
                    1 -> { tippedTables[rnd.nextInt(tables.size)] = t + 9f
                           say(g, "Hoppá, az asztal felborult! 🥴"); toast("🍺 Felborult egy asztal – a csapos takarít!") }
                    2 -> { say(g, pickLine(DRUNK_LINES)); toast("🍺 Pohár tört el – a csapos takarít!") }
                    3 -> { cand.take(4).forEach { say(it, pickLine(DRUNK_LINES), 4f) }; toast("🎵 Részeg nótázás indult!") }
                    4 -> { val o = cand.firstOrNull { it !== g }
                           if (o != null) { g.hugUntil = t + 4f; o.hugUntil = t + 4f
                               say(g, "Ölelj meg, komám! 🥴"); say(o, "Szeretlek, barátom!") } }
                    else -> { g.sleepUntil = t + 9f; say(g, "Csak pihenek az asztalon... 😴", 3.5f)
                              toast("😴 ${g.name} elaludt az asztalon.") }
                }
            }
        }
        // TV foci
        matchMin = 12 + (t / 6f).toInt() % 78
        if (t > nextGoalAt) {
            if (rnd.nextBoolean()) scoreHome++ else scoreAway++
            nextGoalAt = t + 70f + rnd.nextFloat() * 110f
            guests.filter { it.state == 1 }.take(3).forEach { g ->
                say(g, "GÓÓÓL! 🎉", 3f)
            }
        }
        tickerX -= 65f * dt
        if (tickerX < -2400f) tickerX = W
        // időjárás frissítés félóránként
        if (t > nextWeatherFetch) { nextWeatherFetch = t + 1800f; fetchWeather() }
    }

    private fun toast(msg: String) { showStatus(msg) }

    /**
     * Rövid állapotüzenet (v1.3.6): kis alsó sáv a rádiósáv
     * fölött, legfeljebb 2 sor, a szöveg szükség esetén rövidül.
     * Korábban óriási toast/buborék takarta ki a projektorképet.
     * A MainActivity frissítési üzenetei is ide jönnek.
     */
    fun showStatus(msg: String) {
        val clean = msg.replace(Regex("\\s+"), " ").trim()
        toastText = if (clean.length > 110) clean.take(107) + "…" else clean
        toastUntil = t + 4f
    }

    /** Állapotszöveg tördelése legfeljebb 2 sorra, adott szélességre. */
    private fun statusLines(maxWidth: Float): List<String> {
        textPaint.textSize = 24f
        if (textPaint.measureText(toastText) <= maxWidth) return listOf(toastText)
        val words = toastText.split(" ")
        var line1 = ""; var rest = toastText
        for (w in words) {
            val candidate = if (line1.isEmpty()) w else "$line1 $w"
            if (textPaint.measureText(candidate) > maxWidth) break
            line1 = candidate
            rest = toastText.substring(line1.length).trim()
        }
        if (line1.isEmpty()) line1 = toastText.take(40)
        var line2 = rest
        while (line2.isNotEmpty() && textPaint.measureText(line2) > maxWidth) {
            line2 = line2.dropLast(1)
        }
        if (line2.length < rest.length) line2 = line2.dropLast(1).trimEnd() + "…"
        return listOf(line1, line2).filter { it.isNotEmpty() }
    }

    /** Ismétlés-csökkentés: az utolsó 40 mondatot nem ismétli. */
    private fun pickLine(pool: List<String>): String {
        val fresh = pool.filter { it !in recentLines }
        val chosen = (if (fresh.isEmpty()) pool else fresh)[rnd.nextInt(
            (if (fresh.isEmpty()) pool else fresh).size)]
        recentLines.add(chosen)
        if (recentLines.size > 40) recentLines.removeAt(0)
        return chosen
    }
    private fun say(g: Guest, text: String, secs: Float = 3.5f) {
        if (!bubblesOn || maxBubbles <= 0) return
        g.bubble = text; g.bubbleUntil = t + secs
    }

    private fun fetchWeather() {
        thread {
            try {
                val url = URL("https://api.open-meteo.com/v1/forecast?latitude=47.10&longitude=18.13" +
                    "&current=temperature_2m,weather_code&timezone=Europe%2FBudapest")
                val conn = url.openConnection() as HttpURLConnection
                conn.connectTimeout = 8000; conn.readTimeout = 8000
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val cur = JSONObject(body).getJSONObject("current")
                weatherTemp = cur.getDouble("temperature_2m")
                weatherCode = cur.getInt("weather_code")
                weatherReal = true
            } catch (e: Exception) {
                weatherReal = false // szimulált időjárás marad
            }
        }
    }

    // ================= hang =================
    private fun startAmbience() {
        if (ambience != null) return
        ambience = AmbienceSynth(lowPower = qualityLevel > 0).also { it.start() }
    }
    private fun stopAmbience() { ambience?.stop(); ambience = null }

    /** Állomás választása és indítása (böngészőből, menüből, ◀▶-val). */
    private fun selectStation(idx: Int, announce: Boolean = true) {
        radioIdx = ((idx % stations.size) + stations.size) % stations.size
        radioSkipCount = 0
        saveRadioPrefs()
        if (announce) toast("📻 ${currentStation().name}")
        if (soundOn) startRadio()
    }

    private fun startRadio() {
        val st = currentStation()
        val gen = ++radioGen
        try {
            mediaPlayer?.release()
            radioState = "csatlakozik…"
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setDataSource(st.url)
                setOnPreparedListener {
                    if (gen != radioGen) return@setOnPreparedListener
                    it.start(); radioState = "szól"; radioSkipCount = 0
                    saveRadioPrefs()
                }
                setOnErrorListener { _, _, _ ->
                    if (gen == radioGen) radioFailed(st)
                    true
                }
                prepareAsync()
            }
            // ha 15 mp alatt nem indul (kodek/HTTP/hálózat), továbbugrunk
            handler.postDelayed({
                if (gen == radioGen && radioState == "csatlakozik…") radioFailed(st)
            }, 15000)
        } catch (e: Exception) {
            if (gen == radioGen) radioFailed(st)
        }
    }

    /** Állomás nem indult: érthető jelzés + automatikus továbbugrás. */
    private fun radioFailed(st: Station) {
        radioSkipCount++
        if (radioSkipCount >= RADIO_MAX_SKIP || stations.size < 2) {
            radioState = "nem érhető el"
            radioSkipCount = 0
            toast("📻 Több állomás sem indult el – a kép és a háttérhang megy tovább. " +
                "Válassz másikat a Rádiók böngészése menüben!")
            return
        }
        val next = (radioIdx + 1) % stations.size
        toast("📻 „${st.name}” nem indult el, ugrok a következőre: ${stations[next].name}")
        radioIdx = next
        if (soundOn) startRadio() else radioState = "nem érhető el"
    }

    /** Generált kocsmazaj: szűrt zaj (moraj) + pohárcsörgés. */
    private class AmbienceSynth(private val lowPower: Boolean = false) {
        @Volatile private var alive = false
        private var track: AudioTrack? = null
        private var worker: Thread? = null
        fun start() {
            alive = true
            worker = thread {
                val rate = if (lowPower) 11025 else 22050 // projektoron fél mintavétel
                try {
                    val minBuf = AudioTrack.getMinBufferSize(rate,
                        AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                    // AudioTrack.Builder/AudioFormat.Builder API 23+;
                    // API 21-22-n a régi konstruktor (STREAM_MUSIC).
                    @Suppress("DEPRECATION")
                    val at = if (Build.VERSION.SDK_INT >= 23) {
                        AudioTrack.Builder()
                            .setAudioAttributes(AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                            .setAudioFormat(AudioFormat.Builder()
                                .setSampleRate(rate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                            .setBufferSizeInBytes(maxOf(minBuf, rate))
                            .build()
                    } else {
                        AudioTrack(AudioManager.STREAM_MUSIC, rate,
                            AudioFormat.CHANNEL_OUT_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            maxOf(minBuf, rate), AudioTrack.MODE_STREAM)
                    }
                    track = at; at.play()
                    val rnd = Random(42)
                    var lp = 0.0; var lp2 = 0.0
                    var clinkAt = rate * 2L; var clinkPhase = 0.0; var clinkAmp = 0.0; var clinkFreq = 3200.0
                    var sample = 0L
                    val buf = ShortArray(2048)
                    var murmur = 1.0
                    while (alive) {
                        for (i in buf.indices) {
                            val white = rnd.nextDouble() * 2 - 1
                            lp += 0.04 * (white - lp)
                            lp2 += 0.012 * (lp - lp2)
                            var v = lp2 * 0.55 + lp * 0.10
                            // beszédmoraj hullámzása: sin csak 64 mintánként
                            if (sample % 64L == 0L)
                                murmur = 0.75 + 0.25 * sin(sample * 2 * Math.PI * 0.23 / rate)
                            v *= murmur
                            if (sample >= clinkAt) {
                                clinkAmp = 0.16; clinkPhase = 0.0
                                clinkFreq = 2400.0 + rnd.nextDouble() * 2200
                                clinkAt = sample + (rate * (1.5 + rnd.nextDouble() * 5)).toLong()
                            }
                            if (clinkAmp > 0.001) {
                                clinkPhase += 2 * Math.PI * clinkFreq / rate
                                v += sin(clinkPhase) * clinkAmp
                                clinkAmp *= 0.9993
                            }
                            buf[i] = (v.coerceIn(-1.0, 1.0) * 9000).toInt().toShort()
                            sample++
                        }
                        if (at.write(buf, 0, buf.size) < 0) break
                    }
                    at.stop(); at.release()
                } catch (e: Exception) { /* hang nélkül is megy a kép */ }
            }
        }
        fun stop() { alive = false; try { track?.stop() } catch (e: Exception) {}; worker?.interrupt() }
    }

    // ================= vezérlés =================
    private fun menuItems(): List<String> = listOf(
        "📻 Rádiók böngészése (${stations.size} állomás)",
        "📻 Rádió: ${currentStation().name} ($radioState) – OK: következő",
        if (currentStation().uuid in favoriteUuids) "⭐ Kedvenc állomás – OK: eltávolítás"
            else "☆ Kedvencnek jelölés: ${currentStation().name}",
        if (soundOn) "🔊 Hang: be – OK: némítás" else "🔇 Hang: ki – OK: bekapcsolás",
        if (ambienceOn) "🍺 Háttérzaj: be" else "🍺 Háttérzaj: ki",
        if (bubblesOn && maxBubbles > 0) "💬 Szövegbuborékok: be ($maxBubbles) – OK: ki"
            else "🤫 Szövegbuborékok: ki – OK: be",
        "💬 Buborékok száma: $maxBubbles – OK: +1 (0–12)",
        if (horrorOn) "👻 Horror mód: be – OK: ki" else "👻 Horror mód: ki – OK: be",
        if (drunkOn) "🥴 Részeg mód: be – OK: ki" else "🥴 Részeg mód: ki – OK: be",
        if (severeOn) "🚨 Súlyos események: be – OK: ki" else "🚨 Súlyos események: ki (horror sem öl) – OK: be",
        "⚡ Teljesítmény: ${when (perfMode) { 1 -> "Gyors (projektor)"; 2 -> "Szép"; else -> "Automatikus" }} ($perfLabel) – OK: váltás",
        "🔄 Frissítés ellenőrzése (Drive)",
        "🌐 WebView mód (teljes motor)",
        "🚪 Kilépés"
    )

    private fun saveModePrefs() {
        prefs.edit().putBoolean("bubbles", bubblesOn).putInt("maxBubbles", maxBubbles)
            .putBoolean("horror", horrorOn).putBoolean("drunk", drunkOn).putBoolean("severe", severeOn).apply()
    }

    private fun activateMenu() {
        when (menuSel) {
            0 -> openRadioBrowser()
            1 -> selectStation(radioIdx + 1)
            2 -> toggleFavorite(radioIdx)
            3 -> { soundOn = !soundOn
                   if (soundOn) { if (ambienceOn) startAmbience(); startRadio() }
                   else { stopAmbience(); mediaPlayer?.let { try { it.stop() } catch (e: Exception) {} } } }
            4 -> { ambienceOn = !ambienceOn
                   if (ambienceOn && soundOn) startAmbience() else stopAmbience() }
            5 -> { bubblesOn = !(bubblesOn && maxBubbles > 0)
                   if (bubblesOn && maxBubbles <= 0) maxBubbles = 6
                   if (!bubblesOn) guests.forEach { it.bubbleUntil = 0f }
                   saveModePrefs()
                   toast(if (bubblesOn) "💬 Szövegbuborékok be ($maxBubbles)" else "🤫 Szövegbuborékok ki") }
            6 -> { maxBubbles = (maxBubbles + 1) % 13
                   if (maxBubbles > 0) bubblesOn = true
                   if (maxBubbles <= 0) guests.forEach { it.bubbleUntil = 0f }
                   saveModePrefs(); toast("💬 Egyszerre $maxBubbles buborék") }
            7 -> { horrorOn = !horrorOn; saveModePrefs()
                   if (horrorOn) { nextHorrorAt = t + 4f; if (!animalActive) nextAnimalAt = t + 1f }
                   toast(if (horrorOn) "👻 Horror mód be – világos kocsma, de folyik a vér!" else "🌅 Horror mód ki") }
            8 -> { drunkOn = !drunkOn; saveModePrefs()
                   if (drunkOn) nextDrunkAt = t + 3f
                   toast(if (drunkOn) "🥴 Részeg mód be!" else "☕ Részeg mód ki") }
            9 -> { severeOn = !severeOn; saveModePrefs()
                   toast(if (severeOn) "🚨 Súlyos események be" else "🚨 Súlyos események ki – a horror sem öl") }
            10 -> { perfMode = (perfMode + 1) % 3
                   prefs.edit().putInt("perfMode", perfMode).apply()
                   applyQuality(baseLevelForMode(), announce = false)
                   // háttérzaj újraindítása a profil mintavételével
                   if (ambienceOn && soundOn) { stopAmbience(); startAmbience() }
                   toast("⚡ Teljesítmény: ${when (perfMode) {
                       1 -> "Gyors (projektor)"; 2 -> "Szép"; else -> "Automatikus" }} – $perfLabel") }
            11 -> { menuOpen = false; toast("🔄 Frissítés ellenőrzése a Drive könyvtárban…"); onCheckUpdate() }
            12 -> { stop(); onSwitchToWeb() }
            13 -> { stop(); onExit() }
        }
    }

    // ================= rádióböngésző (1.3.2) =================
    private fun openRadioBrowser() {
        radioBrowserOpen = true
        menuOpen = false
        // a jelenlegi állomás kategóriáján nyíljon, rajta a fókusszal
        rbCat = if (currentStation().cat == "top") 1 else 0
        rbGenre = 0
        val list = filteredStations()
        rbSel = list.indexOf(radioIdx).coerceAtLeast(0)
        rbScroll = (rbSel - RADIO_ROWS / 2).coerceIn(0, maxOf(0, list.size - RADIO_ROWS))
        toast("📻 ${stations.size} állomás – ▲▼ választás, ◀▶ kategória, Menü: műfaj, OK: lejátszás")
    }

    private fun rbMove(delta: Int) {
        val list = filteredStations()
        if (list.isEmpty()) return
        rbSel = (rbSel + delta).coerceIn(0, list.size - 1)
        if (rbSel < rbScroll) rbScroll = rbSel
        if (rbSel >= rbScroll + RADIO_ROWS) rbScroll = rbSel - RADIO_ROWS + 1
    }

    private fun rbSetCat(cat: Int) {
        rbCat = ((cat % RADIO_CATS.size) + RADIO_CATS.size) % RADIO_CATS.size
        rbSel = 0; rbScroll = 0
    }

    private fun rbCycleGenre() {
        rbGenre = (rbGenre + 1) % RADIO_GENRES.size
        if (rbGenre != 0 && RADIO_CATS[rbCat].first == "fav") rbCat = 2 // műfajnál Összes
        rbSel = 0; rbScroll = 0
        toast("🎵 Műfaj: ${RADIO_GENRES[rbGenre].second} (${filteredStations().size} állomás)")
    }

    private fun rbPlaySelected() {
        val list = filteredStations()
        if (list.isEmpty()) { toast("📻 Nincs állomás ebben a nézetben."); return }
        selectStation(list[rbSel.coerceIn(0, list.size - 1)])
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (radioBrowserOpen) {
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> rbMove(-1)
                KeyEvent.KEYCODE_DPAD_DOWN -> rbMove(1)
                KeyEvent.KEYCODE_PAGE_UP -> rbMove(-RADIO_ROWS)
                KeyEvent.KEYCODE_PAGE_DOWN -> rbMove(RADIO_ROWS)
                KeyEvent.KEYCODE_DPAD_LEFT -> rbSetCat(rbCat - 1)
                KeyEvent.KEYCODE_DPAD_RIGHT -> rbSetCat(rbCat + 1)
                KeyEvent.KEYCODE_MENU -> rbCycleGenre()
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> rbPlaySelected()
                KeyEvent.KEYCODE_F, KeyEvent.KEYCODE_BOOKMARK, KeyEvent.KEYCODE_PROG_YELLOW -> {
                    val list = filteredStations()
                    if (list.isNotEmpty()) toggleFavorite(list[rbSel.coerceIn(0, list.size - 1)])
                }
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> {
                    radioBrowserOpen = false; menuOpen = true; menuSel = 0
                }
                else -> return super.onKeyDown(keyCode, event)
            }
            invalidate(); return true
        }
        when (keyCode) {
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                if (!menuOpen) { menuOpen = true; menuSel = 0 } else activateMenu()
                invalidate(); return true
            }
            KeyEvent.KEYCODE_DPAD_UP -> { if (menuOpen) menuSel = (menuSel + menuItems().size - 1) % menuItems().size; invalidate(); return true }
            KeyEvent.KEYCODE_DPAD_DOWN -> { if (menuOpen) menuSel = (menuSel + 1) % menuItems().size; invalidate(); return true }
            KeyEvent.KEYCODE_DPAD_LEFT -> { selectStation(radioIdx - 1); return true }
            KeyEvent.KEYCODE_DPAD_RIGHT -> { selectStation(radioIdx + 1); return true }
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> {
                if (menuOpen) menuOpen = false else { menuOpen = true; menuSel = menuItems().size - 1 }
                invalidate(); return true
            }
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_VOLUME_MUTE -> {
                menuSel = 3; activateMenu(); return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            // belső koordinátára számítás (Magic Remote / egér)
            val s = minOf(width / W, height / H)
            val ox = (width - W * s) / 2; val oy = (height - H * s) / 2
            val ix = (event.x - ox) / s; val iy = (event.y - oy) / s
            when {
                radioBrowserOpen -> {
                    // kategória-fülek
                    for (i in RADIO_CATS.indices) {
                        val x0 = 110f + i * 272f
                        if (ix in x0..x0 + 258f && iy in 108f..152f) { rbSetCat(i); break }
                    }
                    // műfaj-chip: koppintásra következő műfaj
                    if (ix in 110f..520f && iy in 160f..196f) rbCycleGenre()
                    // lista sorai: csillag = kedvenc, sor többi része = lejátszás
                    val list = filteredStations()
                    for (row in 0 until RADIO_ROWS) {
                        val y0 = 204f + row * 40f
                        val pos = rbScroll + row
                        if (pos < list.size && ix in 110f..1170f && iy in y0..y0 + 38f) {
                            rbSel = pos
                            if (ix > 1080f) toggleFavorite(list[pos]) else rbPlaySelected()
                            break
                        }
                    }
                }
                !menuOpen -> { menuOpen = true; menuSel = 0 }
                else -> {
                    val items = menuItems()
                    for (i in items.indices) {
                        val y0 = 118f + i * 39f
                        if (ix in 345f..935f && iy in y0..y0 + 37f) { menuSel = i; activateMenu(); break }
                    }
                }
            }
            invalidate()
        }
        return true
    }

    // ================= rajzolás =================
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val startNs = System.nanoTime()
        try {
            if (frameBitmap == null || bgBitmap == null) applyQuality(qualityLevel, false)
            val fb = frameBitmap!!; val fc = frameCanvas!!
            // statikus háttér csak változáskor renderelődik újra
            val key = "$qualityLevel/$hourCache/$weatherCode/" +
                "${weatherTemp?.toInt()}/$weatherReal"
            if (bgDirty || key != bgKey) {
                bgKey = key; bgDirty = false
                val bc = Canvas(bgBitmap!!)
                bc.scale(PERF_W[qualityLevel] / W, PERF_H[qualityLevel] / H)
                drawStaticBackground(bc)
            }
            // mozgó elemek az előrenderelt háttérre, belső felbontáson
            fc.drawBitmap(bgBitmap!!, 0f, 0f, bitmapPaint)
            fc.save()
            fc.scale(PERF_W[qualityLevel] / W, PERF_H[qualityLevel] / H)
            drawDynamic(fc)
            fc.restore()
            // egyetlen skálázott bitmap a képernyőre
            canvas.drawColor(Color.rgb(58, 36, 20))
            val scale = minOf(width.toFloat() / fb.width, height.toFloat() / fb.height)
            val dw = fb.width * scale; val dh = fb.height * scale
            tmpRect.set((width - dw) / 2, (height - dh) / 2,
                (width + dw) / 2, (height + dh) / 2)
            canvas.drawBitmap(fb, null, tmpRect, bitmapPaint)
        } catch (e: Exception) {
            // watchdog: rajzolási hiba esetén szintet csökkentünk,
            // a következő képkocka már könnyebb profillal készül
            if (qualityLevel < 3) applyQuality(qualityLevel + 1, announce = true)
            canvas.drawColor(Color.rgb(58, 36, 20))
        }
        noteFrameTime((System.nanoTime() - startNs) / 1_000_000f)
    }

    private fun rect(c: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int) {
        paint.color = color; paint.style = Paint.Style.FILL
        c.drawRect(x, y, x + w, y + h, paint)
    }
    private fun circle(c: Canvas, x: Float, y: Float, r: Float, color: Int) {
        paint.color = color; paint.style = Paint.Style.FILL
        c.drawCircle(x, y, r, paint)
    }
    private fun line(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, color: Int, w: Float) {
        paint.color = color; paint.style = Paint.Style.STROKE; paint.strokeWidth = w
        paint.strokeCap = Paint.Cap.ROUND
        c.drawLine(x1, y1, x2, y2, paint)
    }
    private fun text(c: Canvas, str: String, x: Float, y: Float, size: Float, color: Int,
                     align: Paint.Align = Paint.Align.LEFT) {
        textPaint.textSize = size; textPaint.color = color; textPaint.textAlign = align
        c.drawText(str, x, y, textPaint)
    }

    /** Hosszú szöveg illesztése adott szélességbe: először betűzsugorítás,
     *  ha még így sem fér ki, oda-vissza gördülő szöveg (marquee)
     *  vágómaszkkal – semmi nem lóg le, a teljes név olvasható. */
    private fun fittedText(c: Canvas, str: String, cx: Float, y: Float,
                           maxWidth: Float, size: Float, minSize: Float, color: Int) {
        var sz = size
        textPaint.textSize = sz
        while (sz > minSize && textPaint.measureText(str) > maxWidth) {
            sz -= 1f; textPaint.textSize = sz
        }
        val w = textPaint.measureText(str)
        if (w <= maxWidth) {
            text(c, str, cx, y, sz, color, Paint.Align.CENTER); return
        }
        val overflow = w - maxWidth
        val period = overflow / 42f + 2.4f // görgetési sebesség + szünet a végeken
        val phase = (t % (period * 2f)) / period // 0..2 oda-vissza
        val frac = when {
            phase < 0.18f -> 0f
            phase > 1.82f -> 0f
            phase < 1f -> (phase - 0.18f) / 0.64f
            else -> 1f - (phase - 1f) / 0.82f
        }.coerceIn(0f, 1f)
        c.save()
        c.clipRect(cx - maxWidth / 2, y - sz - 6f, cx + maxWidth / 2, y + 8f)
        text(c, str, cx - maxWidth / 2 - overflow * frac, y, sz, color, Paint.Align.LEFT)
        c.restore()
    }

    /** Statikus háttér: csak profil-/óra-/időjárás-változáskor renderelődik
     *  bitmapbe (fal, padló, lámpák, cím, ablak, zenegép-test, polc,
     *  asztalok). Képkockánként egyetlen bitmap-blit. */
    private fun drawStaticBackground(c: Canvas) {
        rect(c, 0f, 0f, W, 470f, Color.rgb(146, 96, 54))
        rect(c, 0f, 0f, W, 120f, Color.rgb(120, 74, 40))
        rect(c, 0f, 470f, W, 250f, Color.rgb(96, 58, 30))
        if (qualityLevel < 2) for (i in 0..10)
            line(c, 0f, 492f + i * 22f, W, 492f + i * 22f, Color.rgb(78, 46, 24), 3f)
        for (x in LAMP_X) {
            line(c, x, 0f, x, 64f, Color.rgb(40, 24, 12), 5f)
            circle(c, x, 84f, 30f, Color.rgb(255, 214, 120))
            circle(c, x, 84f, 17f, Color.rgb(255, 240, 190))
        }
        text(c, "🦒 GIRAFFE PUB", 36f, 58f, 40f, Color.rgb(255, 226, 160))
        text(c, "v1.3.6 · NATÍV MÓD", 38f, 92f, 22f, Color.rgb(255, 240, 210))
        drawWindowStatic(c)
        drawJukeboxStatic(c)
        // italpolc üvegekkel (statikus)
        rect(c, 905f, 168f, 340f, 12f, Color.rgb(70, 42, 20))
        for (i in 0..11) {
            val bx = 918f + i * 27f
            val col = BOTTLE_COLORS[i % BOTTLE_COLORS.size]
            rect(c, bx, 118f, 16f, 50f, col)
            rect(c, bx + 5f, 104f, 6f, 16f, col)
        }
        for ((tx, ty) in tables) drawTable(c, tx, ty, tipped = false)
    }

    /** Mozgó elemek képkockánként: óra, csapadék, TV, csapos+pult,
     *  vendégek, állat, buborékok, alsó sáv, menü. */
    private fun drawDynamic(c: Canvas) {
        // óra: percenként frissülő cache, nincs per-frame formázás
        val minute = System.currentTimeMillis() / 60000L
        if (minute != clockCacheMinute) {
            clockCacheMinute = minute
            val now = Date()
            clockCache = clockFmt.format(now)
            hourCache = clockCache.substringBefore(':').toIntOrNull() ?: 12
        }
        text(c, clockCache, W - 36f, 58f, 40f, Color.rgb(255, 226, 160), Paint.Align.RIGHT)
        text(c, perfLabel, W - 36f, 88f, 19f, Color.rgb(255, 240, 210), Paint.Align.RIGHT)

        drawPrecipitation(c)
        drawTv(c)
        // zenegép kijelzője (a test a statikus háttérben van)
        fittedText(c, currentStation().name, 822f, 324f, 72f, 17f, 11f,
            Color.rgb(140, 255, 190))
        drawBarDynamic(c)

        // felborult asztalok a statikus asztal fölé
        for ((idx, pair) in tables.withIndex()) {
            if ((tippedTables[idx] ?: 0f) > t) drawTable(c, pair.first, pair.second, true)
        }
        drawBloodStains(c)
        guests.sortBy { it.y } // helyben rendezés, allokáció nélkül
        for (g in guests) drawGuest(c, g)
        if (animalActive) drawAnimal(c)
        if (mugActive) {
            rect(c, mugX - 10f, mugY - 14f, 20f, 26f, Color.rgb(245, 200, 90))
            rect(c, mugX - 10f, mugY - 18f, 20f, 8f, Color.WHITE)
        }
        if (bubblesOn && maxBubbles > 0) {
            val bubbleCap = if (qualityLevel == 0) maxBubbles
                            else minOf(maxBubbles, 3)
            var bubbleY = 150f
            var shown = 0
            for (g in guests) {
                if (shown >= bubbleCap) break
                if (g.bubble.isNotEmpty() && t < g.bubbleUntil) {
                    drawBubble(c, g, bubbleY)
                    bubbleY += 54f; shown++
                    if (bubbleY > 430f) break
                }
            }
        }
        drawHorrorOverlay(c)
        for (d in bloodDrops) circle(c, d[0], d[1], 4.5f, Color.rgb(176, 18, 30))
        // alsó sáv: rádió (cache-elt szöveg) + súgó
        rect(c, 0f, H - 46f, W, 46f, Color.argb(210, 30, 18, 8))
        val barKey = "$radioIdx/$radioState/$soundOn"
        if (barKey != radioBarKey) {
            radioBarKey = barKey
            radioBarCache = "📻 ${currentStation().name} · $radioState" +
                (if (soundOn) "" else " · NÉMA")
        }
        fittedText(c, radioBarCache, 330f, H - 15f, 620f, 24f, 15f,
            Color.rgb(255, 236, 200))
        text(c, "OK/Menü: menü · ◀▶: rádió · Vissza: kilépés",
            W - 24f, H - 15f, 22f, Color.rgb(255, 236, 200), Paint.Align.RIGHT)
        if (t < toastUntil && toastText.isNotEmpty()) {
            // Kis alsó állapotsáv (v1.3.6): max 2 sor, a rádiósáv
            // fölött, nem takarja ki a képernyőt.
            val lines = statusLines(W - 96f)
            val barH = if (lines.size > 1) 68f else 42f
            val barY = H - 46f - barH - 8f
            paint.color = Color.argb(225, 40, 24, 10); paint.style = Paint.Style.FILL
            tmpRect.set(24f, barY, W - 24f, barY + barH)
            c.drawRoundRect(tmpRect, 12f, 12f, paint)
            for ((i, line) in lines.withIndex()) {
                text(c, line, W / 2, barY + 29f + i * 28f, 24f,
                    Color.rgb(255, 240, 205), Paint.Align.CENTER)
            }
        }
        if (menuOpen) drawMenu(c)
        if (radioBrowserOpen) drawRadioBrowser(c)
    }

    private fun drawBloodStains(c: Canvas) {
        for (st in bloodStains) {
            val alpha = (235f * (st[3] / st[4])).toInt().coerceIn(0, 235)
            paint.color = Color.argb(alpha, 150, 14, 24); paint.style = Paint.Style.FILL
            tmpRect.set(st[0] - st[2], st[1] - st[2] * 0.3f, st[0] + st[2], st[1] + st[2] * 0.3f); c.drawOval(tmpRect, paint)
            paint.color = Color.argb(alpha, 190, 24, 36)
            tmpRect.set(st[0] - st[2] * 0.6f, st[1] - st[2] * 0.2f,
                st[0] + st[2] * 0.25f, st[1] + st[2] * 0.16f); c.drawOval(tmpRect, paint)
            for (i in 0..6) { // fröccsenési cseppek
                val a = i * 0.9f + st[0] * 0.01f
                circle(c, st[0] + kotlin.math.cos(a) * st[2] * 1.15f,
                    st[1] + sin(a) * st[2] * 0.36f, 4f, Color.argb(alpha, 176, 18, 30))
            }
        }
    }

    private fun drawHorrorOverlay(c: Canvas) {
        // 1.3.1: NINCS sötétítés, vörös lámpa és köd – a kocsma világos
        // marad. Csak a támadás jele és a szellemek rajzolódnak.
        if (horrorUntil > 0f) {
            val icon = when (horrorAttackKind) {
                "knife" -> "🔪"; "mug" -> "🍺"; "chair" -> "🪑"; "cue" -> "🎱"
                "bottle" -> "🍾"; "choke" -> "✋"; "bite" -> "🦷"; "gore" -> "🐐"
                "kick" -> "🐴"; "peck" -> "🐔"; "giraffe-head" -> "🦒"
                "scratch" -> "🐱"; "monkey-hit" -> "🐒"; else -> "🐾"
            }
            val swing = sin(t * 16f) * 16f
            text(c, icon, horrorMx + swing, horrorMy - 118f, 52f, Color.WHITE, Paint.Align.CENTER)
            text(c, "✦", horrorMx + 42f, horrorMy - 128f + sin(t * 14f) * 6f, 30f,
                Color.rgb(255, 215, 106), Paint.Align.CENTER)
            if (severeOn) for (i in 0..7) // vér a levegőben csapáskor
                circle(c, horrorMx + 30f + sin(t * 9f + i * 2.4f) * 42f,
                    horrorMy - 70f + kotlin.math.cos(t * 11f + i) * 30f,
                    5f, Color.rgb(190, 24, 36))
        }
        for (gh in ghosts) { // szellem: világosban is jól látható
            val age = t - gh[2]
            val alpha = (225f * (1f - age / gh[3])).toInt().coerceIn(0, 235)
            val gx = gh[0] + sin(t * 1.7f + gh[2]) * 14f
            val gy = gh[1] - age * 13f + sin(t * 4f + gh[2]) * 6f
            paint.color = Color.argb(alpha, 255, 255, 255); paint.style = Paint.Style.FILL
            tmpPath.reset()
            tmpPath.moveTo(gx - 27f, gy + 34f)
            tmpPath.lineTo(gx - 27f, gy - 20f)
            tmpRect.set(gx - 27f, gy - 62f, gx + 27f, gy - 8f)
            tmpPath.arcTo(tmpRect, 180f, 180f, false)
            tmpPath.lineTo(gx + 27f, gy + 34f)
            for (i in 0..3) tmpPath.quadTo(gx + 20f - i * 14f, gy + 20f, gx + 13f - i * 14f, gy + 34f)
            tmpPath.close()
            c.drawPath(tmpPath, paint)
            paint.color = Color.argb(alpha, 38, 92, 104); paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f; c.drawPath(tmpPath, paint)
            circle(c, gx - 10f, gy - 38f, 5f, Color.argb(alpha, 20, 24, 44))
            circle(c, gx + 10f, gy - 38f, 5f, Color.argb(alpha, 20, 24, 44))
            paint.color = Color.argb(alpha, 20, 24, 44); paint.style = Paint.Style.FILL
            tmpRect.set(gx - 6f, gy - 26f, gx + 6f, gy - 8f); c.drawOval(tmpRect, paint)
        }
    }

    private fun drawWindowStatic(c: Canvas) {
        val x = 60f; val y = 150f; val w = 250f; val h = 210f
        val day = hourCache in 7..19
        val sky = when {
            weatherCode in 51..67 || weatherCode in 80..82 -> Color.rgb(110, 130, 155)
            weatherCode in 71..77 || weatherCode in 85..86 -> Color.rgb(205, 220, 235)
            day -> Color.rgb(140, 195, 240)
            else -> Color.rgb(38, 48, 92)
        }
        rect(c, x - 10f, y - 10f, w + 20f, h + 20f, Color.rgb(70, 42, 20))
        rect(c, x, y, w, h, sky)
        if (day && weatherCode in 0..2) circle(c, x + 195f, y + 48f, 26f, Color.rgb(255, 225, 110))
        if (!day) circle(c, x + 200f, y + 45f, 20f, Color.rgb(240, 240, 220))
        paint.color = Color.rgb(90, 140, 80); paint.style = Paint.Style.FILL
        tmpPath.reset()
        tmpPath.moveTo(x, y + h); tmpPath.lineTo(x, y + 150f)
        tmpPath.quadTo(x + 80f, y + 105f, x + 150f, y + 148f)
        tmpPath.quadTo(x + 205f, y + 120f, x + w, y + 152f)
        tmpPath.lineTo(x + w, y + h); tmpPath.close()
        c.drawPath(tmpPath, paint)
        rect(c, x + 30f, y + 140f, 44f, 34f, Color.rgb(235, 220, 195))
        rect(c, x + 26f, y + 128f, 52f, 14f, Color.rgb(160, 60, 45))
        line(c, x + w / 2, y, x + w / 2, y + h, Color.rgb(70, 42, 20), 8f)
        line(c, x, y + h / 2, x + w, y + h / 2, Color.rgb(70, 42, 20), 8f)
        val label = if (weatherReal && weatherTemp != null)
            "🌦 ${String.format(Locale("hu"), "%.0f", weatherTemp)}°C · Berhida (valós)"
        else "🌦 időjárás (szimulált)"
        text(c, label, x + w / 2, y + h + 34f, 22f, Color.rgb(255, 240, 210), Paint.Align.CENTER)
    }

    private fun drawPrecipitation(c: Canvas) {
        val x = 60f; val y = 150f; val w = 250f; val h = 210f
        val rain = weatherCode in 51..67 || weatherCode in 80..82 || weatherCode >= 95
        val snow = weatherCode in 71..77 || weatherCode in 85..86
        if (!rain && !snow) return
        val count = when (qualityLevel) { 0 -> 36; 1 -> 16; 2 -> 10; else -> 6 }
        if (rain) for (i in 0 until count) {
            val rx = x + ((i * 53 + (t * 260f).toInt()) % w.toInt())
            val ry = y + ((i * 37 + (t * 420f).toInt()) % h.toInt())
            line(c, rx, ry, rx - 5f, ry + 16f, Color.rgb(200, 225, 255), 3f)
        }
        if (snow) for (i in 0 until count) {
            val rx = x + ((i * 61 + (t * 30f).toInt() + (sin(t + i) * 8).toInt()) % w.toInt())
            val ry = y + ((i * 43 + (t * 55f).toInt()) % h.toInt())
            circle(c, rx, ry, 4f, Color.WHITE)
        }
    }

    private fun drawTv(c: Canvas) {
        val x = 390f; val y = 140f; val w = 330f; val h = 205f
        rect(c, x - 12f, y - 12f, w + 24f, h + 24f, Color.rgb(35, 35, 40))
        val newsMode = ((t / 22f).toInt() % 2) == 1
        if (!newsMode) {
            rect(c, x, y, w, h - 38f, Color.rgb(46, 140, 60))
            line(c, x + w / 2, y, x + w / 2, y + h - 38f, Color.WHITE, 3f)
            paint.color = Color.WHITE; paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f
            c.drawCircle(x + w / 2, y + (h - 38f) / 2, 34f, paint)
            for (i in 0..7) {
                val px = x + 30f + (i * 41 + (sin(t * 1.3f + i * 1.7f) * 26f)) % (w - 50f)
                val py = y + 26f + (i * 23) % (h - 90f).toInt()
                circle(c, px, py, 9f, if (i % 2 == 0) Color.rgb(220, 50, 45) else Color.rgb(245, 245, 245))
            }
            circle(c, x + w / 2 + sin(t * 2.1f) * 110f, y + (h - 38f) / 2 + sin(t * 3.3f) * 42f, 8f, Color.WHITE)
            rect(c, x, y, 196f, 34f, Color.argb(200, 0, 0, 0))
            text(c, "⚽ HAZAI $scoreHome–$scoreAway VENDÉG  $matchMin'", x + 10f, y + 25f, 20f, Color.WHITE)
        } else {
            rect(c, x, y, w, h - 38f, Color.rgb(30, 60, 130))
            circle(c, x + 80f, y + 70f, 34f, Color.rgb(241, 194, 125))
            rect(c, x + 42f, y + 104f, 76f, 62f, Color.rgb(60, 60, 90))
            text(c, "HÍRADÓ", x + 140f, y + 66f, 34f, Color.WHITE)
            text(c, NEWS[((t / 22f).toInt()) % NEWS.size].take(26), x + 140f, y + 104f, 20f, Color.rgb(210, 228, 255))
        }
        rect(c, x, y + h - 38f, w, 38f, Color.rgb(170, 30, 30))
        c.save(); c.clipRect(x, y + h - 38f, x + w, y + h)
        text(c, NEWS_TICKER, x + tickerX % 1600f, y + h - 11f, 22f, Color.WHITE)
        text(c, NEWS_TICKER, x + tickerX % 1600f - 1600f, y + h - 11f, 22f, Color.WHITE)
        c.restore()
    }

    private fun drawJukeboxStatic(c: Canvas) {
        val x = 770f; val y = 170f
        paint.color = Color.rgb(150, 40, 90); paint.style = Paint.Style.FILL
        tmpRect.set(x, y, x + 105f, y + 190f); c.drawRoundRect(tmpRect, 48f, 48f, paint)
        paint.color = Color.rgb(255, 190, 60)
        tmpRect.set(x + 12f, y + 14f, x + 93f, y + 120f); c.drawRoundRect(tmpRect, 36f, 36f, paint)
        circle(c, x + 52f, y + 66f, 26f, Color.rgb(40, 30, 50))
        circle(c, x + 52f, y + 66f, 8f, Color.rgb(230, 80, 80))
        rect(c, x + 14f, y + 132f, 77f, 30f, Color.rgb(30, 24, 40))
        for (i in 0..2) circle(c, x + 28f + i * 25f, y + 178f, 7f, JUKE_COLORS[i])
    }

    private fun drawBarDynamic(c: Canvas) {
        // csapos (csak felsőtest, a pult takarja az alsót)
        drawPerson(c, bartenderX, if (horrorUntil > 0f) 382f else 330f, Color.rgb(245, 245, 240), Color.rgb(241, 194, 125),
            Color.rgb(60, 40, 25), hat = false, seated = false, phase = 0f, bartender = true)
        // pult eleje a csapos után rajzolódik
        rect(c, 895f, 330f, 365f, 130f, Color.rgb(110, 66, 34))
        rect(c, 885f, 318f, 385f, 20f, Color.rgb(150, 96, 50))
        if (qualityLevel < 2) for (i in 0..4)
            rect(c, 920f + i * 70f, 352f, 52f, 88f, Color.rgb(92, 54, 28))
        for (i in 0..2) {
            val tx = 960f + i * 90f
            line(c, tx, 318f, tx, 282f, Color.rgb(200, 200, 210), 8f)
            line(c, tx, 282f, tx + 22f, 282f, Color.rgb(200, 200, 210), 8f)
            circle(c, tx, 276f, 8f, Color.rgb(200, 60, 50))
        }
        for (i in 0..3) {
            val mx = 925f + i * 82f
            rect(c, mx, 292f, 20f, 26f, Color.rgb(245, 200, 90))
            rect(c, mx, 286f, 20f, 8f, Color.WHITE)
        }
        text(c, "🍺", 1075f, 300f, 30f, Color.WHITE, Paint.Align.CENTER)
        if (bloodStains.isNotEmpty() && horrorUntil == 0f) {
            line(c, bartenderX + 30f, 268f, bartenderX + 58f, 352f, Color.rgb(138, 90, 43), 6f)
            paint.color = Color.rgb(220, 225, 230); paint.style = Paint.Style.FILL
            tmpRect.set(bartenderX + 34f, 344f, bartenderX + 86f, 368f)
            c.drawOval(tmpRect, paint)
            paint.color = Color.argb(170, 176, 18, 30)
            tmpRect.set(bartenderX + 48f, 350f, bartenderX + 76f, 364f)
            c.drawOval(tmpRect, paint)
        }
    }

    private fun drawTable(c: Canvas, tx: Float, ty: Float, tipped: Boolean = false) {
        if (tipped) { // felborult asztal törött poharakkal
            c.save(); c.translate(tx, ty + 22f); c.rotate(24f)
            paint.color = Color.rgb(196, 60, 55); paint.style = Paint.Style.FILL
            tmpRect.set(-86f, -26f, 86f, 26f); c.drawOval(tmpRect, paint)
            rect(c, -8f, 0f, 16f, 48f, Color.rgb(80, 48, 26))
            c.restore()
            for (i in 0..6) circle(c, tx - 48f + i * 16f, ty + 46f + (i % 3) * 7f, 4f,
                Color.rgb(207, 232, 242))
            return
        }
        if (qualityLevel == 0) {
            paint.color = Color.argb(90, 0, 0, 0); paint.style = Paint.Style.FILL
            tmpRect.set(tx - 82f, ty + 34f, tx + 82f, ty + 62f); c.drawOval(tmpRect, paint)
        }
        rect(c, tx - 8f, ty + 6f, 16f, 44f, Color.rgb(80, 48, 26))
        paint.color = Color.rgb(196, 60, 55); paint.style = Paint.Style.FILL
        tmpRect.set(tx - 86f, ty - 26f, tx + 86f, ty + 26f); c.drawOval(tmpRect, paint)
        paint.color = Color.rgb(240, 235, 225)
        tmpRect.set(tx - 70f, ty - 19f, tx + 70f, ty + 19f); c.drawOval(tmpRect, paint)
        for (i in -1..1) {
            rect(c, tx + i * 42f - 9f, ty - 24f, 18f, 24f, Color.rgb(245, 200, 90))
            rect(c, tx + i * 42f - 9f, ty - 29f, 18f, 7f, Color.WHITE)
        }
    }

    private fun drawPerson(c: Canvas, x: Float, y: Float, shirt: Int, skin: Int, hair: Int,
                           hat: Boolean, seated: Boolean, phase: Float, bartender: Boolean = false) {
        val bob = sin(t * 2.2f + phase) * 2.5f
        val headY = y - 78f + bob
        // lábak (csak álló vendégnél; csaposnál a pult takar)
        if (!seated && !bartender) {
            val step = sin(t * 9f + phase) * 13f
            line(c, x - 6f, y - 6f, x - 10f + step, y + 34f, Color.rgb(52, 58, 92), 13f)
            line(c, x + 6f, y - 6f, x + 10f - step, y + 34f, Color.rgb(52, 58, 92), 13f)
        }
        // törzs
        paint.color = shirt; paint.style = Paint.Style.FILL
        tmpRect.set(x - 27f, y - 56f + bob, x + 27f, y + 2f); c.drawRoundRect(tmpRect, 14f, 14f, paint)
        if (bartender) { // kötény + csokornyakkendő
            rect(c, x - 18f, y - 30f + bob, 36f, 32f, Color.rgb(90, 90, 100))
            circle(c, x, y - 50f + bob, 7f, Color.rgb(180, 30, 40))
        }
        // karok, korsó kézben
        val armSwing = if (seated) sin(t * 1.6f + phase) * 6f else sin(t * 9f + phase) * 12f
        line(c, x - 24f, y - 44f + bob, x - 40f, y - 8f + armSwing, shirt, 13f)
        line(c, x + 24f, y - 44f + bob, x + 42f, y - 16f - armSwing, shirt, 13f)
        circle(c, x - 41f, y - 6f + armSwing, 8f, skin)
        circle(c, x + 43f, y - 14f - armSwing, 8f, skin)
        if (seated || bartender) {
            rect(c, x + 36f, y - 34f - armSwing, 17f, 22f, Color.rgb(245, 200, 90))
            rect(c, x + 36f, y - 39f - armSwing, 17f, 7f, Color.WHITE)
        }
        // fej
        circle(c, x, headY, 24f, skin)
        paint.color = hair; paint.style = Paint.Style.FILL
        tmpRect.set(x - 24f, headY - 25f, x + 24f, headY + 12f); c.drawArc(tmpRect, 180f, 180f, true, paint)
        if (hat) {
            rect(c, x - 30f, headY - 22f, 60f, 8f, Color.rgb(90, 60, 30))
            rect(c, x - 18f, headY - 42f, 36f, 22f, Color.rgb(110, 74, 38))
        }
        circle(c, x - 8f, headY + 1f, 3f, Color.rgb(30, 20, 15))
        circle(c, x + 8f, headY + 1f, 3f, Color.rgb(30, 20, 15))
        paint.color = Color.rgb(150, 70, 50); paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f
        tmpRect.set(x - 9f, headY + 4f, x + 9f, headY + 18f); c.drawArc(tmpRect, 15f, 150f, false, paint)
        circle(c, x - 15f, headY + 9f, 5f, Color.argb(110, 240, 120, 110))
        circle(c, x + 15f, headY + 9f, 5f, Color.argb(110, 240, 120, 110))
    }

    private fun drawGuest(c: Canvas, g: Guest) {
        if (qualityLevel == 0) { // árnyék csak Szép profilban
            paint.color = Color.argb(80, 0, 0, 0); paint.style = Paint.Style.FILL
            tmpRect.set(g.x - 34f, g.y + 26f, g.x + 34f, g.y + 44f); c.drawOval(tmpRect, paint)
        }
        if (g.collapsed || t < g.fallUntil) { // elesett/összeesett vendég a padlón
            paint.color = g.shirt; paint.style = Paint.Style.FILL
            tmpRect.set(g.x - 58f, g.y - 16f, g.x + 30f, g.y + 10f); c.drawRoundRect(tmpRect, 12f, 12f, paint)
            circle(c, g.x - 72f, g.y - 8f, 21f, g.skin)
            line(c, g.x + 26f, g.y - 4f, g.x + 74f, g.y + 4f, Color.rgb(52, 58, 92), 13f)
            line(c, g.x + 24f, g.y + 6f, g.x + 66f, g.y + 16f, Color.rgb(52, 58, 92), 13f)
            if (g.wound) { // vérfolt a ruhán és a test alatt
                paint.color = Color.argb(225, 165, 18, 28); paint.style = Paint.Style.FILL
                tmpRect.set(g.x - 52f, g.y + 2f, g.x + 40f, g.y + 18f); c.drawOval(tmpRect, paint)
                paint.color = Color.rgb(195, 24, 36)
                tmpRect.set(g.x - 24f, g.y - 14f, g.x + 8f, g.y + 4f); c.drawOval(tmpRect, paint)
            }
            for (i in 0..2) text(c, "⭐", g.x - 72f + sin(t * 6f + i * 2.1f) * 30f,
                g.y - 44f, 22f, Color.YELLOW, Paint.Align.CENTER)
            return
        }
        val sway = if (drunkOn) sin(t * 4.5f + g.phase * 3f) * 9f else 0f
        drawPerson(c, g.x + sway, g.y, g.shirt, g.skin, g.hair, g.hat, seated = g.state == 1, phase = g.phase)
        if (g.wound) { // vérfolt a ruhán csepegéssel
            paint.color = Color.rgb(195, 24, 36); paint.style = Paint.Style.FILL
            tmpRect.set(g.x + sway - 12f, g.y - 42f, g.x + sway + 14f, g.y - 18f); c.drawOval(tmpRect, paint)
            line(c, g.x + sway + 4f, g.y - 20f, g.x + sway + 7f, g.y + 4f, Color.rgb(165, 18, 28), 5f)
        }
        if (t < g.hugUntil) text(c, "💗", g.x + sway, g.y - 128f, 28f, Color.WHITE, Paint.Align.CENTER)
        if (t < g.sleepUntil) text(c, "Z z z", g.x + 34f, g.y - 112f, 24f,
            Color.rgb(207, 228, 255), Paint.Align.CENTER)
        if (g.state == 3) { // csillagok verekedéskor
            for (i in 0..2) {
                val a = t * 6f + i * 2.1f
                text(c, "⭐", g.x + sin(a) * 34f, g.y - 118f + abs(sin(a * 2)) * -10f,
                    24f, Color.YELLOW, Paint.Align.CENTER)
            }
        }
    }

    private fun drawAnimal(c: Canvas) {
        val y = animalY + if (animalDead) 0f else sin(t * 10f) * 3f
        val body = when (animalKind) {
            0 -> Color.rgb(240, 150, 60); 1 -> Color.rgb(150, 105, 65)
            2 -> Color.rgb(235, 230, 220); 3 -> Color.rgb(245, 240, 230)
            4 -> Color.rgb(120, 78, 45); 5 -> Color.rgb(45, 50, 70)
            else -> Color.rgb(227, 185, 89)
        }
        if (animalDead) { // elpusztult állat vérfolttal
            paint.color = Color.argb(225, 165, 18, 28); paint.style = Paint.Style.FILL
            tmpRect.set(animalX - 58f, y - 6f, animalX + 62f, y + 18f); c.drawOval(tmpRect, paint)
            paint.color = body
            tmpRect.set(animalX - 46f, y - 30f, animalX + 40f, y + 2f); c.drawOval(tmpRect, paint)
            circle(c, animalX + 48f, y - 18f, 19f, body)
            for (dx in DEAD_LEG_DX)
                line(c, animalX + dx, y - 24f, animalX + dx + 6f, y - 58f, body, 9f)
            paint.color = Color.rgb(195, 24, 36)
            tmpRect.set(animalX - 22f, y - 26f, animalX + 18f, y - 4f); c.drawOval(tmpRect, paint)
            line(c, animalX + 42f, y - 24f, animalX + 54f, y - 12f, Color.BLACK, 4f)
            line(c, animalX + 54f, y - 24f, animalX + 42f, y - 12f, Color.BLACK, 4f)
            return
        }
        paint.color = body; paint.style = Paint.Style.FILL
        val big = animalKind == 4 || animalKind == 6
        tmpRect.set(animalX - 42f, y - 42f, animalX + 42f, y - 4f); c.drawOval(tmpRect, paint)
        if (animalKind == 6) rect(c, animalX + 28f, y - 104f, 17f, 66f, body) // zsiráfnyak
        circle(c, animalX + 46f, y - if (animalKind == 6) 108f else 48f, 20f, body)
        if (animalKind == 5) { // pingvin hasa
            paint.color = Color.WHITE
            tmpRect.set(animalX - 24f, y - 40f, animalX + 28f, y - 6f); c.drawOval(tmpRect, paint)
        }
        for (dx in LEG_DX)
            line(c, animalX + dx, y - 8f, animalX + dx + sin(t * 12f + dx) * 6f,
                y + if (big) 30f else 22f, body, 9f)
        line(c, animalX - 40f, y - 38f, animalX - 62f, y - 62f + sin(t * 7f) * 8f, body, 8f)
        circle(c, animalX + 53f, y - if (animalKind == 6) 112f else 52f, 3.5f, Color.BLACK)
        if (animalKind == 3 || animalKind == 5) { // csőr
            paint.color = Color.rgb(232, 161, 58)
            tmpPath.reset()
            tmpPath.moveTo(animalX + 62f, y - 52f); tmpPath.lineTo(animalX + 84f, y - 45f)
            tmpPath.lineTo(animalX + 62f, y - 38f); tmpPath.close(); c.drawPath(tmpPath, paint)
        }
        if (animalKind == 0) { // macskafül
            paint.color = body
            tmpPath.reset()
            tmpPath.moveTo(animalX + 32f, y - 62f); tmpPath.lineTo(animalX + 38f, y - 80f); tmpPath.lineTo(animalX + 46f, y - 64f); tmpPath.close()
            c.drawPath(tmpPath, paint)
        }
        if (animalKind == 2) { // kecskeszarv
            line(c, animalX + 38f, y - 64f, animalX + 26f, y - 86f, Color.rgb(190, 175, 150), 6f)
            line(c, animalX + 50f, y - 66f, animalX + 42f, y - 88f, Color.rgb(190, 175, 150), 6f)
        }
        if (animalWound) { // vérfolt az állaton
            paint.color = Color.rgb(195, 24, 36); paint.style = Paint.Style.FILL
            tmpRect.set(animalX - 18f, y - 40f, animalX + 20f, y - 14f); c.drawOval(tmpRect, paint)
            line(c, animalX + 2f, y - 16f, animalX + 5f, y + 8f, Color.rgb(165, 18, 28), 5f)
        }
    }

    private fun drawBubble(c: Canvas, g: Guest, slotY: Float) {
        textPaint.textSize = 23f
        val label = "${g.name}: ${g.bubble}"
        val w = textPaint.measureText(label) + 30f
        val bx = (g.x - w / 2).coerceIn(12f, W - w - 12f)
        val by = minOf(g.y - 168f, slotY).coerceAtLeast(118f)
        paint.color = Color.argb(238, 255, 252, 240); paint.style = Paint.Style.FILL
        tmpRect.set(bx, by, bx + w, by + 42f); c.drawRoundRect(tmpRect, 14f, 14f, paint)
        tmpPath.reset()
        tmpPath.moveTo(g.x - 8f, by + 40f); tmpPath.lineTo(g.x + 8f, by + 40f)
        tmpPath.lineTo(g.x, by + 58f); tmpPath.close()
        c.drawPath(tmpPath, paint)
        text(c, label, bx + w / 2, by + 30f, 23f, Color.rgb(45, 30, 18), Paint.Align.CENTER)
    }

    private fun drawMenu(c: Canvas) {
        rect(c, 0f, 0f, W, H, Color.argb(150, 15, 8, 4))
        paint.color = Color.rgb(52, 32, 18); paint.style = Paint.Style.FILL
        tmpRect.set(320f, 52f, 960f, 692f); c.drawRoundRect(tmpRect, 24f, 24f, paint)
        paint.color = Color.rgb(255, 205, 110); paint.style = Paint.Style.STROKE; paint.strokeWidth = 4f
        tmpRect.set(320f, 52f, 960f, 692f); c.drawRoundRect(tmpRect, 24f, 24f, paint)
        text(c, "🦒 GIRAFFE PUB – MENÜ", W / 2, 106f, 34f, Color.rgb(255, 226, 160), Paint.Align.CENTER)
        val items = menuItems()
        for (i in items.indices) {
            val y0 = 118f + i * 39f
            if (i == menuSel) {
                paint.color = Color.rgb(255, 190, 70); paint.style = Paint.Style.FILL
                tmpRect.set(345f, y0, 935f, y0 + 37f); c.drawRoundRect(tmpRect, 14f, 14f, paint)
                fittedText(c, items[i], W / 2, y0 + 27f, 570f, 22f, 15f, Color.rgb(45, 26, 10))
            } else {
                fittedText(c, items[i], W / 2, y0 + 27f, 570f, 22f, 15f, Color.rgb(255, 240, 215))
            }
        }
    }

    /** Rádióböngésző: 624 állomás kategóriával, műfajjal, kedvencekkel. */
    private fun drawRadioBrowser(c: Canvas) {
        rect(c, 0f, 0f, W, H, Color.argb(175, 15, 8, 4))
        paint.color = Color.rgb(46, 30, 18); paint.style = Paint.Style.FILL
        tmpRect.set(90f, 40f, 1190f, 692f); c.drawRoundRect(tmpRect, 24f, 24f, paint)
        paint.color = Color.rgb(255, 205, 110); paint.style = Paint.Style.STROKE; paint.strokeWidth = 4f
        tmpRect.set(90f, 40f, 1190f, 692f); c.drawRoundRect(tmpRect, 24f, 24f, paint)
        val list = filteredStations()
        text(c, "📻 Rádiók böngészése – ${stations.size} állomás", 110f, 92f, 34f,
            Color.rgb(255, 226, 160))
        text(c, "${list.size} látszik", 1170f, 92f, 24f, Color.rgb(255, 240, 215), Paint.Align.RIGHT)
        // kategória-fülek
        for (i in RADIO_CATS.indices) {
            val x0 = 110f + i * 272f
            val count = when (RADIO_CATS[i].first) {
                "hu" -> huCount
                "top" -> topCount
                "fav" -> favoriteUuids.size
                else -> stations.size
            }
            paint.style = Paint.Style.FILL
            paint.color = if (i == rbCat) Color.rgb(255, 190, 70) else Color.rgb(80, 54, 32)
            tmpRect.set(x0, 108f, x0 + 258f, 152f); c.drawRoundRect(tmpRect, 14f, 14f, paint)
            if (i == rbCat) {
                paint.color = Color.WHITE; paint.style = Paint.Style.STROKE; paint.strokeWidth = 4f
                tmpRect.set(x0, 108f, x0 + 258f, 152f); c.drawRoundRect(tmpRect, 14f, 14f, paint)
            }
            text(c, "${RADIO_CATS[i].second} ($count)", x0 + 129f, 138f, 24f,
                if (i == rbCat) Color.rgb(45, 26, 10) else Color.rgb(255, 240, 215),
                Paint.Align.CENTER)
        }
        // műfaj-chip
        paint.style = Paint.Style.FILL; paint.color = Color.rgb(80, 54, 32)
        tmpRect.set(110f, 160f, 520f, 196f); c.drawRoundRect(tmpRect, 14f, 14f, paint)
        text(c, "🎵 Műfaj: ${RADIO_GENRES[rbGenre].second}  (Menü: váltás)", 128f, 186f, 22f,
            Color.rgb(255, 240, 215))
        fittedText(c, "▶ Most szól: ${currentStation().name} · $radioState",
            860f, 186f, 600f, 22f, 14f, Color.rgb(170, 255, 195))
        // lista
        if (list.isEmpty()) {
            text(c, if (RADIO_CATS[rbCat].first == "fav")
                    "Még nincs kedvenc állomásod. Jelölj meg egyet a ⭐ gombbal vagy az F billentyűvel!"
                 else "Nincs állomás ebben a nézetben.",
                W / 2, 420f, 26f, Color.rgb(255, 240, 215), Paint.Align.CENTER)
        }
        for (row in 0 until RADIO_ROWS) {
            val pos = rbScroll + row
            if (pos >= list.size) break
            val idx = list[pos]
            val st = stations[idx]
            val y0 = 204f + row * 40f
            val selected = pos == rbSel
            if (selected) { // erős fókuszkeret
                paint.style = Paint.Style.FILL; paint.color = Color.rgb(255, 190, 70)
                tmpRect.set(104f, y0 - 2f, 1176f, y0 + 38f); c.drawRoundRect(tmpRect, 12f, 12f, paint)
                paint.color = Color.WHITE; paint.style = Paint.Style.STROKE; paint.strokeWidth = 4f
                tmpRect.set(104f, y0 - 2f, 1176f, y0 + 38f); c.drawRoundRect(tmpRect, 12f, 12f, paint)
            } else if (row % 2 == 0) {
                paint.style = Paint.Style.FILL; paint.color = Color.argb(60, 255, 235, 200)
                tmpRect.set(104f, y0 - 2f, 1176f, y0 + 38f); c.drawRoundRect(tmpRect, 12f, 12f, paint)
            }
            val fg = if (selected) Color.rgb(45, 26, 10) else Color.rgb(255, 240, 215)
            val metaColor = if (selected) Color.rgb(90, 60, 30) else Color.rgb(215, 195, 165)
            text(c, if (idx == radioIdx) "▶" else "${pos + 1}.", 126f, y0 + 27f, 21f, fg)
            fittedText(c, st.name, 470f, y0 + 27f, 560f, 24f, 14f, fg)
            fittedText(c, st.meta, 920f, y0 + 27f, 300f, 19f, 12f, metaColor)
            text(c, if (st.uuid in favoriteUuids) "⭐" else "☆", 1128f, y0 + 28f, 26f, fg,
                Paint.Align.CENTER)
        }
        // görgetősáv
        if (list.size > RADIO_ROWS) {
            val trackY = 204f; val trackH = RADIO_ROWS * 40f
            paint.style = Paint.Style.FILL; paint.color = Color.argb(90, 255, 235, 200)
            tmpRect.set(1180f, trackY, 1188f, trackY + trackH); c.drawRoundRect(tmpRect, 4f, 4f, paint)
            val thumbH = trackH * RADIO_ROWS / list.size
            val thumbY = trackY + (trackH - thumbH) * rbScroll /
                maxOf(1, list.size - RADIO_ROWS)
            paint.color = Color.rgb(255, 190, 70)
            tmpRect.set(1179f, thumbY, 1189f, thumbY + thumbH); c.drawRoundRect(tmpRect, 5f, 5f, paint)
        }
        text(c, "▲▼ választás · ◀▶ kategória · Menü: műfaj · OK: lejátszás · F/⭐: kedvenc · Vissza: menü",
            W / 2, 676f, 21f, Color.rgb(255, 236, 200), Paint.Align.CENTER)
    }
}
