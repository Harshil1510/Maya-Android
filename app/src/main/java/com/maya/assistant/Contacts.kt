package com.maya.assistant

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract

data class Contact(val name: String, val number: String)

object Contacts {
    private val junk = Regex("""[^\p{L}\p{N} ]""")
    private val spaces = Regex("""\s+""")

    fun norm(s: String): String =
        spaces.replace(junk.replace(s.lowercase(), " "), " ").trim()

    fun loadAll(ctx: Context): List<Contact> {
        val out = mutableListOf<Contact>()
        try {
            ctx.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null, null, null
            )?.use { c ->
                while (c.moveToNext()) {
                    val n = c.getString(0) ?: continue
                    val p = c.getString(1) ?: continue
                    out.add(Contact(n, p))
                }
            }
        } catch (e: SecurityException) {
            // contacts permission missing
        }
        return out.distinctBy { it.name.lowercase() }
    }

    private fun wordRegex(t: String) =
        Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(t) + "(?![\\p{L}\\p{N}])")

    /** Where this contact's name (full name or a first/last name) appears in the sentence. */
    fun locate(textLower: String, c: Contact): IntRange? {
        val full = norm(c.name)
        if (full.isEmpty()) return null
        val tokens = (listOf(full) + full.split(" ").filter { it.length >= 3 })
            .distinct().sortedByDescending { it.length }
        for (t in tokens) {
            val m = wordRegex(t).find(textLower)
            if (m != null) return m.range
        }
        return null
    }

    /** All contacts whose names appear in the sentence, in the order spoken. */
    fun findMentioned(ctx: Context, text: String): List<Contact> {
        data class Hit(val c: Contact, val r: IntRange)
        val lower = text.lowercase()
        val hits = loadAll(ctx).mapNotNull { c -> locate(lower, c)?.let { Hit(c, it) } }
        val sorted = hits.sortedByDescending { it.r.last - it.r.first }
        val chosen = mutableListOf<Hit>()
        for (h in sorted) {
            if (chosen.none { it.r.first <= h.r.last && h.r.first <= it.r.last }) chosen.add(h)
        }
        return chosen.sortedBy { it.r.first }.map { it.c }
    }

    fun nameForNumber(ctx: Context, number: String): String? {
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)
            )
            ctx.contentResolver.query(
                uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null
            )?.use { if (it.moveToFirst()) it.getString(0) else null }
        } catch (e: SecurityException) {
            null
        }
    }

    /** Digits only, with country code, as WhatsApp wants it. */
    fun waNumber(raw: String): String {
        var d = raw.filter { it.isDigit() }
        if (d.length == 10) d = Config.DEFAULT_COUNTRY_CODE + d
        else if (d.length == 11 && d.startsWith("0")) d = Config.DEFAULT_COUNTRY_CODE + d.substring(1)
        return d
    }
}
