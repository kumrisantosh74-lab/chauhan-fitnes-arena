package com.example.util

/**
 * Pure Kotlin ISO/IEC 18004 QR Code encoder (Versions 1–10, Byte Mode, ECC Levels M & L)
 * and ISO/IEC 15417 Code-128B Barcode encoder.
 */
object BarcodeQrEncoder {

    const val ARENA_APP_URL =
        "https://ai.studio/apps/c4a7ffb2-8b4e-49a1-b03a-21240d665dd9?fullscreenApplet=true"

    data class QrMatrix(val size: Int, val modules: BooleanArray) {
        fun get(row: Int, col: Int): Boolean = modules[row * size + col]
    }

    private data class EcBlockSpec(
        val version: Int,
        val eccBits: Int, // 0b00 = M, 0b01 = L
        val ecPerBlock: Int,
        val group1Blocks: Int,
        val group1Data: Int,
        val group2Blocks: Int = 0,
        val group2Data: Int = 0
    ) {
        val totalDataCodewords: Int
            get() = group1Blocks * group1Data + group2Blocks * group2Data
        val maxBytePayload: Int
            get() = if (version <= 9) totalDataCodewords - 2 else totalDataCodewords - 3
    }

    // ISO/IEC 18004 Table 9 specs for Versions 1..10 at ECC Level M (15% recovery)
    private val ECC_M_SPECS = listOf(
        EcBlockSpec(version = 1, eccBits = 0b00, ecPerBlock = 10, group1Blocks = 1, group1Data = 16),
        EcBlockSpec(version = 2, eccBits = 0b00, ecPerBlock = 16, group1Blocks = 1, group1Data = 28),
        EcBlockSpec(version = 3, eccBits = 0b00, ecPerBlock = 26, group1Blocks = 1, group1Data = 44),
        EcBlockSpec(version = 4, eccBits = 0b00, ecPerBlock = 18, group1Blocks = 2, group1Data = 32),
        EcBlockSpec(version = 5, eccBits = 0b00, ecPerBlock = 24, group1Blocks = 2, group1Data = 43),
        EcBlockSpec(version = 6, eccBits = 0b00, ecPerBlock = 16, group1Blocks = 4, group1Data = 27),
        EcBlockSpec(version = 7, eccBits = 0b00, ecPerBlock = 18, group1Blocks = 4, group1Data = 31),
        EcBlockSpec(version = 8, eccBits = 0b00, ecPerBlock = 22, group1Blocks = 2, group1Data = 38, group2Blocks = 2, group2Data = 39),
        EcBlockSpec(version = 9, eccBits = 0b00, ecPerBlock = 22, group1Blocks = 3, group1Data = 36, group2Blocks = 2, group2Data = 37),
        EcBlockSpec(version = 10, eccBits = 0b00, ecPerBlock = 26, group1Blocks = 4, group1Data = 43, group2Blocks = 1, group2Data = 44)
    )

    // ISO/IEC 18004 Table 9 specs for Versions 1..10 at ECC Level L (7% recovery)
    private val ECC_L_SPECS = listOf(
        EcBlockSpec(version = 1, eccBits = 0b01, ecPerBlock = 7, group1Blocks = 1, group1Data = 19),
        EcBlockSpec(version = 2, eccBits = 0b01, ecPerBlock = 10, group1Blocks = 1, group1Data = 34),
        EcBlockSpec(version = 3, eccBits = 0b01, ecPerBlock = 15, group1Blocks = 1, group1Data = 55),
        EcBlockSpec(version = 4, eccBits = 0b01, ecPerBlock = 20, group1Blocks = 1, group1Data = 80),
        EcBlockSpec(version = 5, eccBits = 0b01, ecPerBlock = 26, group1Blocks = 1, group1Data = 108),
        EcBlockSpec(version = 6, eccBits = 0b01, ecPerBlock = 18, group1Blocks = 2, group1Data = 68),
        EcBlockSpec(version = 7, eccBits = 0b01, ecPerBlock = 20, group1Blocks = 2, group1Data = 78),
        EcBlockSpec(version = 8, eccBits = 0b01, ecPerBlock = 24, group1Blocks = 2, group1Data = 97),
        EcBlockSpec(version = 9, eccBits = 0b01, ecPerBlock = 30, group1Blocks = 2, group1Data = 116),
        EcBlockSpec(version = 10, eccBits = 0b01, ecPerBlock = 18, group1Blocks = 2, group1Data = 68, group2Blocks = 2, group2Data = 69)
    )

