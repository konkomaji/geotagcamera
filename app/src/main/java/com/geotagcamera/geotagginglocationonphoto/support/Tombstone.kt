package com.geotagcamera.geotagginglocationonphoto.support

/**
 * Turns an Android 12+ native crash tombstone (protobuf, AOSP
 * system/core/debuggerd/proto/tombstone.proto) into a few readable lines:
 * signal, abort message, cause and the crashing thread's backtrace.
 *
 * A tiny protobuf reader, so no protobuf library is needed. Unknown fields
 * are skipped, and any malformed input gives back what was read so far.
 */
object Tombstone {

    private const val MAX_FRAMES = 40

    /** Reads at most [max] bytes (InputStream.readNBytes is API 33+). */
    fun readUpTo(input: java.io.InputStream, max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        while (out.size() < max) {
            val n = input.read(buf, 0, minOf(buf.size, max - out.size()))
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    fun describe(bytes: ByteArray): String? {
        if (bytes.isEmpty()) return null
        // Android 11 and some vendors hand over the classic text tombstone.
        if (looksLikeText(bytes)) return String(bytes, Charsets.UTF_8)
        val t = runCatching { parseTombstone(Reader(bytes)) }.getOrNull() ?: return null
        return buildString {
            t.signal?.let { s ->
                append("Signal ${s.number} (${s.name ?: "?"})")
                if (s.codeName != null) append(", code ${s.code} (${s.codeName})")
                if (s.faultAddress != null) append(", fault addr 0x${java.lang.Long.toHexString(s.faultAddress)}")
                appendLine()
            }
            t.abortMessage?.takeIf { it.isNotBlank() }?.let { appendLine("Abort: $it") }
            t.causes.forEach { appendLine("Cause: $it") }
            val thread = t.threads[t.tid] ?: t.threads.values.firstOrNull()
            if (thread != null) {
                appendLine("Thread ${thread.name ?: "?"} (tid ${thread.id}):")
                thread.frames.take(MAX_FRAMES).forEachIndexed { i, f ->
                    append("  #${i.toString().padStart(2, '0')} pc ${java.lang.Long.toHexString(f.relPc).padStart(8, '0')}  ${f.fileName ?: "?"}")
                    if (!f.functionName.isNullOrEmpty()) append(" (${f.functionName}+${f.functionOffset})")
                    if (!f.buildId.isNullOrEmpty()) append(" (BuildId: ${f.buildId})")
                    appendLine()
                }
            }
        }.ifBlank { null }
    }

    private fun looksLikeText(b: ByteArray): Boolean {
        val n = minOf(b.size, 64)
        for (i in 0 until n) {
            val c = b[i].toInt() and 0xff
            if (c < 0x09 || (c in 0x0e..0x1f)) return false
        }
        return true
    }

    private class Signal(val number: Int, val name: String?, val code: Int, val codeName: String?, val faultAddress: Long?)
    private class Frame(val relPc: Long, val functionName: String?, val functionOffset: Long, val fileName: String?, val buildId: String?)
    private class Thread(val id: Int, val name: String?, val frames: List<Frame>)
    private class Parsed(val tid: Int, val signal: Signal?, val abortMessage: String?, val causes: List<String>, val threads: Map<Int, Thread>)

    private fun parseTombstone(r: Reader): Parsed {
        var tid = 0
        var signal: Signal? = null
        var abort: String? = null
        val causes = mutableListOf<String>()
        val threads = LinkedHashMap<Int, Thread>()
        while (!r.done()) {
            val (field, type) = r.tag()
            when {
                field == 6 && type == 0 -> tid = r.varint().toInt()
                field == 10 && type == 2 -> signal = parseSignal(r.sub())
                field == 14 && type == 2 -> abort = r.string()
                field == 15 && type == 2 -> parseCause(r.sub())?.let(causes::add)
                field == 16 && type == 2 -> parseThreadEntry(r.sub())?.let { threads[it.first] = it.second }
                else -> r.skip(type)
            }
        }
        return Parsed(tid, signal, abort, causes, threads)
    }

    private fun parseSignal(r: Reader): Signal {
        var number = 0; var name: String? = null; var code = 0; var codeName: String? = null
        var hasFault = false; var fault = 0L
        while (!r.done()) {
            val (field, type) = r.tag()
            when {
                field == 1 && type == 0 -> number = r.varint().toInt()
                field == 2 && type == 2 -> name = r.string()
                field == 3 && type == 0 -> code = r.varint().toInt()
                field == 4 && type == 2 -> codeName = r.string()
                field == 8 && type == 0 -> hasFault = r.varint() != 0L
                field == 9 && type == 0 -> fault = r.varint()
                else -> r.skip(type)
            }
        }
        return Signal(number, name, code, codeName, fault.takeIf { hasFault })
    }

    private fun parseCause(r: Reader): String? {
        var text: String? = null
        while (!r.done()) {
            val (field, type) = r.tag()
            if (field == 1 && type == 2) text = r.string() else r.skip(type)
        }
        return text
    }

    /** One map<uint32, Thread> entry: key = 1, value = 2. */
    private fun parseThreadEntry(r: Reader): Pair<Int, Thread>? {
        var key = 0; var thread: Thread? = null
        while (!r.done()) {
            val (field, type) = r.tag()
            when {
                field == 1 && type == 0 -> key = r.varint().toInt()
                field == 2 && type == 2 -> thread = parseThread(r.sub())
                else -> r.skip(type)
            }
        }
        return thread?.let { key to it }
    }

    private fun parseThread(r: Reader): Thread {
        var id = 0; var name: String? = null
        val frames = mutableListOf<Frame>()
        while (!r.done()) {
            val (field, type) = r.tag()
            when {
                field == 1 && type == 0 -> id = r.varint().toInt()
                field == 2 && type == 2 -> name = r.string()
                field == 4 && type == 2 -> frames += parseFrame(r.sub())
                else -> r.skip(type)
            }
        }
        return Thread(id, name, frames)
    }

    private fun parseFrame(r: Reader): Frame {
        var relPc = 0L; var fn: String? = null; var off = 0L; var file: String? = null; var build: String? = null
        while (!r.done()) {
            val (field, type) = r.tag()
            when {
                field == 1 && type == 0 -> relPc = r.varint()
                field == 4 && type == 2 -> fn = r.string()
                field == 5 && type == 0 -> off = r.varint()
                field == 6 && type == 2 -> file = r.string()
                field == 8 && type == 2 -> build = r.string()
                else -> r.skip(type)
            }
        }
        return Frame(relPc, fn, off, file, build)
    }

    private class Reader(private val b: ByteArray, private var pos: Int = 0, private val end: Int = b.size) {
        fun done() = pos >= end
        fun tag(): Pair<Int, Int> { val t = varint(); return (t ushr 3).toInt() to (t and 7).toInt() }
        fun varint(): Long {
            var result = 0L; var shift = 0
            while (true) {
                require(pos < end && shift < 64)
                val c = b[pos++].toInt() and 0xff
                result = result or ((c and 0x7f).toLong() shl shift)
                if (c < 0x80) return result
                shift += 7
            }
        }
        private fun length(): Int { val n = varint(); require(n in 0..(end - pos).toLong()); return n.toInt() }
        fun sub(): Reader { val n = length(); val r = Reader(b, pos, pos + n); pos += n; return r }
        fun string(): String { val n = length(); val s = String(b, pos, n, Charsets.UTF_8); pos += n; return s }
        fun skip(type: Int) {
            when (type) {
                0 -> varint()
                1 -> { require(end - pos >= 8); pos += 8 }
                2 -> { val n = length(); pos += n }
                5 -> { require(end - pos >= 4); pos += 4 }
                else -> throw IllegalArgumentException("wire type $type")
            }
        }
    }
}
