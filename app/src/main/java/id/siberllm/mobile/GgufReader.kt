package id.siberllm.mobile

import java.io.DataInputStream
import java.io.File

/** Membaca metadata di header GGUF (little-endian). */
fun readGguf(file: File): Map<String, Any> = DataInputStream(file.inputStream().buffered()).use { s ->
    fun int() = Integer.reverseBytes(s.readInt())
    fun long() = java.lang.Long.reverseBytes(s.readLong())
    fun skip(n: Long) {
        var left = n
        while (left > 0) {
            val done = s.skip(left)
            check(done > 0) { "File GGUF terpotong" }
            left -= done
        }
    }
    fun string(): String {
        val n = long()
        check(n in 0..1_000_000) { "File GGUF rusak" }
        return ByteArray(n.toInt()).also { s.readFully(it) }.decodeToString()
    }
    fun size(type: Int) = when (type) { 0, 1, 7 -> 1L; 2, 3 -> 2L; 4, 5, 6 -> 4L; 10, 11, 12 -> 8L; else -> error("Tipe GGUF $type") }

    check(int() == 0x46554747) { "Ini bukan file GGUF" }
    check(int() in 2..3) { "Versi GGUF tidak didukung" }
    check(long() in 1..1_000_000) { "Data model GGUF tidak valid" }
    val count = long()
    check(count in 1..1_000_000) { "Metadata GGUF tidak valid" }
    buildMap {
        repeat(count.toInt()) {
            val name = string()
            when (val type = int()) {
                4, 5 -> put(name, int().toLong())
                7 -> put(name, s.readBoolean())
                10, 11 -> put(name, long())
                8 -> put(name, string())
                9 -> {
                    val inner = int()
                    val n = long()
                    check(n in 0..file.length()) { "Metadata GGUF rusak" }
                    if (inner == 8) repeat(n.toInt()) { skip(long()) } else skip(n * size(inner))
                }
                else -> skip(size(type))
            }
        }
        check(s.read() != -1) { "File GGUF terpotong" }
    }
}
