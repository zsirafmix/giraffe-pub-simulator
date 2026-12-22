package hu.giraffeland.pubsimulator

import java.net.URLEncoder
import java.security.MessageDigest

/**
 * ============================================================
 * DRIVE-ALAPÚ FRISSÍTÉS – KONFIGURÁCIÓ
 * ============================================================
 * A frissítés elsődleges forrása a Google Drive-on lévő,
 * nyilvános linkkel elérhető version.json fájl.
 *
 * A főagent teendője kiadáskor:
 *  1. Feltölti a version.json-t a Drive-ra, megosztja
 *     „a link birtokában bárki megtekintheti” beállítással.
 *  2. A fájl azonosítóját (a Drive-link /file/d/<AZONOSÍTÓ>/ része)
 *     beírja az alábbi DRIVE_VERSION_JSON_FILE_ID konstansba,
 *     majd újraépíti az APK-t. (Az azonosító a Beállításokban
 *     futásidőben is megadható, újraépítés nélkül.)
 *  3. Feltölti az APK-t a Drive-ra, nyilvánosan megosztja, és a
 *     version.json apkUrl mezőjébe a közvetlen letöltési linket írja:
 *     https://drive.google.com/uc?export=download&id=<APK_FÁJL_AZONOSÍTÓ>
 *     A version.json tartalmát ugyanazon a fájlon frissíti
 *     (fájlcsere), így az azonosítója nem változik.
 *
 * Ha a DRIVE_VERSION_JSON_FILE_ID üres, az app tartalékként a
 * GitHub Pages version.json-t használja.
 *
 * Drive-mappa (Oli jehudicska fiókja, v1.3.3-tól ez az elsődleges
 * frissítési forrás, a menü „🔄 Frissítés ellenőrzése” gombja ezt nézi):
 *   azonosító: 13DCJxdJh-tr5tEqPxQXihb5O0HxwD0mu
 *   link: https://drive.google.com/drive/folders/13DCJxdJh-tr5tEqPxQXihb5O0HxwD0mu
 * A mappa nyilvános listáját (embeddedfolderview) olvassuk: a benne
 * lévő version.json-t és a legújabb APK fájlnevét (pl.
 * giraffe.pub.simulator.v1.3.3.apk). Így elég az új APK-t feltölteni
 * a mappába, a version.json frissítése nem kötelező, de ajánlott
 * (méret + SHA-256 ellenőrzéshez). A mappának és a fájloknak
 * „a link birtokában bárki megtekintheti” megosztásúnak kell lenniük.
 * Ha a Drive nem érhető el, tartalék a GitHub Pages version.json.
 * v1.3.6: ha a Drive version.json régi/helyőrző, vagy a Drive
 * letöltés HTML-oldalt ad APK helyett (pl. vírusellenőrzési
 * „Download anyway” űrlap), az app automatikusan a GitHub
 * Release letöltésre esik vissza; hiba csak akkor jelenik meg,
 * ha minden forrás sikertelen.
 */
object UpdateConfig {
    /** Drive version.json fájlazonosító. Üres = GitHub Pages tartalék. */
    const val DRIVE_VERSION_JSON_FILE_ID: String = ""

    /** Oli Drive könyvtára (jehudicska fiók) – elsődleges forrás. */
    const val DRIVE_FOLDER_ID: String = "13DCJxdJh-tr5tEqPxQXihb5O0HxwD0mu"
    const val DRIVE_FOLDER_URL: String =
        "https://drive.google.com/drive/folders/13DCJxdJh-tr5tEqPxQXihb5O0HxwD0mu"

    /** A mappa nyilvános listája (embeddedfolderview). */
    fun driveFolderListUrl(folderId: String = DRIVE_FOLDER_ID): String =
        "https://drive.google.com/embeddedfolderview?id=${folderId.trim()}#list"

    /** Tartalék frissítési forrás, ha a Drive nem érhető el. */
    const val FALLBACK_VERSION_JSON_URL: String =
        "https://zsirafmix.github.io/giraffe-pub-simulator/version.json"

    /** Drive közvetlen letöltési link fájlazonosítóból. */
    fun driveDirectUrl(fileId: String): String =
        "https://drive.google.com/uc?export=download&id=${fileId.trim()}"
}

/** A version.json feldolgozott tartalma. */
data class VersionInfo(
    val version: String,
    val versionCode: Int,
    val changelog: String,
    val apkUrl: String,
    val apkSize: Long,
    val sha256: String
)

/**
 * Tiszta, Android-független frissítési logika (egységtesztelhető).
 * A version.json lapos szerkezetű, ezért könnyűsúlyú mezőkinyerést használunk.
 */
object UpdateLogic {

    private fun stringField(json: String, name: String): String {
        val m = Regex("\"$name\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").find(json) ?: return ""
        return m.groupValues[1]
            .replace("\\\"", "\"").replace("\\n", "\n")
            .replace("\\/", "/").replace("\\\\", "\\")
    }

    private fun longField(json: String, name: String): Long {
        val m = Regex("\"$name\"\\s*:\\s*(-?\\d+)").find(json) ?: return 0L
        return m.groupValues[1].toLongOrNull() ?: 0L
    }

