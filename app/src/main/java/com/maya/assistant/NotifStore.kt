package com.maya.assistant

data class NotifItem(val app: String, val title: String, val text: String, val time: Long)

/** Keeps the last few notifications so Maya can read them out. */
object NotifStore {
    private val items = ArrayDeque<NotifItem>()

    @Synchronized
    fun add(i: NotifItem) {
        items.removeAll { it.app == i.app && it.title == i.title && it.text == i.text }
        items.addFirst(i)
        while (items.size > 30) items.removeLast()
    }

    @Synchronized
    fun latest(n: Int): List<NotifItem> = items.take(n)
}
