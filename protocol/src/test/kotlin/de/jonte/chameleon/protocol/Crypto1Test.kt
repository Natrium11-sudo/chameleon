package de.jonte.chameleon.protocol

import org.junit.Assert.assertTrue
import org.junit.Test

class Crypto1Test {
    @Test
    fun recovery32KnownVector() {
        val uid = 0x23A12659u
        val nt0 = 0x182c6685u
        val nr0 = 0x3893952Au
        val ar0 = 0x9613a859u
        val nt1 = 0xb3aac455u
        val nr1 = 0xf05e18acu
        val ar1 = 0x2c479869u
        val key = recovery32(uid, nt0, nr0, ar0, nt1, nr1, ar1)
        println("recovered key: ${key.toString(16)}")
        assertTrue(key == 0xe23ecc65d921uL)
    }
}