    private val ALIGNMENT_CENTERS = mapOf(
        1 to intArrayOf(),
        2 to intArrayOf(6, 18),
        3 to intArrayOf(6, 22),
        4 to intArrayOf(6, 26),
        5 to intArrayOf(6, 30),
        6 to intArrayOf(6, 34),
        7 to intArrayOf(6, 22, 38),
        8 to intArrayOf(6, 24, 42),
        9 to intArrayOf(6, 26, 46),
        10 to intArrayOf(6, 28, 50)
    )

    private val REMAINDER_BITS = mapOf(
        1 to 0, 2 to 7, 3 to 7, 4 to 7, 5 to 7, 6 to 7, 7 to 0, 8 to 0, 9 to 0, 10 to 0
    )

    /**
     * Encodes up to 53 UTF-8 bytes into a standard scannable 29x29 QR Code (Version 3-L).
     */
    fun encodeQrV3L(text: String): QrMatrix {
        val rawBytes = text.toByteArray(Charsets.UTF_8)
        val payload = if (rawBytes.size > 53) rawBytes.copyOf(53) else rawBytes
        return encodeWithSpec(payload, ECC_L_SPECS[2])
    }

    /**
     * Automatically selects the smallest ISO/IEC 18004 QR Version (1..10) that fits [text]
     * in UTF-8 Byte Mode (preferring ECC Level M for reliable scanning, falling back to Level L for very long links).
     */
    fun encodeQr(text: String, preferMediumEcc: Boolean = true): QrMatrix {
        val rawBytes = text.toByteArray(Charsets.UTF_8)
        val spec = if (preferMediumEcc) {
            ECC_M_SPECS.firstOrNull { rawBytes.size <= it.maxBytePayload }
                ?: ECC_L_SPECS.firstOrNull { rawBytes.size <= it.maxBytePayload }
                ?: ECC_L_SPECS.last()
        } else {
            ECC_L_SPECS.firstOrNull { rawBytes.size <= it.maxBytePayload }
                ?: ECC_L_SPECS.last()
        }
        val payload = if (rawBytes.size > spec.maxBytePayload) rawBytes.copyOf(spec.maxBytePayload) else rawBytes
        return encodeWithSpec(payload, spec)
    }

    private fun encodeWithSpec(payload: ByteArray, spec: EcBlockSpec): QrMatrix {
        val totalDataCodewords = spec.totalDataCodewords
        val countBits = if (spec.version <= 9) 8 else 16

        // 1. Build bit stream: Mode 0100 (Byte), length, payload, terminator, pad bytes
        val bits = ArrayList<Int>(totalDataCodewords * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bits.add((value ushr i) and 1)
            }
        }

        appendBits(0b0100, 4) // Byte mode
        appendBits(payload.size, countBits)
        for (b in payload) {
            appendBits(b.toInt() and 0xFF, 8)
        }

        val maxDataBits = totalDataCodewords * 8
        val terminatorLen = minOf(4, maxDataBits - bits.size)
        appendBits(0, terminatorLen)
        while (bits.size % 8 != 0) bits.add(0)

        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        while (bits.size < maxDataBits) {
            appendBits(padBytes[padIdx % 2], 8)
            padIdx++
        }

