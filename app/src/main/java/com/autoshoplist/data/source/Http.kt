package com.autoshoplist.data.source

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Minimal blocking HTTP GET. Call from a background dispatcher. */
object Http {
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"

    fun get(url: String, accept: String = "*/*"): String {
        var lastError: IOException? = null
        repeat(3) { attempt ->
            try {
                return getOnce(url, accept)
            } catch (e: IOException) {
                lastError = e
                Thread.sleep(1_000L * (attempt + 1))
            }
        }
        throw lastError ?: IOException("Request failed: $url")
    }

    private fun getOnce(url: String, accept: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("Accept", accept)
            connection.setRequestProperty("Accept-Language", "lt-LT,lt;q=0.9,en;q=0.8")
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("HTTP $code for $url")
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
