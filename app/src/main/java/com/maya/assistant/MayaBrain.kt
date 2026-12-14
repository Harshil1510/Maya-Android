package com.maya.assistant

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationManagerCompat

/** Understands what you said (English + Hinglish) and does it. */
class MayaBrain(private val ctx: Context) {

    private val main = Handler(Looper.getMainLooper())
    private var awaiting: ((String) -> Unit)? = null
    private var awaitUntil = 0L
    private var commandWindowUntil = 0L

    private val wakeRegex = Regex(
        """\b(?:(?:hey|hi|hello|hay|hy|ok|okay)\s+)?(?:""" +
            Config.WAKE_WORDS.joinToString("|") + """)\b[,.!]?""",
        RegexOption.IGNORE_CASE
    )
    private val spaces = Regex("""\s+""")

    fun hasWake(text: String) = wakeRegex.containsMatchIn(text)
    private fun stripWake(text: String) = spaces.replace(wakeRegex.replace(text, " "), " ").trim()

    /** Called with every sentence the microphone hears. */
    fun onHeard(raw: String) {
        val now = System.currentTimeMillis()

        val a = awaiting
        if (a != null) {
            awaiting = null
            if (now < awaitUntil) { a(raw); return }
        }

        if (!hasWake(raw) && now >= commandWindowUntil) return   // not for Maya
        commandWindowUntil = 0

        val cmd = stripWake(raw)
        if (cmd.isEmpty()) {                       // only "Hey Maya"
            commandWindowUntil = now + 8000
            Voice.say("Yes?")
            return
        }
        handle(cmd)
    }

