package __PACKAGE__

import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.InputStream
import java.net.URL
import java.net.URLConnection
import java.net.URLStreamHandler

/**
 * Reads the payload of a packed jar. `PackedJar` in the DevKit Gradle plugins writes the payload.
 *
 * This reader is a part of the generated entry point because the DevKit classes that load the
 * plugin are in the payload too.
 */
internal object DevKitPackedReader {
    private const val MAGIC = 0x444B5031

    /** @return the content of each file in the payload, by its path in the jar. */
    fun read(payload: InputStream): Map<String, ByteArray> {
        val data = DataInputStream(ByteArrayInputStream(LzmaDecoder(payload.readBytes()).decode()))
        check(data.readInt() == MAGIC) { "Unknown format of the packed DevKit payload." }
        val sizes = IntArray(data.readInt()) { data.readInt() }
        val index = List(data.readInt()) { data.readUTF() to data.readInt() }
        val blobs = sizes.map { ByteArray(it).also(data::readFully) }
        return index.associate { (name, blob) -> name to blobs[blob] }
    }

    /** @return a URL that opens [content]. Only this URL object can open it, not a copy. */
    fun url(name: String, content: ByteArray): URL {
        val handler =
            object : URLStreamHandler() {
                override fun openConnection(url: URL): URLConnection =
                    object : URLConnection(url) {
                        override fun connect() {}

                        override fun getInputStream(): InputStream = ByteArrayInputStream(content)

                        override fun getContentLength(): Int = content.size
                    }
            }
        @Suppress("DEPRECATION") // The replacement, `URL.of`, needs JVM 20.
        return URL("devkit-packed", null, -1, "/$name", handler)
    }
}

/**
 * Decodes a stream of the `.lzma` format that records its uncompressed size.
 *
 * The decoder follows the LZMA specification of the LZMA SDK. It writes the whole output into one
 * array. That array is also the dictionary, so the decoder ignores the dictionary size of the
 * header.
 */
private class LzmaDecoder(private val input: ByteArray) {
    private var inputPosition = 0
    private var range = -1
    private var code = 0
    private var probabilities = ShortArray(0)

    fun decode(): ByteArray {
        val properties = input[0].toInt() and 0xFF
        check(properties < 9 * 5 * 5) { MALFORMED }
        val lc = properties % 9
        val lp = properties / 9 % 5
        val pb = properties / 45
        var size = 0L
        for (i in 0 until 8) size = size or ((input[5 + i].toLong() and 0xFF) shl (8 * i))
        check(size in 0..Int.MAX_VALUE) { MALFORMED }
        val output = ByteArray(size.toInt())

        inputPosition = HEADER_SIZE
        check(input[inputPosition++] == 0.toByte()) { MALFORMED }
        repeat(4) { code = (code shl 8) or (input[inputPosition++].toInt() and 0xFF) }
        probabilities = ShortArray(LITERAL + (0x300 shl (lc + lp))) { INITIAL_PROBABILITY }

        val positionMask = (1 shl pb) - 1
        val literalPositionMask = (1 shl lp) - 1
        var state = 0
        var rep0 = 0
        var rep1 = 0
        var rep2 = 0
        var rep3 = 0
        var position = 0
        while (position < output.size) {
            val positionState = position and positionMask
            if (bit(IS_MATCH + (state shl 4) + positionState) == 0) {
                val previous = if (position == 0) 0 else output[position - 1].toInt() and 0xFF
                val context = ((position and literalPositionMask) shl lc) + (previous ushr (8 - lc))
                val base = LITERAL + 0x300 * context
                var symbol = 1
                if (state >= LITERAL_STATES) {
                    var matchByte = output[position - rep0 - 1].toInt() and 0xFF
                    do {
                        val matchBit = (matchByte ushr 7) and 1
                        matchByte = matchByte shl 1
                        val bit = bit(base + ((1 + matchBit) shl 8) + symbol)
                        symbol = (symbol shl 1) or bit
                    } while (matchBit == bit && symbol < 0x100)
                }
                while (symbol < 0x100) symbol = (symbol shl 1) or bit(base + symbol)
                output[position++] = symbol.toByte()
                state = if (state < 4) 0 else if (state < 10) state - 3 else state - 6
                continue
            }

            val length: Int
            if (bit(IS_REP + state) == 0) {
                rep3 = rep2
                rep2 = rep1
                rep1 = rep0
                length = MIN_MATCH_LENGTH + length(MATCH_LENGTH, positionState)
                state = if (state < LITERAL_STATES) 7 else 10
                val slot = tree(DISTANCE_SLOT + (minOf(length - MIN_MATCH_LENGTH, 3) shl 6), 6)
                if (slot < 4) {
                    rep0 = slot
                } else {
                    val directBits = (slot shr 1) - 1
                    rep0 = (2 or (slot and 1)) shl directBits
                    rep0 +=
                        if (slot < 14) reverseTree(DISTANCE + rep0 - slot - 1, directBits)
                        else (direct(directBits - 4) shl 4) + reverseTree(ALIGN, 4)
                }
            } else if (bit(IS_REP_G0 + state) == 0) {
                if (bit(IS_REP0_LONG + (state shl 4) + positionState) == 0) {
                    check(rep0 < position) { MALFORMED }
                    state = if (state < LITERAL_STATES) 9 else 11
                    output[position] = output[position - rep0 - 1]
                    position++
                    continue
                }
                length = MIN_MATCH_LENGTH + length(REP_LENGTH, positionState)
                state = if (state < LITERAL_STATES) 8 else 11
            } else {
                val distance: Int
                if (bit(IS_REP_G1 + state) == 0) {
                    distance = rep1
                } else {
                    if (bit(IS_REP_G2 + state) == 0) {
                        distance = rep2
                    } else {
                        distance = rep3
                        rep3 = rep2
                    }
                    rep2 = rep1
                }
                rep1 = rep0
                rep0 = distance
                length = MIN_MATCH_LENGTH + length(REP_LENGTH, positionState)
                state = if (state < LITERAL_STATES) 8 else 11
            }

            check(rep0 in 0 until position && length <= output.size - position) { MALFORMED }
            val from = position - rep0 - 1
            // The two ranges can overlap, so this must copy one byte at a time.
            for (i in 0 until length) output[position + i] = output[from + i]
            position += length
        }
        return output
    }

