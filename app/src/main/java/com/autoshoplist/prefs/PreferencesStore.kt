package com.autoshoplist.prefs

import android.content.Context
import org.json.JSONObject
import java.io.File

/** Keeps [Preferences] in a small JSON file on the phone. */
class PreferencesStore(private val file: File) {

    constructor(context: Context) : this(File(context.filesDir, "preferences.json"))

    @Synchronized
    fun load(): Preferences =
        if (!file.exists()) Preferences()
        else runCatching {
            val json = JSONObject(file.readText())
            backUpOldFormat(json.optInt("version", 1))
            Preferences.fromJson(json)
        }.getOrDefault(Preferences())

    /** Keeps one untouched copy of a file written by an older version before it is converted. */
    private fun backUpOldFormat(version: Int) {
        val backup = File(file.parentFile, "preferences-v$version.json")
        if (version < Preferences.VERSION && !backup.exists()) runCatching { file.copyTo(backup) }
    }

    @Synchronized
    fun save(prefs: Preferences) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(prefs.toJson().toString())
        if (!tmp.renameTo(file)) {
            file.writeText(prefs.toJson().toString())
            tmp.delete()
        }
    }
}
