package com.maya.assistant

object Config {
    /** Added to 10-digit numbers when opening WhatsApp chats (India = 91). */
    const val DEFAULT_COUNTRY_CODE = "91"

    /** Maya reads the message back and waits for "yes" before sending a WhatsApp message. */
    const val CONFIRM_BEFORE_SENDING = true

    /** Words the speech recogniser may produce for "Maya". Add more if she mishears you. */
    val WAKE_WORDS = listOf("maya", "maaya", "mayaa", "maia", "maiya", "miya")
}
