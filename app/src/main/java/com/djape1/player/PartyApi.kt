package com.djape1.player

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class PartyError(msg: String) : Exception(msg)

/** Κλήσεις για τη Party zone: /r/<token>/party (κατάσταση και ενέργειες) και αναζήτηση κομματιών για την playlist. */
object PartyApi {
    private fun open(url: String): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 12000
        c.setRequestProperty("User-Agent", "DjApe1-Android/1.0")
        c.setRequestProperty("Cache-Control", "no-cache")
        return c
    }

    private fun readAll(c: HttpURLConnection): String {
        val code = c.responseCode
        val s = if (code in 200..299) c.inputStream else (c.errorStream ?: throw PartyError("HTTP $code"))
        val txt = s.bufferedReader(Charsets.UTF_8).use { it.readText() }
        if (code !in 200..299) {
            val msg = try { JSONObject(txt).optString("error", "HTTP $code") } catch (e: Exception) { "HTTP $code" }
            throw PartyError(msg)
        }
        return txt
    }

    private fun url(inv: Invite) = inv.base + "/r/" + inv.token + "/party"

    fun state(inv: Invite): JSONObject {
        val c = open(url(inv))
        try { return JSONObject(readAll(c)) } finally { c.disconnect() }
    }

    /** Ενέργεια: create, join, leave, add, remove, move, rename, sort, preview, suggest, kick, pause, delete, clear. */
    fun act(inv: Invite, action: String, extra: JSONObject = JSONObject()): JSONObject {
        extra.put("a", action)
        val c = open(url(inv))
        try {
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(extra.toString().toByteArray(Charsets.UTF_8)) }
            return JSONObject(readAll(c))
        } finally { c.disconnect() }
    }

    fun search(inv: Invite, q: String): JSONArray {
        val c = open(inv.base + "/r/" + inv.token + "/search?party=1&q=" + URLEncoder.encode(q, "UTF-8"))
        try { return JSONArray(readAll(c)) } finally { c.disconnect() }
    }

    /** Περιήγηση στη βιβλιοθήκη για την playlist (είδη στην πρώτη σελίδα, 40 κομμάτια ανά σελίδα). */
    fun browse(inv: Invite, genre: String, q: String, off: Int): JSONObject {
        val c = open(inv.base + "/r/" + inv.token + "/browse?party=1&off=" + off + "&genre=" + URLEncoder.encode(genre, "UTF-8") + "&q=" + URLEncoder.encode(q, "UTF-8"))
        try { return JSONObject(readAll(c)) } finally { c.disconnect() }
    }
}
