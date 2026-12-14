package com.maya.assistant

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager

class PhoneStateReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val st = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
        when (st) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                CallState.state = TelephonyManager.CALL_STATE_RINGING
                if (!number.isNullOrBlank()) CallState.ringingNumber = number
            }
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                CallState.state = TelephonyManager.CALL_STATE_OFFHOOK
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                CallState.state = TelephonyManager.CALL_STATE_IDLE
                CallState.ringingNumber = null
                CallActions.dialNext(context.applicationContext)
            }
        }
    }
}