    /** version.json szöveg feldolgozása; hibás/üres tartalomra null. */
    fun parseVersionJson(json: String): VersionInfo? {
        val text = json.trim()
        if (!text.startsWith("{")) return null
        val version = stringField(text, "version").ifBlank { stringField(text, "latestVersion") }
        val code = longField(text, "versionCode").toInt()
        if (version.isBlank() && code <= 0) return null
        return VersionInfo(
            version = version,
            versionCode = code,
            changelog = stringField(text, "changelog").ifBlank { stringField(text, "notes") },
            apkUrl = stringField(text, "apkUrl"),
            apkSize = longField(text, "apkSize"),
            sha256 = stringField(text, "sha256").lowercase()
        )
    }

    /** Verziószöveg összehasonlítása (1.0.10 > 1.0.9). Negatív/0/pozitív. */
    fun compareVersions(a: String, b: String): Int {
        fun parts(v: String) = v.trim().trimStart('v', 'V')
            .split('.', '-', '_').map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val pa = parts(a); val pb = parts(b)
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val d = (pa.getOrElse(i) { 0 }) - (pb.getOrElse(i) { 0 })
            if (d != 0) return d
        }
        return 0
    }

    /** Újabb-e a távoli verzió? Elsődleges a versionCode, tartalék a verziószöveg. */
    fun isNewer(currentCode: Int, currentVersion: String, remote: VersionInfo): Boolean {
        if (remote.versionCode > 0 && currentCode > 0) return remote.versionCode > currentCode
        if (remote.version.isNotBlank() && currentVersion.isNotBlank())
            return compareVersions(remote.version, currentVersion) > 0
        return false
    }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    /** Hash egyezés; üres elvárt hash esetén nincs ellenőrzés (true). */
    fun hashMatches(actualHex: String, expectedHex: String): Boolean =
        expectedHex.isBlank() || actualHex.equals(expectedHex.trim(), ignoreCase = true)

    /**
     * Forrásválasztás: futásidejű Drive-azonosító > beépített Drive-azonosító
     * > egyéni URL > GitHub Pages tartalék. Visszaadja az URL-t és a forrás nevét.
     */
    fun resolveSource(runtimeDriveId: String, customUrl: String): Pair<String, String> {
        val runtime = runtimeDriveId.trim()
        if (runtime.isNotBlank()) return UpdateConfig.driveDirectUrl(runtime) to "Google Drive"
        if (UpdateConfig.DRIVE_VERSION_JSON_FILE_ID.isNotBlank())
            return UpdateConfig.driveDirectUrl(UpdateConfig.DRIVE_VERSION_JSON_FILE_ID) to "Google Drive"
        val custom = customUrl.trim()
        if (custom.isNotBlank()) return custom to "egyéni cím"
        return UpdateConfig.FALLBACK_VERSION_JSON_URL to "GitHub Pages (tartalék)"
    }

    /**
     * Törlendő-e a letöltött APK? Telepítés indítása után, megszakításkor,
     * engedélymegtagadáskor és minden induláskor igen – a letöltött fájl
     * nem maradhat a készüléken. Csak engedélyre várva tartjuk meg.
     */
    fun shouldDeleteDownload(installLaunched: Boolean, awaitingPermission: Boolean, appStarting: Boolean): Boolean =
        appStarting || (installLaunched && !awaitingPermission)

    /** Egy fájl a Drive mappa nyilvános listájából. */
    data class DriveEntry(val name: String, val fileId: String, val version: String)

    /** Verzió kinyerése fájlnévből: giraffe.pub.simulator.v1.3.3.apk -> 1.3.3 */
    fun versionFromFileName(name: String): String {
        val m = Regex("""(?i)v?(\d+\.\d+(?:\.\d+)?)""").find(name) ?: return ""
        return m.groupValues[1]
    }

    /**
     * embeddedfolderview HTML feldolgozása: minden flip-entry blokkban
     * file/d/<azonosító> link és flip-entry-title fájlnév van.
     */
    fun parseDriveFolder(html: String): List<DriveEntry> {
        val entries = mutableListOf<DriveEntry>()
        val blocks = html.split("flip-entry\" id=\"entry-")
        for (block in blocks.drop(1)) {
            val id = block.substringBefore('"').trim()
            if (id.isBlank() || id.contains(' ') || id.length < 10) continue
            val title = Regex("""flip-entry-title">([^<]+)</div>""").find(block)
                ?.groupValues?.get(1)?.trim() ?: continue
            val name = title.replace("&amp;", "&").replace("&#39;", "'")
            entries.add(DriveEntry(name, id, versionFromFileName(name)))
        }
        return entries
    }

    /** A mappában lévő legújabb APK bejegyzés (verzió szerint), vagy null. */
    fun newestApkEntry(entries: List<DriveEntry>): DriveEntry? =
        entries.filter { it.name.lowercase().endsWith(".apk") && it.version.isNotBlank() }
            .maxWithOrNull { a, b -> compareVersions(a.version, b.version) }

    /** A mappában lévő version.json bejegyzés, vagy null. */
    fun versionJsonEntry(entries: List<DriveEntry>): DriveEntry? =
        entries.firstOrNull { it.name.equals("version.json", ignoreCase = true) }


    /** Érvényes, letölthető APK-cím? Helyőrző/üres/nem http = nem. */
    fun isUsableApkUrl(url: String): Boolean {
        val u = url.trim()
        if (!u.startsWith("https://") && !u.startsWith("http://")) return false
        val low = u.lowercase()
        return !low.contains("csereld") && !low.contains("placeholder") &&
            !low.contains("pelda") && !low.contains("example.")
    }

    /**
     * Frissítési jelöltek sorrendben (v1.3.6): csak a jelenleginél
     * újabb, érvényes APK-című források; frissebb verzió elöl,
     * azonos verziónál a Drive az első, a GitHub a tartalék.
     * Így a Drive régi/helyőrző version.json-ja nem állítja meg a
     * frissítést: a GitHub jelölt kerül előre, letöltési hibánál
     * pedig a következő jelölt próbálkozik.
     */
    fun updateCandidates(
        drive: VersionInfo?, github: VersionInfo?,
        currentCode: Int, currentVersion: String
    ): List<VersionInfo> {
        val all = listOfNotNull(drive, github)
            .filter { isUsableApkUrl(it.apkUrl) && isNewer(currentCode, currentVersion, it) }
            .distinctBy { it.apkUrl }
        return all.sortedWith { a, b ->
            val byVersion = compareVersions(b.version, a.version)
            if (byVersion != 0) byVersion
            else (if (a === drive) 0 else 1) - (if (b === drive) 0 else 1)
        }
    }

    /**
     * Drive vírusellenőrzési oldal („Download anyway”) űrlapjának
     * feldolgozása: a form action + hidden mezők (id, export,
     * confirm=t, uuid) alapján a valódi letöltési URL.
     * A régi kód csak „confirm=...” szöveget keresett, a hidden
     * mezős űrlapot nem találta, ezért HTML-t kapott APK helyett.
     */
    fun driveDownloadFormUrl(html: String): String? {
        val form = Regex(
            """<form[^>]*id=["']download-form["'][^>]*action=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE).find(html)
            ?: Regex("""<form[^>]*action=["']([^"']*drive\.usercontent[^"']*)["']""",
                RegexOption.IGNORE_CASE).find(html)
            ?: return null
        val action = form.groupValues[1].replace("&amp;", "&")
        val fields = mutableListOf<Pair<String, String>>()
        for (m in Regex(
            """<input[^>]*type=["']hidden["'][^>]*>""",
            RegexOption.IGNORE_CASE).findAll(html)) {
            val tag = m.value
            val name = Regex("""name=["']([^"']+)["']""").find(tag)?.groupValues?.get(1)
            val value = Regex("""value=["']([^"']*)["']""").find(tag)?.groupValues?.get(1)
            if (!name.isNullOrBlank() && value != null) fields.add(name to value)
        }
        if (fields.none { it.first == "id" }) return null
        val query = fields.joinToString("&") { (k, v) ->
            URLEncoder.encode(k, "UTF-8") + "=" + URLEncoder.encode(v, "UTF-8")
        }
        return action + (if (action.contains("?")) "&" else "?") + query
    }

    /** APK-fájl eleje (ZIP/PK jel)? HTML hibaoldalra false. */
    fun looksLikeApk(head: ByteArray): Boolean =
        head.size >= 4 && head[0] == 0x50.toByte() && head[1] == 0x4B.toByte() &&
            (head[2] == 3.toByte() || head[2] == 5.toByte() || head[2] == 7.toByte())

    /**
     * A Drive mappából származó frissítési információ összeállítása:
     * a version.json (ha van és érvényes) és a legújabb APK fájlnév
     * közül a frissebb nyer; az APK letöltési linkje a mappabeli
     * fájlra mutat, ha a version.json linkje hiányos/helyőrzős.
     */
    fun infoFromDriveFolder(entries: List<DriveEntry>, versionJsonText: String?): VersionInfo? {
        val apk = newestApkEntry(entries)
        val fromJson = versionJsonText?.let { parseVersionJson(it) }
        val jsonUsable = fromJson != null && isUsableApkUrl(fromJson.apkUrl)
        if (apk == null) return if (jsonUsable) fromJson else null
        val apkInfo = VersionInfo(
            version = apk.version, versionCode = 0,
            changelog = "Új verzió a Google Drive könyvtárból: ${apk.name}",
            apkUrl = UpdateConfig.driveDirectUrl(apk.fileId),
            apkSize = 0, sha256 = ""
        )
        if (fromJson == null) return apkInfo
        val jsonNewer = compareVersions(fromJson.version, apk.version) >= 0
        return when {
            jsonNewer && jsonUsable -> fromJson
            jsonNewer -> fromJson.copy(apkUrl = apkInfo.apkUrl)
            else -> apkInfo.copy(
                changelog = fromJson.changelog.ifBlank { apkInfo.changelog })
        }
    }
}
