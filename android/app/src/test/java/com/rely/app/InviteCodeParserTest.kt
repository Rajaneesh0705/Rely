package com.rely.app

import com.rely.app.domain.InviteCodeParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InviteCodeParserTest {
    @Test
    fun generatesAtLeast128BitUnpredictableTokens() {
        val code1 = InviteCodeParser.generateUnpredictableCode()
        val code2 = InviteCodeParser.generateUnpredictableCode()
        assertNotEquals(code1, code2)
        // PF- + 26 Base32 chars (32^26 = 2^130 >= 128 bits)
        assertTrue(code1.startsWith("PF-"))
        assertEquals(29, code1.length)
    }

    @Test
    fun parsesRelyJoinLinksAndRawCodes() {
        val token = "PF-ABCDEFGHJKMNPQRSTUVWXYZ234"
        assertEquals(token, InviteCodeParser.normalize("rely://join?code=$token"))
        assertEquals(token, InviteCodeParser.normalize("  $token  "))
        assertTrue(InviteCodeParser.isDemoCode("PF-DEMO"))
    }
}
