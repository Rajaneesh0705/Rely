package com.paperflight.app

import com.paperflight.app.data.PasscodeHasher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasscodeVerifierTest {
    @Test
    fun verifierHashesSaltedAndVerifiesWithoutPlaintext() {
        val verifier = PasscodeHasher.createVerifier("4829")
        assertFalse(verifier.contains("4829"))
        assertTrue(PasscodeHasher.verify("4829", verifier))
        assertFalse(PasscodeHasher.verify("0000", verifier))
        assertFalse(PasscodeHasher.verify("", verifier))
        assertFalse(PasscodeHasher.verify("4829", null))
    }

    @Test
    fun twoVerifiersForSamePasscodeUseDifferentSalts() {
        val v1 = PasscodeHasher.createVerifier("paper123")
        val v2 = PasscodeHasher.createVerifier("paper123")
        assertNotEquals(v1, v2)
        assertTrue(PasscodeHasher.verify("paper123", v1))
        assertTrue(PasscodeHasher.verify("paper123", v2))
    }
}