        val dataCodewords = IntArray(totalDataCodewords) { i ->
            var v = 0
            for (b in 0 until 8) {
                v = (v shl 1) or bits[i * 8 + b]
            }
            v
        }

        // 2. Split into RS blocks & compute ECC
        val dataBlocks = ArrayList<IntArray>(spec.group1Blocks + spec.group2Blocks)
        val ecBlocks = ArrayList<IntArray>(spec.group1Blocks + spec.group2Blocks)
        var offset = 0
        repeat(spec.group1Blocks) {
            val block = dataCodewords.copyOfRange(offset, offset + spec.group1Data)
            offset += spec.group1Data
            dataBlocks.add(block)
            ecBlocks.add(computeReedSolomon(block, spec.ecPerBlock))
        }
        repeat(spec.group2Blocks) {
            val block = dataCodewords.copyOfRange(offset, offset + spec.group2Data)
            offset += spec.group2Data
            dataBlocks.add(block)
            ecBlocks.add(computeReedSolomon(block, spec.ecPerBlock))
        }

        // 3. Interleave data codewords, then EC codewords
        val totalCodewords = totalDataCodewords + (dataBlocks.size * spec.ecPerBlock)
        val allCodewords = ArrayList<Int>(totalCodewords)
        val maxBlockDataLen = maxOf(spec.group1Data, spec.group2Data)
        for (i in 0 until maxBlockDataLen) {
            for (block in dataBlocks) {
                if (i < block.size) allCodewords.add(block[i])
            }
        }
        for (i in 0 until spec.ecPerBlock) {
            for (ec in ecBlocks) {
                allCodewords.add(ec[i])
            }
        }

        // 4. Convert to bitstream + version remainder bits
        val remainder = REMAINDER_BITS[spec.version] ?: 0
        val fullBits = ArrayList<Int>(allCodewords.size * 8 + remainder)
        for (cw in allCodewords) {
            for (b in 7 downTo 0) fullBits.add((cw ushr b) and 1)
        }
        repeat(remainder) { fullBits.add(0) }

        // 5. Build function patterns matrix
        val size = spec.version * 4 + 17
        val functionMask = BooleanArray(size * size)
        val baseModules = BooleanArray(size * size)