    private fun bit(index: Int): Int {
        val probability = probabilities[index].toInt()
        val bound = (range ushr 11) * probability
        val bit: Int
        if ((code xor Int.MIN_VALUE) < (bound xor Int.MIN_VALUE)) {
            range = bound
            probabilities[index] = (probability + ((2048 - probability) ushr 5)).toShort()
            bit = 0
        } else {
            range -= bound
            code -= bound
            probabilities[index] = (probability - (probability ushr 5)).toShort()
            bit = 1
        }
        normalize()
        return bit
    }

    private fun direct(bits: Int): Int {
        var result = 0
        repeat(bits) {
            range = range ushr 1
            val isZero = (code - range) ushr 31
            code -= range and (isZero - 1)
            result = (result shl 1) or (1 - isZero)
            normalize()
        }
        return result
    }

    private fun normalize() {
        if (range ushr 24 == 0) {
            range = range shl 8
            code = (code shl 8) or (input[inputPosition++].toInt() and 0xFF)
        }
    }

    private fun tree(base: Int, bits: Int): Int {
        var node = 1
        repeat(bits) { node = (node shl 1) or bit(base + node) }
        return node - (1 shl bits)
    }

    private fun reverseTree(base: Int, bits: Int): Int {
        var node = 1
        var symbol = 0
        for (i in 0 until bits) {
            val bit = bit(base + node)
            node = (node shl 1) or bit
            symbol = symbol or (bit shl i)
        }
        return symbol
    }

    private fun length(base: Int, positionState: Int): Int =
        when {
            bit(base) == 0 -> tree(base + 2 + (positionState shl 3), 3)
            bit(base + 1) == 0 -> 8 + tree(base + 130 + (positionState shl 3), 3)
            else -> 16 + tree(base + 258, 8)
        }

    private companion object {
        const val MALFORMED = "Malformed LZMA stream in the packed DevKit payload."
        const val HEADER_SIZE = 13
        const val INITIAL_PROBABILITY: Short = 1024
        const val MIN_MATCH_LENGTH = 2

        /** The states below this value follow a literal. */
        const val LITERAL_STATES = 7

        // The offset of each probability table in `probabilities`.
        const val IS_MATCH = 0
        const val IS_REP = 192
        const val IS_REP_G0 = 204
        const val IS_REP_G1 = 216
        const val IS_REP_G2 = 228
        const val IS_REP0_LONG = 240
        const val DISTANCE_SLOT = 432
        const val DISTANCE = 688
        const val ALIGN = 802
        const val MATCH_LENGTH = 818
        const val REP_LENGTH = 1332
        const val LITERAL = 1846
    }
}
