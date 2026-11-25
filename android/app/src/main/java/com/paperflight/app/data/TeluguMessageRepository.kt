package com.paperflight.app.data

import android.content.Context
import org.json.JSONArray

enum class MessageTrigger {
    SESSION_START,
    SESSION_COMPLETE,
    STREAK_KEPT,
    STREAK_LOST,
    RESIST_EXTRA_BREAK,
    POST_OVERRIDE,
    REEL_MILESTONE,
    REEL_LIMIT_REACHED
}

data class TeluguMessage(
    val id: String,
    val trigger: MessageTrigger,
    val text: String,
    val englishHint: String
)

class TeluguMessageSelector(private val messages: List<TeluguMessage>) {
    private val lastShownByTrigger = mutableMapOf<MessageTrigger, String>()

    fun allMessages(): List<TeluguMessage> = messages

    fun pickFor(trigger: MessageTrigger): TeluguMessage? {
        val pool = messages.filter { it.trigger == trigger }
        if (pool.isEmpty()) return null
        val lastId = lastShownByTrigger[trigger]
        val candidates = if (pool.size > 1 && lastId != null) {
            pool.filterNot { it.id == lastId }
        } else {
            pool
        }
        val chosen = candidates.first()
        lastShownByTrigger[trigger] = chosen.id
        return chosen
    }
}

class TeluguMessageRepository(context: Context) {
    private val selector: TeluguMessageSelector by lazy {
        val raw = context.assets.open("telugu-motivation.json").bufferedReader().use { it.readText() }
        TeluguMessageSelector(parseMessages(raw))
    }

    fun pickFor(trigger: MessageTrigger): TeluguMessage? = selector.pickFor(trigger)

    companion object {
        fun parseMessages(json: String): List<TeluguMessage> {
            val arr = JSONArray(json)
            return buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        TeluguMessage(
                            id = o.getString("id"),
                            trigger = MessageTrigger.valueOf(o.getString("trigger")),
                            text = o.getString("text"),
                            englishHint = o.getString("englishHint")
                        )
                    )
                }
            }
        }
    }
}
