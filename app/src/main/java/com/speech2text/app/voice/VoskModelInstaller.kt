package com.speech2text.app.voice

import android.content.Context
import android.util.Log
import java.io.File
import java.io.FileOutputStream

/**
 * Extrahiert das Vosk-Modell aus dem APK-Asset-Bundle in
 * filesDir/<installedModelDir>/.
 *
 * Die Vosk-Java-Library erwartet einen echten absoluten Dateisystem-Pfad
 * (die zugrundeliegenden OpenFst-Mappings koennen nicht aus
 * AssetManager-Streams arbeiten). Erstinstallation passiert lazy beim
 * ersten Aufnahme-Versuch, nicht beim App-Start.
 *
 * Idempotent: ein Marker-File (.installed) wird geprueft, um wiederholtes
 * Extrahieren zu vermeiden. Fehlt der Marker (z.B. Absturz waehrend einer
 * Teil-Extraktion), wird beim naechsten Aufruf neu extrahiert.
 */
class VoskModelInstaller(private val context: Context) {

    fun ensureInstalled(pack: VoiceLanguagePack): File {
        val target = File(context.filesDir, pack.installedModelDir)
        val marker = File(target, MARKER_NAME)

        if (marker.exists()) {
            Log.d(TAG, "Modell bereits installiert: ${target.absolutePath}")
            return target
        }

        Log.i(TAG, "Extrahiere Vosk-Modell aus Asset ${pack.voskModelAssetPath} -> ${target.absolutePath}")
        target.mkdirs()
        copyAssetDir(pack.voskModelAssetPath, target)

        marker.writeText("installed=${System.currentTimeMillis()}")
        Log.i(TAG, "Modell-Extraktion abgeschlossen")
        return target
    }

    /** Rekursiver Asset-Copy: AssetManager.list() liefert Kinder eines Pfades. */
    private fun copyAssetDir(assetPath: String, destDir: File) {
        val assets = context.assets
        val children = assets.list(assetPath) ?: emptyArray()

        if (children.isEmpty()) {
            // Kein Verzeichnis mit Kindern -> Datei. Direkt kopieren.
            destDir.parentFile?.mkdirs()
            assets.open(assetPath).use { input ->
                FileOutputStream(destDir).use { output -> input.copyTo(output) }
            }
            return
        }

        destDir.mkdirs()
        for (child in children) {
            val childAssetPath = "$assetPath/$child"
            val childDestFile = File(destDir, child)
            val subChildren = assets.list(childAssetPath) ?: emptyArray()
            if (subChildren.isEmpty()) {
                assets.open(childAssetPath).use { input ->
                    FileOutputStream(childDestFile).use { output -> input.copyTo(output) }
                }
            } else {
                copyAssetDir(childAssetPath, childDestFile)
            }
        }
    }

    companion object {
        private const val TAG = "VoskModelInstaller"
        private const val MARKER_NAME = ".installed"
    }
}
