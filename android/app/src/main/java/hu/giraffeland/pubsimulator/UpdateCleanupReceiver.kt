package hu.giraffeland.pubsimulator

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.io.File

/**
 * Telepítés utáni takarítás: amikor az app új verziója feltelepült
 * (MY_PACKAGE_REPLACED), a letöltött frissítő APK törlődik.
 * Ugyanez a takarítás minden app-induláskor is lefut (MainActivity),
 * így megszakított telepítés után sem marad letöltött fájl.
 */
class UpdateCleanupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            deleteDownloadedApks(context)
        }
    }

    companion object {
        fun updatesDir(context: Context): File = File(context.cacheDir, "updates")

        /** A letöltött frissítő APK-k törlése. Visszaadja a törölt fájlok számát. */
        fun deleteDownloadedApks(context: Context): Int {
            val dir = updatesDir(context)
            var deleted = 0
            dir.listFiles()?.forEach { f ->
                if (f.isFile && f.name.endsWith(".apk", ignoreCase = true) && f.delete()) deleted++
            }
            return deleted
        }
    }
}