    private fun has(c: String, vararg words: String) = words.any { c.contains(it) }
    private fun re(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    private val rxCaller = re("""\b(whose|who'?s|who is|who|kiska|kiski|kaun|kon)\b.{0,25}\b(call|calling|phone|ring|ringing)\b|\bcaller\b|\bcall\s+(kaun|kiska|kiski)\b""")
    private val rxMessage = re("""\b(message|msg|whatsapp|whats app)\b""")
    private val rxAnswer = re("""\b(pick ?up|pick|answer|receive|accept|attend|utha|uthao|uthalo)\b""")
    private val rxEnd = re("""\b(cut|reject|decline|disconnect|hang ?up|kaat|kaato|kat|end|drop)\b""")
    private val rxCall = re("""\b(call|phone|dial|ring|fone)\b""")

    private fun shortOrCall(c: String) = has(c, "call", "phone") || c.split(" ").size <= 3

    private fun handle(cmd: String) {
        val c = cmd.lowercase()
        when {
            has(c, "cancel", "stop calling", "never mind", "nevermind") -> {
                CallState.queue.clear()
                Voice.say("Okay, cancelled.")
            }
            has(c, "notif") -> readNotifications(c)
            c.contains("video") -> videoCall(cmd)
            rxCaller.containsMatchIn(c) -> Voice.say(CallActions.callerDescription(ctx))
            rxMessage.containsMatchIn(c) -> message(cmd)
            rxAnswer.containsMatchIn(c) && shortOrCall(c) -> answer(c.contains("speaker"))
            rxEnd.containsMatchIn(c) && shortOrCall(c) -> endCall()
            c.contains("speaker") -> speaker(!has(c, "off", "band", "disable"))
            rxCall.containsMatchIn(c) -> callPeople(cmd)
            else -> Voice.say("Sorry, I did not understand. Please say it again.")
        }
    }

    // ---------------------------------------------------------------- calls

    private fun answer(withSpeaker: Boolean) {
        if (!CallActions.answer(ctx)) {
            Voice.say("I could not answer. Please allow phone permission in the Maya app.")
            return
        }
        if (withSpeaker) main.postDelayed({ CallActions.setSpeaker(ctx, true) }, 1800)
    }

    private fun endCall() {
        if (!CallActions.endCall(ctx)) Voice.say("I could not cut the call. There may be no call, or permission is missing.")
    }

    private fun speaker(on: Boolean) {
        if (!CallActions.setSpeaker(ctx, on)) {
            Voice.say("I could not change the speaker. Please turn on Maya in accessibility settings.")
        }
    }

    private fun callPeople(cmd: String) {
        val people = Contacts.findMentioned(ctx, cmd)
        if (people.isEmpty()) { Voice.say("I could not find that contact."); return }
        CallState.queue.clear()
        people.drop(1).forEach { CallState.queue.add(it) }
        Voice.say(
            if (people.size == 1) "Calling ${people[0].name}."
            else "Calling " + people.joinToString(", ") { it.name } + ", one by one."
        )
        main.postDelayed({
            if (!CallActions.placeCall(ctx, people[0].number)) {
                Voice.say("I could not place the call. Please allow phone permission.")
            }
        }, 1800)
    }

    // ------------------------------------------------------------- whatsapp

    private fun videoCall(cmd: String) {
        val p = Contacts.findMentioned(ctx, cmd).firstOrNull()
        if (p == null) { Voice.say("I could not find that contact."); return }
        Voice.say("Starting a WhatsApp video call with ${p.name}.")
        main.postDelayed({
            if (!WhatsApp.videoCall(ctx, p)) Voice.say("I could not start the video call.")
        }, 1500)
    }

    private fun message(cmd: String) {
        val p = Contacts.findMentioned(ctx, cmd).firstOrNull()
        if (p == null) { Voice.say("I could not find that contact."); return }
        val text = extractText(cmd, p)
        if (text.isNotBlank()) confirmAndSend(p, text)
        else expect("What should I send to ${p.name}?") { reply -> confirmAndSend(p, stripWake(reply)) }
    }

    private val rxMarker = re("""\b(saying|say|that|ki|ke|bolo|bol|batao|message is|msg is|text is)\b""")
    private val fillerStart = re("""^(?:(?:in|on|via|through)\s+)?(?:whats\s?app|please|bhejo|bhej\s?do|bhej|send|message|msg|ko|karo|kar)\b[\s,.:]*""")
    private val fillerEnd = re("""[\s,.:]*\b(?:(?:in|on|via|through)\s+)?(?:whats\s?app|please|bhejo|bhej\s?do|bhej|send|karo|kar)$""")

    private fun extractText(cmd: String, p: Contact): String {
        val lower = cmd.lowercase()
        val from = (Contacts.locate(lower, p)?.last ?: -1) + 1
        val m = rxMarker.find(lower, from)
        if (m != null) return cmd.substring(m.range.last + 1).trim(' ', ':', ',', '.')
        var rest = cmd.substring(from).trim()
        while (true) {
            val next = fillerEnd.replace(fillerStart.replace(rest, ""), "").trim()
            if (next == rest) break
            rest = next
        }
        return rest
    }

    private val rxYes = re("""\b(yes|yeah|yep|yup|send|ok|okay|haan|han|ha|bhej|bhejo|sure)\b""")
    private val rxNo = re("""\b(no|nope|nahi|nahin|cancel|don'?t|mat)\b""")

    private fun confirmAndSend(p: Contact, text: String) {
        if (text.isBlank()) { Voice.say("I did not hear the message."); return }
        if (!Config.CONFIRM_BEFORE_SENDING) { doSend(p, text); return }
        expect("Message for ${p.name}: $text. Should I send it?") { reply ->
            if (!rxNo.containsMatchIn(reply) && rxYes.containsMatchIn(reply)) doSend(p, text)
            else Voice.say("Okay, I did not send it.")
        }
    }

    private fun doSend(p: Contact, text: String) {
        if (!WhatsApp.sendMessage(ctx, p, text)) Voice.say("I could not open WhatsApp.")
    }

    // -------------------------------------------------------- notifications

    private val rxAll = re("""\b(all|every|saari|sabhi|sab|unread)\b""")

    private fun readNotifications(c: String) {
        if (!NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)) {
            Voice.say("Please turn on notification access for Maya first.")
            return
        }
        val items = NotifStore.latest(if (rxAll.containsMatchIn(c)) 5 else 1)
        if (items.isEmpty()) { Voice.say("You have no new notifications."); return }
        items.forEach { n ->
            val body = n.text.take(200)
            Voice.say(if (n.title.isNotBlank()) "${n.app}: ${n.title}. $body" else "${n.app}: $body")
        }
    }

    // --------------------------------------------------------------- helpers

    private fun expect(prompt: String, handler: (String) -> Unit) {
        Voice.say(prompt)
        awaiting = handler
        awaitUntil = System.currentTimeMillis() + 20_000
    }
}
