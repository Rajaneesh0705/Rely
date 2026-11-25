package com.paperflight.app

import com.paperflight.app.data.MessageTrigger
import com.paperflight.app.data.TeluguMessage
import com.paperflight.app.data.TeluguMessageSelector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class TeluguMessageSelectorTest {
    @Test
    fun rotatesMessagesWithoutRepeatingImmediately() {
        val messages = listOf(
            TeluguMessage("m1", MessageTrigger.SESSION_START, "Start 1", "Hint 1"),
            TeluguMessage("m2", MessageTrigger.SESSION_START, "Start 2", "Hint 2"),
            TeluguMessage("m3", MessageTrigger.POST_OVERRIDE, "Override 1", "Hint 3")
        )
        val selector = TeluguMessageSelector(messages)

        val first = selector.pickFor(MessageTrigger.SESSION_START)
        val second = selector.pickFor(MessageTrigger.SESSION_START)
        assertNotNull(first)
        assertNotNull(second)
        assertNotEquals(first!!.id, second!!.id)
        assertEquals("m3", selector.pickFor(MessageTrigger.POST_OVERRIDE)!!.id)
    }
}
