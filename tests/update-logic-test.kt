// Drive-frissítés natív logika teszt (v1.0.3).
// Futtatás: UpdateLogic.kt-val együtt fordítva, main belépési ponttal.
// Várt kimenet: KOTLIN_UPDATE_LOGIC_OK
import hu.giraffeland.pubsimulator.UpdateLogic
import hu.giraffeland.pubsimulator.UpdateConfig
import hu.giraffeland.pubsimulator.VersionInfo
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
    // v1.3.6 tartalék-logika: három eset
    val github = VersionInfo("1.3.6", 20, "", "https://github.com/x/releases/download/v1.3.6/giraffe.pub.simulator.v1.3.6.apk", 1, "")
    val driveNew = VersionInfo("1.3.7", 0, "", "https://drive.google.com/uc?export=download&id=AAA", 0, "")
    var cand = UpdateLogic.updateCandidates(driveNew, github, 19, "1.3.5")
    check(cand.size == 2 && cand[0] == driveNew && cand[1] == github, "drive newer first, github fallback")
    val driveOld = VersionInfo("1.0.3", 4, "", "https://drive.google.com/uc?export=download&id=CSERELD_AZ_APK", 0, "")
    check(!UpdateLogic.isUsableApkUrl(driveOld.apkUrl), "placeholder invalid")
    cand = UpdateLogic.updateCandidates(driveOld, github, 19, "1.3.5")
    check(cand.size == 1 && cand[0] == github, "drive old placeholder -> github")
    cand = UpdateLogic.updateCandidates(null, github, 19, "1.3.5")
    check(cand.size == 1 && cand[0] == github, "drive unreachable -> github")
    check(UpdateLogic.updateCandidates(null, null, 19, "1.3.5").isEmpty(), "both missing empty")
    val formHtml = "<form id=\"download-form\" action=\"https://drive.usercontent.google.com/download\" method=\"get\">" +
        "<input type=\"hidden\" name=\"id\" value=\"ABC123\">" +
        "<input type=\"hidden\" name=\"export\" value=\"download\">" +
        "<input type=\"hidden\" name=\"confirm\" value=\"t\">" +
        "<input type=\"hidden\" name=\"uuid\" value=\"u-1\"></form>"
    val formUrl = UpdateLogic.driveDownloadFormUrl(formHtml)
    check(formUrl != null && formUrl.contains("confirm=t") && formUrl.contains("uuid=u-1") &&
        formUrl.contains("id=ABC123"), "drive download form: $formUrl")
    check(UpdateLogic.looksLikeApk(byteArrayOf(0x50, 0x4B, 3, 4)), "apk magic")
    check(!UpdateLogic.looksLikeApk("<htm".toByteArray()), "html not apk")
    println("KOTLIN_UPDATE_LOGIC_OK")
}
