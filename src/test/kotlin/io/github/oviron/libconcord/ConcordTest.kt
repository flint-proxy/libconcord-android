package io.github.oviron.libconcord

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The facade where the libraries cannot load, as on a device whose ABI is missing. */
class ConcordTest {
    @Test
    fun aFailedLoadIsKeptAsTheCauseAndCallsRefuse() {
        Concord.load("/nonexistent")

        assertFalse(Concord.isLoaded())
        val refused = assertThrows(IllegalStateException::class.java) { Concord.assertReady() }
        assertTrue(refused.cause.toString(), refused.cause is UnsatisfiedLinkError)
        assertTrue(refused.cause?.message.orEmpty(), "libconcord.so" in refused.cause?.message.orEmpty())

        assertThrows(IllegalStateException::class.java) { Concord.send(1, ByteArray(0)) }
        assertThrows(IllegalStateException::class.java) { Concord.setPlatformHost(null) }
        assertThrows(IllegalStateException::class.java) { Concord.adoptFd(-1) }
        assertEquals("closing needs no core", Unit, Concord.close(1))
    }
}
