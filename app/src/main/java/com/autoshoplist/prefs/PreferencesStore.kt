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
        else runCatching { Preferences.fromJson(JSONObject(file.readText())) }.getOrDefault(Preferences())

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
