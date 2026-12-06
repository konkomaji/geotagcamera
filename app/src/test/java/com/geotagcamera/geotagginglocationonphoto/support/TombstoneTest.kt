package com.geotagcamera.geotagginglocationonphoto.support

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class TombstoneTest {
    // Minimal protobuf writer for test input.
    private class Pb {
        val out = ByteArrayOutputStream()
        fun varint(v: Long): Pb { var x = v; while (x and 0x7fL.inv() != 0L) { out.write(((x and 0x7f) or 0x80).toInt()); x = x ushr 7 }; out.write(x.toInt()); return this }
        fun int(field: Int, v: Long) = varint((field shl 3).toLong()).varint(v)
        fun bytes(field: Int, b: ByteArray): Pb { varint(((field shl 3) or 2).toLong()).varint(b.size.toLong()); out.write(b); return this }
        fun str(field: Int, s: String) = bytes(field, s.toByteArray())
        fun msg(field: Int, m: Pb) = bytes(field, m.out.toByteArray())
        fun fixed64(field: Int): Pb { varint(((field shl 3) or 1).toLong()); repeat(8) { out.write(0) }; return this }
    }

    private fun frame(pc: Long, file: String, fn: String? = null, off: Long = 0) =
        Pb().int(1, pc).int(2, pc + 0x1000).also { if (fn != null) it.str(4, fn).int(5, off) }.str(6, file).str(8, "abc123")

    private fun thread(id: Int, name: String, vararg frames: Pb) =
        Pb().int(1, id.toLong()).str(2, name).also { t -> frames.forEach { t.msg(4, it) } }

    @Test fun decodesSignalAbortAndCrashingThread() {
        val tomb = Pb()
            .int(1, 1)                                   // arch
            .str(2, "Infinix/X663C:12/fingerprint")
            .int(5, 4000).int(6, 4012)                   // pid, tid
            .msg(10, Pb().int(1, 11).str(2, "SIGSEGV").int(3, 1).str(4, "SEGV_MAPERR").int(8, 1).int(9, 0xdead))
            .str(14, "")                                 // empty abort message is left out
            .msg(15, Pb().str(1, "null pointer dereference"))
            .msg(16, Pb().int(1, 4000).msg(2, thread(4000, "main", frame(0x10, "/system/lib64/libc.so"))))
            .msg(16, Pb().int(1, 4012).msg(2, thread(4012, "GLThread 12",
                frame(0x2a4c, "/data/app/lib/arm64/libmaplibre.so", "mbgl::Renderer::render", 44),
                frame(0x99, "/system/lib64/libGLESv2.so"))))
            .fixed64(99)                                 // unknown field is skipped
        val text = Tombstone.describe(tomb.out.toByteArray())!!
        val lines = text.lines()
        assertEquals("Signal 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0xdead", lines[0])
        assertEquals("Cause: null pointer dereference", lines[1])
        assertEquals("Thread GLThread 12 (tid 4012):", lines[2])
        assertEquals("  #00 pc 00002a4c  /data/app/lib/arm64/libmaplibre.so (mbgl::Renderer::render+44) (BuildId: abc123)", lines[3])
        assertEquals("  #01 pc 00000099  /system/lib64/libGLESv2.so (BuildId: abc123)", lines[4])
        assertTrue("Abort" !in text)
    }

    @Test fun textTombstonePassesThrough() {
        val t = "*** *** *** *** ***\nsignal 6 (SIGABRT)\n"
        assertEquals(t, Tombstone.describe(t.toByteArray()))
    }

    @Test fun garbageGivesNull() {
        assertNull(Tombstone.describe(byteArrayOf()))
        assertNull(Tombstone.describe(byteArrayOf(0x52, 0x7f, 0x01)))  // length beyond end
    }

    @Test fun readUpToStopsAtLimit() {
        val data = ByteArray(200_000) { it.toByte() }
        assertEquals(150_000, Tombstone.readUpTo(ByteArrayInputStream(data), 150_000).size)
        assertEquals(200_000, Tombstone.readUpTo(ByteArrayInputStream(data), 1_000_000).size)
    }
}
