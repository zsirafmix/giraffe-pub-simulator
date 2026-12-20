package hu.giraffeland.pubsimulator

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
 * Drive-mappa: „GIRAFFE PUB SIMULATOR”
 *   azonosító: 1ONJNTQgKG3RJj8WUikLGgbloUXThSPOG
 *   link: https://drive.google.com/drive/folders/1ONJNTQgKG3RJj8WUikLGgbloUXThSPOG
 * A version.json és az APK ebbe a mappába kerül, linkkel elérhető
 * megosztással. (A v1.0.2 APK azonosítója: 1doXECaKLXwk13KukWT6Qc6W9OxfOuVtV)
 */
object UpdateConfig {
    /** Drive version.json fájlazonosító. Üres = GitHub Pages tartalék. */
    const val DRIVE_VERSION_JSON_FILE_ID: String = ""

    /** Tartalék frissítési forrás, ha nincs Drive-azonosító. */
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
}
