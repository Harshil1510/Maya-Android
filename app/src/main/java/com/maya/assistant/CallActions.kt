package com.maya.assistant

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

object CallActions {

    private fun has(ctx: Context, p: String) =
        ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

    private fun telecom(ctx: Context) =
        ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager

    /** "Hey Maya, pick up the call" */
    fun answer(ctx: Context): Boolean {
        if (!has(ctx, Manifest.permission.ANSWER_PHONE_CALLS)) return false
        return try {
            telecom(ctx).acceptRingingCall()
            true
        } catch (e: SecurityException) {
            false
        }
    }

    /** "Hey Maya, cut the call" - rejects a ringing call or ends the current one. */
    fun endCall(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 28) return false
        if (!has(ctx, Manifest.permission.ANSWER_PHONE_CALLS)) return false
        return try {
            telecom(ctx).endCall()
        } catch (e: SecurityException) {
            false
        }
    }

    /** Turns the speaker on/off. Uses the dialer's own Speaker button (via accessibility) first. */
    @Suppress("DEPRECATION")
    fun setSpeaker(ctx: Context, on: Boolean): Boolean {
        if (MayaAccessibilityService.instance?.setSpeaker(on) == true) return true
        return try {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.mode = AudioManager.MODE_IN_CALL
            am.isSpeakerphoneOn = on
            true
        } catch (e: Exception) {
            false
        }
    }

    fun placeCall(ctx: Context, number: String): Boolean {
        if (!has(ctx, Manifest.permission.CALL_PHONE)) return false
        return try {
            telecom(ctx).placeCall(Uri.fromParts("tel", number, null), Bundle())
            true
        } catch (e: SecurityException) {
            false
        }
    }

    /** After a call ends, dial the next person in the queue. */
    fun dialNext(ctx: Context) {
        val next = CallState.queue.removeFirstOrNull() ?: return
        Handler(Looper.getMainLooper()).postDelayed({ placeCall(ctx, next.number) }, 2500)
    }

    /** "Hey Maya, whose call is coming?" */
    fun callerDescription(ctx: Context): String {
        val num = CallState.ringingNumber
        if (CallState.state != TelephonyManager.CALL_STATE_RINGING) {
            return "There is no incoming call right now."
        }
        if (num.isNullOrBlank()) {
            return "A call is coming, but I cannot see the number. It may be private, or call log permission is missing."
        }
        val name = Contacts.nameForNumber(ctx, num)
        if (name != null) return "$name is calling."
        val spoken = num.filter { it.isDigit() }.chunked(1).joinToString(" ")
        return "An unknown number is calling. The number is $spoken."
    }
}