        fun setFunc(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until size && c in 0 until size) {
                functionMask[r * size + c] = true
                baseModules[r * size + c] = dark
            }
        }

        fun drawFinder(top: Int, left: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = top + dr
                    val c = left + dc
                    if (r !in 0 until size || c !in 0 until size) continue
                    val isDark = dr in 0..6 && dc in 0..6 && (
                        dr == 0 || dr == 6 || dc == 0 || dc == 6 ||
                            (dr in 2..4 && dc in 2..4)
                        )
                    setFunc(r, c, isDark)
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(0, size - 7)
        drawFinder(size - 7, 0)

        // Alignment patterns (Version >= 2)
        val centers = ALIGNMENT_CENTERS[spec.version] ?: intArrayOf()
        for (cr in centers) {
            for (cc in centers) {
                val overlapsFinder =
                    (cr <= 8 && cc <= 8) ||
                        (cr <= 8 && cc >= size - 8) ||
                        (cr >= size - 8 && cc <= 8)
                if (overlapsFinder) continue
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        val isDark = dr == -2 || dr == 2 || dc == -2 || dc == 2 || (dr == 0 && dc == 0)
                        setFunc(cr + dr, cc + dc, isDark)
                    }
                }
            }
        }

        // Timing patterns
        for (i in 8 until size - 8) {
            val dark = (i % 2 == 0)
            if (!functionMask[6 * size + i]) setFunc(6, i, dark)
            if (!functionMask[i * size + 6]) setFunc(i, 6, dark)
        }

        // Dark module at (4*version + 9, 8)
        setFunc(4 * spec.version + 9, 8, true)

        // Reserve format information cells
        for (i in 0..8) {
            if (i != 6) {
                functionMask[8 * size + i] = true
                functionMask[i * size + 8] = true
            }
        }
        for (i in 0..7) {
            functionMask[8 * size + (size - 1 - i)] = true
        }
        for (i in 0..6) {
            functionMask[(size - 1 - i) * size + 8] = true
        }

        // Version information (Version >= 7)
        if (spec.version >= 7) {
            writeVersionBits(baseModules, functionMask, size, spec.version)
        }

        // 6. Place data bits in zig-zag order
        var bitIdx = 0
        var col = size - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col--
            for (step in 0 until size) {
                val r = if (upward) size - 1 - step else step
                for (dc in 0..1) {
                    val c = col - dc
                    if (!functionMask[r * size + c]) {
                        val bit = if (bitIdx < fullBits.size) fullBits[bitIdx++] == 1 else false
                        baseModules[r * size + c] = bit
                    }
                }
            }
            upward = !upward
            col -= 2
        }

        // 7. Evaluate all 8 masks and choose lowest ISO/IEC 18004 penalty
        var bestPenalty = Int.MAX_VALUE
        var bestGrid = baseModules

        for (maskId in 0..7) {
            val candidate = baseModules.copyOf()
            for (r in 0 until size) {
                for (c in 0 until size) {
                    if (!functionMask[r * size + c] && shouldInvert(maskId, r, c)) {
                        candidate[r * size + c] = !candidate[r * size + c]
                    }
                }
            }
            writeFormatBits(candidate, size, eccLevel = spec.eccBits, maskId = maskId)
            val penalty = calculatePenalty(candidate, size)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestGrid = candidate
            }
        }

        return QrMatrix(size, bestGrid)
    }

    private fun shouldInvert(mask: Int, r: Int, c: Int): Boolean = when (mask) {
        0 -> (r + c) % 2 == 0
        1 -> r % 2 == 0
        2 -> c % 3 == 0
        3 -> (r + c) % 3 == 0
        4 -> (r / 2 + c / 3) % 2 == 0
        5 -> ((r * c) % 2) + ((r * c) % 3) == 0
        6 -> (((r * c) % 2) + ((r * c) % 3)) % 2 == 0
        7 -> (((r + c) % 2) + ((r * c) % 3)) % 2 == 0
        else -> false
    }

    /**
     * Writes 15-bit BCH + masked Format Information in strict ISO/IEC 18004 order:
     * Bit 14 (MSB) at (8,0) & (size-1,8) down to Bit 0 (LSB) at (0,8) & (8,size-1).
     */
    private fun writeFormatBits(grid: BooleanArray, size: Int, eccLevel: Int, maskId: Int) {
        val data = (eccLevel shl 3) or maskId
        var rem = data shl 10
        val poly = 0b10100110111
        for (i in 14 downTo 10) {
            if (((rem ushr i) and 1) != 0) {
                rem = rem xor (poly shl (i - 10))
            }
        }
        val format = ((data shl 10) or rem) xor 0b101010000010010

        fun bitAt(pos: Int): Boolean = ((format ushr pos) and 1) == 1

        // Bits 14..9 -> top-left row 8 cols 0..5, and bottom-left col 8 rows (size-1)..(size-6)
        for (idx in 0..5) {
            val b = bitAt(14 - idx)
            grid[8 * size + idx] = b
            grid[(size - 1 - idx) * size + 8] = b
        }
        // Bit 8 -> (8, 7) and (size - 7, 8)
        grid[8 * size + 7] = bitAt(8)
        grid[(size - 7) * size + 8] = bitAt(8)

        // Bit 7 -> (8, 8) and (8, size - 8)
        grid[8 * size + 8] = bitAt(7)
        grid[8 * size + (size - 8)] = bitAt(7)

        // Bit 6 -> (7, 8) and (8, size - 7)
        grid[7 * size + 8] = bitAt(6)
        grid[8 * size + (size - 7)] = bitAt(6)

        // Bits 5..0 -> top-left col 8 rows 5..0, and top-right row 8 cols (size-6)..(size-1)
        for (idx in 0..5) {
            val b = bitAt(5 - idx)
            grid[(5 - idx) * size + 8] = b
            grid[8 * size + (size - 6 + idx)] = b
        }
    }

    private fun writeVersionBits(grid: BooleanArray, functionMask: BooleanArray, size: Int, version: Int) {
        var rem = version shl 12
        val poly = 0b1111100100101
        for (i in 17 downTo 12) {
            if (((rem ushr i) and 1) != 0) {
                rem = rem xor (poly shl (i - 12))
            }
        }
        val versionInfo = (version shl 12) or rem
        for (i in 0 until 18) {
            val bit = ((versionInfo ushr i) and 1) == 1
            val a = i / 3
            val b = size - 11 + (i % 3)
            // Top-right 6x3 block
            functionMask[a * size + b] = true
            grid[a * size + b] = bit
            // Bottom-left 3x6 block
            functionMask[b * size + a] = true
            grid[b * size + a] = bit
        }
    }

    private fun calculatePenalty(grid: BooleanArray, size: Int): Int {
        var penalty = 0
        // Rule 1: 5+ consecutive same color in row/col
        for (r in 0 until size) {
            var run = 1
            for (c in 1 until size) {
                if (grid[r * size + c] == grid[r * size + c - 1]) {
                    run++
                    if (run == 5) penalty += 3 else if (run > 5) penalty += 1
                } else run = 1
            }
        }
        for (c in 0 until size) {
            var run = 1
            for (r in 1 until size) {
                if (grid[r * size + c] == grid[(r - 1) * size + c]) {
                    run++
                    if (run == 5) penalty += 3 else if (run > 5) penalty += 1
                } else run = 1
            }
        }
        // Rule 2: 2x2 blocks
        for (r in 0 until size - 1) {
            for (c in 0 until size - 1) {
                val color = grid[r * size + c]
                if (color == grid[r * size + c + 1] &&
                    color == grid[(r + 1) * size + c] &&
                    color == grid[(r + 1) * size + c + 1]
                ) penalty += 3
            }
        }
        // Rule 3: 1:1:3:1:1 finder-like ratio (D L DDD L D) with 4 light modules before or after
        for (r in 0 until size) {
            for (c in 0..size - 11) {
                if (matchesRule3Row(grid, size, r, c)) penalty += 40
            }
        }
        for (c in 0 until size) {
            for (r in 0..size - 11) {
                if (matchesRule3Col(grid, size, r, c)) penalty += 40
            }
        }
        // Rule 4: dark ratio
        val darkCount = grid.count { it }
        val percent = (darkCount * 100) / (size * size)
        val prev5 = (percent / 5) * 5
        val next5 = prev5 + 5
        penalty += minOf(kotlin.math.abs(prev5 - 50) / 5, kotlin.math.abs(next5 - 50) / 5) * 10
        return penalty
    }

    private fun matchesRule3Row(grid: BooleanArray, size: Int, r: Int, c: Int): Boolean {
        val base = r * size + c
        val patternA = !grid[base] && !grid[base + 1] && !grid[base + 2] && !grid[base + 3] &&
            grid[base + 4] && !grid[base + 5] && grid[base + 6] && grid[base + 7] &&
            grid[base + 8] && !grid[base + 9] && grid[base + 10]
        val patternB = grid[base] && !grid[base + 1] && grid[base + 2] && grid[base + 3] &&
            grid[base + 4] && !grid[base + 5] && grid[base + 6] &&
            !grid[base + 7] && !grid[base + 8] && !grid[base + 9] && !grid[base + 10]
        return patternA || patternB
    }

    private fun matchesRule3Col(grid: BooleanArray, size: Int, r: Int, c: Int): Boolean {
        fun g(dr: Int) = grid[(r + dr) * size + c]
        val patternA = !g(0) && !g(1) && !g(2) && !g(3) &&
            g(4) && !g(5) && g(6) && g(7) && g(8) && !g(9) && g(10)
        val patternB = g(0) && !g(1) && g(2) && g(3) && g(4) && !g(5) && g(6) &&
            !g(7) && !g(8) && !g(9) && !g(10)
        return patternA || patternB
    }

    private fun computeReedSolomon(data: IntArray, ecCount: Int): IntArray {
        val gfExp = IntArray(512)
        val gfLog = IntArray(256)
        var x = 1
        for (i in 0 until 255) {
            gfExp[i] = x
            gfLog[x] = i
            x = x shl 1
            if ((x and 0x100) != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) gfExp[i] = gfExp[i - 255]

        fun gfMul(a: Int, b: Int): Int {
            if (a == 0 || b == 0) return 0
            return gfExp[gfLog[a] + gfLog[b]]
        }

        // Build generator polynomial
        var gen = intArrayOf(1)
        for (i in 0 until ecCount) {
            val next = IntArray(gen.size + 1)
            val root = gfExp[i]
            for (j in gen.indices) {
                next[j] = next[j] xor gen[j]
                next[j + 1] = next[j + 1] xor gfMul(gen[j], root)
            }
            gen = next
        }

        val work = IntArray(data.size + ecCount)
        System.arraycopy(data, 0, work, 0, data.size)
        for (i in data.indices) {
            val factor = work[i]
            if (factor != 0) {
                for (j in gen.indices) {
                    work[i + j] = work[i + j] xor gfMul(gen[j], factor)
                }
            }
        }
        return work.copyOfRange(data.size, work.size)
    }

    /**
     * Encodes printable ASCII (e.g. "CFA001") into Code-128B module sequence (true = black bar, false = space).
     */
    fun encodeCode128B(text: String): List<Boolean> {
        val clean = text.filter { it.code in 32..126 }.ifBlank { "CFA001" }
        val codes = ArrayList<Int>(clean.length + 3)
        val startB = 104
        codes.add(startB)
        var checksum = startB
        clean.forEachIndexed { index, ch ->
            val value = ch.code - 32
            codes.add(value)
            checksum += value * (index + 1)
        }
        codes.add(checksum % 103)
        codes.add(106) // Stop symbol

        val modules = ArrayList<Boolean>(codes.size * 11 + 2)
        for (code in codes) {
            val pattern = CODE128_PATTERNS[code]
            var isBar = true
            for (ch in pattern) {
                val width = ch - '0'
                repeat(width) { modules.add(isBar) }
                isBar = !isBar
            }
        }
        return modules
    }

    private val CODE128_PATTERNS = arrayOf(
        "212222", "222122", "222221", "121223", "121322", "131222", "122213", "122312", "132212", "221213",
        "221312", "231212", "112232", "122132", "122231", "113222", "123122", "123221", "223211", "221132",
        "221231", "213212", "223112", "312131", "311222", "321122", "321221", "312212", "322112", "322211",
        "212123", "212321", "232121", "111323", "131123", "131321", "112313", "132113", "132311", "211313",
        "231113", "231311", "112133", "112331", "132131", "113123", "113321", "133121", "313121", "211331",
        "231131", "213113", "213311", "213131", "311123", "311321", "331121", "312113", "312311", "332111",
        "314111", "221411", "431111", "111224", "111422", "121124", "121421", "141122", "141221", "112214",
        "112412", "122114", "122411", "142112", "142211", "241211", "221114", "413111", "241112", "134111",
        "111242", "121142", "121241", "114212", "124112", "124211", "411212", "421112", "421211", "212141",
        "214121", "412121", "111143", "111341", "131141", "114113", "114311", "411113", "411311", "113141",
        "114131", "311141", "411131", "211412", "211214", "211232", "2331112"
    )
}
