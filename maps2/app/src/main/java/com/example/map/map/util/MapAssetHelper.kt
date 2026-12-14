package com.example.map.map.util

import android.content.Context
import android.content.res.AssetManager
import android.util.Log
import java.io.File
import java.io.FileOutputStream

object MapAssetHelper {

    private const val TAG = "MapAssetHelper"
    private const val PMTILES_ASSET_PATH = "maps/tulua.pmtiles"
    private const val STYLE_ASSET_PATH = "maps/style.json"
    private const val GLYPHS_ASSET_PATH = "maps/glyphs"
    private const val PMTILES_FILE_NAME = "tulua.pmtiles"
    private const val PMTILES_URL_PLACEHOLDER = "PMTILES_URL"
    private const val GLYPHS_URL_PLACEHOLDER = "GLYPHS_URL"
    private const val GLYPHS_READY_MARKER = ".glyphs_ready"

    fun ensurePmtilesFile(context: Context): File {
        val mapsDir = File(context.filesDir, "maps")
        if (!mapsDir.exists()) {
            mapsDir.mkdirs()
        }

        val destination = File(mapsDir, PMTILES_FILE_NAME)
        if (!destination.exists()) {
            context.assets.open(PMTILES_ASSET_PATH).use { input ->
                destination.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }

        return destination
    }

    fun ensureGlyphsDir(context: Context): File {
        val glyphsDir = File(context.filesDir, "maps/glyphs")
        val marker = File(glyphsDir, GLYPHS_READY_MARKER)
        if (!marker.exists()) {
            if (glyphsDir.exists()) {
                glyphsDir.deleteRecursively()
            }
            copyAssetFolder(context.assets, GLYPHS_ASSET_PATH, glyphsDir)
            marker.createNewFile()
            Log.d(TAG, "Glyphs copiados a: ${glyphsDir.absolutePath}")
        }
        return glyphsDir
    }

    fun loadStyleJson(context: Context, pmtilesFile: File): String {
        val glyphsDir = ensureGlyphsDir(context)
        val pmtilesUrl = "pmtiles://file://${pmtilesFile.absolutePath}"
        val glyphsUrl = "file://${glyphsDir.absolutePath}/{fontstack}/{range}.pbf"
        Log.d(TAG, "PMTiles URL: $pmtilesUrl")
        Log.d(TAG, "Glyphs URL template: $glyphsUrl")
        return context.assets.open(STYLE_ASSET_PATH).bufferedReader().use { reader ->
            reader.readText()
                .replace(PMTILES_URL_PLACEHOLDER, pmtilesUrl)
                .replace(GLYPHS_URL_PLACEHOLDER, glyphsUrl)
        }
    }

    private fun copyAssetFolder(assetManager: AssetManager, assetPath: String, destinationDir: File) {
        val children = assetManager.list(assetPath) ?: emptyArray()
        if (children.isEmpty()) {
            destinationDir.parentFile?.mkdirs()
            assetManager.open(assetPath).use { input ->
                FileOutputStream(destinationDir).use { output ->
                    input.copyTo(output)
                }
            }
            return
        }

        destinationDir.mkdirs()
        for (child in children) {
            copyAssetFolder(assetManager, "$assetPath/$child", File(destinationDir, child))
        }
    }
}
