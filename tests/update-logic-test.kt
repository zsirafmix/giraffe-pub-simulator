// Drive-frissítés natív logika teszt (v1.0.3).
// Futtatás: UpdateLogic.kt-val együtt fordítva, main belépési ponttal.
// Várt kimenet: KOTLIN_UPDATE_LOGIC_OK
import hu.giraffeland.pubsimulator.UpdateLogic
import hu.giraffeland.pubsimulator.UpdateConfig
fun check(c: Boolean, m: String) { if (!c) { println("FAIL: $m"); kotlin.system.exitProcess(1) } }
fun main() {
    val info = UpdateLogic.parseVersionJson(
        """{"version":"1.0.4","versionCode":5,"changelog":"Új \"dolog\"","apkUrl":"https://drive.google.com/uc?export=download&id=ABC","apkSize":4370430,"sha256":"AB12"}""")
    check(info != null && info.versionCode == 5 && info.apkSize == 4370430L && info.sha256 == "ab12", "parse")
    check(UpdateLogic.parseVersionJson("<html>Drive</html>") == null, "html null")
    check(UpdateLogic.parseVersionJson("{}") == null, "empty null")
    check(UpdateLogic.isNewer(4, "1.0.3", info!!), "newer code")
    check(!UpdateLogic.isNewer(5, "1.0.4", info), "same code")
    check(UpdateLogic.compareVersions("1.0.10", "1.0.9") > 0, "compare")
    val h = UpdateLogic.sha256Hex("abc".toByteArray())
    check(h == "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", "sha256 abc: $h")
    check(UpdateLogic.hashMatches(h, h.uppercase()), "hash match case")
    check(!UpdateLogic.hashMatches(h, "00"), "hash mismatch")
    check(UpdateLogic.hashMatches(h, ""), "hash empty ok")
    check(UpdateLogic.resolveSource("FID", "https://x.hu/v.json").first ==
        "https://drive.google.com/uc?export=download&id=FID", "drive source")
    check(UpdateLogic.resolveSource("", "https://x.hu/v.json").first == "https://x.hu/v.json", "custom source")
    check(UpdateLogic.resolveSource("", "").first == UpdateConfig.FALLBACK_VERSION_JSON_URL, "fallback source")
    check(UpdateLogic.shouldDeleteDownload(true, false, false), "delete after install")
    check(!UpdateLogic.shouldDeleteDownload(true, true, false), "keep while permission")
    check(UpdateLogic.shouldDeleteDownload(false, false, true), "delete on start")
    println("KOTLIN_UPDATE_LOGIC_OK")
}
