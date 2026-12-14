package com.maya.assistant

import android.telephony.TelephonyManager

/** Shared phone state, updated by PhoneStateReceiver. */
object CallState {
    @Volatile var state: Int = TelephonyManager.CALL_STATE_IDLE
    @Volatile var ringingNumber: String? = null

    /** People still to be called after the current call ends ("call Rahul and Amit"). */
    val queue = ArrayDeque<Contact>()
}
