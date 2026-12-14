package com.maya.assistant

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract

object WhatsApp {
    private val packages = listOf("com.whatsapp", "com.whatsapp.w4b")
    private const val VIDEO_MIME = "vnd.android.cursor.item/vnd.com.whatsapp.video.call"

    private fun installed(ctx: Context): String? = packages.firstOrNull {
        try { ctx.packageManager.getPackageInfo(it, 0); true } catch (e: Exception) { false }
    }

    /** Opens the chat with the text filled in; the accessibility service then taps Send. */
    fun sendMessage(ctx: Context, c: Contact, text: String): Boolean {
        val pkg = installed(ctx) ?: return false
        val uri = Uri.parse("https://wa.me/${Contacts.waNumber(c.number)}?text=${Uri.encode(text)}")
        val i = Intent(Intent.ACTION_VIEW, uri).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        MayaAccessibilityService.expectSend()
        return try { ctx.startActivity(i); true } catch (e: Exception) { false }
    }

    /** Starts a WhatsApp video call. Direct contact shortcut first, button tap as backup. */
    fun videoCall(ctx: Context, c: Contact): Boolean {
        val pkg = installed(ctx) ?: return false
        val id = videoDataId(ctx, c.name)
        if (id != null) {
            val i = Intent(Intent.ACTION_VIEW)
                .setDataAndType(Uri.parse("content://com.android.contacts/data/$id"), VIDEO_MIME)
                .setPackage(pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try { ctx.startActivity(i); return true } catch (e: Exception) { /* fall through */ }
        }
        val chat = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${Contacts.waNumber(c.number)}"))
            .setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        MayaAccessibilityService.expectVideo()
        return try { ctx.startActivity(chat); true } catch (e: Exception) { false }
    }

    private fun videoDataId(ctx: Context, name: String): Long? {
        return try {
            ctx.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data._ID),
                ContactsContract.Data.MIMETYPE + "=? AND " + ContactsContract.Data.DISPLAY_NAME + "=?",
                arrayOf(VIDEO_MIME, name),
                null
            )?.use { if (it.moveToFirst()) it.getLong(0) else null }
        } catch (e: Exception) {
            null
        }
    }
}
