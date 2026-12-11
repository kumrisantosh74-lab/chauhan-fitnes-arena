package com.example

import com.example.data.cloud.ArenaBackupSerializer
import com.example.data.model.AttendanceEntity
import com.example.data.model.ManagerPermissionsEntity
import com.example.data.model.MemberCounterEntity
import com.example.data.model.MemberEntity
import com.example.data.model.MembershipPlanEntity
import com.example.data.model.MembershipStatus
import com.example.data.model.NotificationSettingsEntity
import com.example.data.model.PaymentEntity
import com.example.data.model.StaffAccountEntity
import com.example.util.ArenaFormatters
import com.example.util.SecurityUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArenaDomainUnitTest {

    @Test
    fun `password hashing uses random salt and verifies accurately`() {
        val hashA = SecurityUtils.hashSecret("9001")
        val hashB = SecurityUtils.hashSecret("9001")
        assertFalse(hashA == hashB)
        assertTrue(SecurityUtils.verifySecret("9001", hashA))
        assertFalse(SecurityUtils.verifySecret("8001", hashA))
    }

    @Test
    fun `unique CFA member ID formatting pads up to 999 and scales cleanly`() {
        assertEquals("CFA001", SecurityUtils.formatMemberId(1))
        assertEquals("CFA004", SecurityUtils.formatMemberId(4))
        assertEquals("CFA099", SecurityUtils.formatMemberId(99))
        assertEquals("CFA1000", SecurityUtils.formatMemberId(1000))
    }

    @Test
    fun `indian phone normalization validates 10-digit numbers`() {
        assertEquals("9811223344", SecurityUtils.normalizePhone("+91 98112-23344"))
        assertEquals("9876543210", SecurityUtils.normalizePhone("09876543210"))
        assertTrue(SecurityUtils.isValidIndianMobile("+919811223344"))
        assertFalse(SecurityUtils.isValidIndianMobile("12345"))
    }

    @Test
    fun `inr currency formatting formats gym fees correctly`() {
        assertEquals("₹900", ArenaFormatters.formatInr(900))
        assertEquals("₹2,500", ArenaFormatters.formatInr(2500))
    }

    @Test
    fun `member computed status distinguishes active expiring overdue and deactivated`() {
        val now = 1_700_000_000_000L
        val day = 24L * 60L * 60L * 1000L
        val base = MemberEntity(
            memberId = "CFA001",
            fullName = "Rohit Verma",
            contactNumber = "9811223344",
            passwordHash = "salt:hash",
            registrationDate = now - 30 * day,
            planId = "plan_monthly",
            planName = "Monthly Membership",
            planFeeInr = 900,
            membershipStartDate = now - 30 * day,
            lastPaymentDate = now - 30 * day,
            nextFeeDueDate = now + 20 * day,
            isDeactivated = false
        )

        assertEquals(MembershipStatus.ACTIVE, base.computeStatus(now))
        assertEquals(MembershipStatus.EXPIRING_SOON, base.copy(nextFeeDueDate = now + 3 * day).computeStatus(now))
        assertEquals(MembershipStatus.OVERDUE, base.copy(nextFeeDueDate = now - 2 * day).computeStatus(now))
        assertEquals(MembershipStatus.DEACTIVATED, base.copy(isDeactivated = true).computeStatus(now))
    }

    @Test
    fun `qr code v3 encoder produces 29x29 matrix with valid finder corners and decodes cleanly`() {
        val payload = "CFA|CFA001|ACTIVE|2027-02-05"
        val qr = com.example.util.BarcodeQrEncoder.encodeQrV3L(payload)
        assertEquals(29, qr.size)
        assertEquals(29 * 29, qr.modules.size)
        assertTrue(qr.get(0, 0))
        assertTrue(qr.get(3, 3))
        assertFalse(qr.get(7, 0))
        assertTrue(qr.get(0, 28))
        assertTrue(qr.get(28, 0))
        assertEquals(payload, decodeQrForVerification(qr, version = 3, ecPerBlock = 15, blockDataSizes = listOf(55)))
    }

    @Test
    fun `app url qr encoder produces valid 37x37 v5-m matrix and round-trip decodes exact url`() {
        val url = com.example.util.BarcodeQrEncoder.ARENA_APP_URL
        assertEquals("https://ai.studio/apps/c4a7ffb2-8b4e-49a1-b03a-21240d665dd9?fullscreenApplet=true", url)
        val qr = com.example.util.BarcodeQrEncoder.encodeQr(url)
        assertEquals(37, qr.size) // Version 5 (5*4 + 17 = 37)
        // Finder patterns + alignment pattern at (30,30) + dark module (29,8)
        assertTrue(qr.get(0, 0))
        assertTrue(qr.get(30, 30))
        assertFalse(qr.get(31, 30))
        assertTrue(qr.get(32, 30))
        assertTrue(qr.get(29, 8))

        val decoded = decodeQrForVerification(
            qr = qr,
            version = 5,
            ecPerBlock = 24,
            blockDataSizes = listOf(43, 43)
        )
        assertEquals(url, decoded)
    }

    @Test
    fun `code 128b barcode encodes CFA001 with exact symbol module count`() {
        val modules = com.example.util.BarcodeQrEncoder.encodeCode128B("CFA001")
        // Start (11) + 6 chars * 11 + Checksum (11) + Stop (13) = 101 modules
        assertEquals(101, modules.size)
        assertTrue(modules.first())
        assertTrue(modules.last())
    }

    @Test
    fun `pre-migration backup serializer preserves all original record IDs and gym data`() {
        val now = 1_750_000_000_000L
        val member = MemberEntity(
            memberId = "CFA005",
            fullName = "Rahul Sharma",
            contactNumber = "9811223344",
            passwordHash = "salt:hash",
            registrationDate = now,
            planId = "plan_monthly",
            planName = "Monthly Membership",
            planFeeInr = 900,
            membershipStartDate = now,
            lastPaymentDate = now,
            nextFeeDueDate = now + 30L * 86400000L,
            isDeactivated = false
        )
        val payment = PaymentEntity(
            receiptNumber = "CFA-RCP-202612-0010",
            memberId = "CFA005",
            memberName = "Rahul Sharma",
            planId = "plan_monthly",
            planName = "Monthly Membership",
            amountInr = 900,
            paymentMethod = "UPI",
            paymentStatus = "PAID",
            transactionRef = "UPI-777",
            paymentDate = now,
            periodStartDate = now,
            periodEndDate = now + 30L * 86400000L,
            recordedByRole = "OWNER",
            recordedByName = "Mr. Anku Chauhan"
        )
        val json = ArenaBackupSerializer.buildBackupJson(
            exportedAt = now,
            plans = listOf(MembershipPlanEntity("plan_monthly", "Monthly Membership", 1, 900, "Full access")),
            staffAccounts = listOf(StaffAccountEntity("OWNER", "Mr. Anku Chauhan", "anku.chauhan", "hash")),
            members = listOf(member),
            payments = listOf(payment),
            attendance = listOf(AttendanceEntity(memberId = "CFA005", memberName = "Rahul Sharma", dateKey = "2026-12-10", checkInTime = now, markedByName = "Kartik Sharma")),
            permissions = ManagerPermissionsEntity(managerEmail = "kartik@example.com"),
            notifications = NotificationSettingsEntity(),
            counter = MemberCounterEntity(nextMemberNumber = 6, nextReceiptNumber = 11)
        )
        assertTrue(json.contains("\"memberId\": \"CFA005\""))
        assertTrue(json.contains("\"receiptNumber\": \"CFA-RCP-202612-0010\""))
        assertTrue(json.contains("\"dateKey\": \"2026-12-10\""))
        assertTrue(json.contains("\"managerEmail\": \"kartik@example.com\""))
    }

    private fun decodeQrForVerification(
        qr: com.example.util.BarcodeQrEncoder.QrMatrix,
        version: Int,
        ecPerBlock: Int,
        blockDataSizes: List<Int>
    ): String {
        val size = qr.size

        // 1. Read both copies of 15-bit format info (MSB bit 14 down to LSB bit 0)
        var fmtA = 0
        for (idx in 0..5) fmtA = (fmtA shl 1) or if (qr.get(8, idx)) 1 else 0
        fmtA = (fmtA shl 1) or if (qr.get(8, 7)) 1 else 0
        fmtA = (fmtA shl 1) or if (qr.get(8, 8)) 1 else 0
        fmtA = (fmtA shl 1) or if (qr.get(7, 8)) 1 else 0
        for (idx in 0..5) fmtA = (fmtA shl 1) or if (qr.get(5 - idx, 8)) 1 else 0

        var fmtB = 0
        for (idx in 0..6) fmtB = (fmtB shl 1) or if (qr.get(size - 1 - idx, 8)) 1 else 0
        for (idx in 0..7) fmtB = (fmtB shl 1) or if (qr.get(8, size - 8 + idx)) 1 else 0

        assertEquals("Both format copies must match", fmtA, fmtB)
        val unmaskedFmt = fmtA xor 0b101010000010010
        var rem = unmaskedFmt
        for (i in 14 downTo 10) {
            if (((rem ushr i) and 1) != 0) rem = rem xor (0b10100110111 shl (i - 10))
        }
        assertEquals("Format BCH syndrome must be 0", 0, rem)
        val maskId = (unmaskedFmt ushr 10) and 0b111

        // 2. Build function mask independently
        val fn = BooleanArray(size * size)
        fun markFinder(top: Int, left: Int) {
            for (dr in -1..7) for (dc in -1..7) {
                val r = top + dr
                val c = left + dc
                if (r in 0 until size && c in 0 until size) fn[r * size + c] = true
            }
        }
        markFinder(0, 0)
        markFinder(0, size - 7)
        markFinder(size - 7, 0)

        val alignCenter = if (version == 3) 22 else 30
        for (dr in -2..2) for (dc in -2..2) fn[(alignCenter + dr) * size + (alignCenter + dc)] = true
        for (i in 8 until size - 8) {
            fn[6 * size + i] = true
            fn[i * size + 6] = true
        }
        fn[(4 * version + 9) * size + 8] = true
        for (i in 0..8) if (i != 6) {
            fn[8 * size + i] = true
            fn[i * size + 8] = true
        }
        for (i in 0..7) fn[8 * size + (size - 1 - i)] = true
        for (i in 0..6) fn[(size - 1 - i) * size + 8] = true

        fun shouldInvert(r: Int, c: Int): Boolean = when (maskId) {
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

        // 3. Extract zig-zag data + ECC bitstream
        val bits = ArrayList<Int>()
        var col = size - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col--
            for (step in 0 until size) {
                val r = if (upward) size - 1 - step else step
                for (dc in 0..1) {
                    val c = col - dc
                    if (!fn[r * size + c]) {
                        val raw = qr.get(r, c)
                        val bit = if (shouldInvert(r, c)) !raw else raw
                        bits.add(if (bit) 1 else 0)
                    }
                }
            }
            upward = !upward
            col -= 2
        }

        val totalCw = blockDataSizes.sum() + blockDataSizes.size * ecPerBlock
        val cw = IntArray(totalCw) { i ->
            var v = 0
            for (b in 0 until 8) v = (v shl 1) or bits[i * 8 + b]
            v
        }

        // 4. De-interleave data & EC blocks and verify RS syndrome == 0 for every block
        val dataBlocks = blockDataSizes.map { IntArray(it) }
        val ecBlocks = blockDataSizes.map { IntArray(ecPerBlock) }
        var cursor = 0
        val maxData = blockDataSizes.max()
        for (i in 0 until maxData) {
            for (b in blockDataSizes.indices) {
                if (i < blockDataSizes[b]) dataBlocks[b][i] = cw[cursor++]
            }
        }
        for (i in 0 until ecPerBlock) {
            for (b in blockDataSizes.indices) {
                ecBlocks[b][i] = cw[cursor++]
            }
        }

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
        fun gfMul(a: Int, b: Int): Int = if (a == 0 || b == 0) 0 else gfExp[gfLog[a] + gfLog[b]]

        for (b in blockDataSizes.indices) {
            val fullBlock = dataBlocks[b] + ecBlocks[b]
            for (root in 0 until ecPerBlock) {
                var eval = 0
                val alpha = gfExp[root]
                for (coeff in fullBlock) {
                    eval = gfMul(eval, alpha) xor coeff
                }
                assertEquals("RS syndrome must be 0 for block $b root $root", 0, eval)
            }
        }

        // 5. Reassemble data bitstream and decode Byte-mode string
        val dataBits = ArrayList<Int>()
        for (block in dataBlocks) {
            for (v in block) for (bit in 7 downTo 0) dataBits.add((v ushr bit) and 1)
        }
        fun readInt(start: Int, len: Int): Int {
            var res = 0
            for (i in 0 until len) res = (res shl 1) or dataBits[start + i]
            return res
        }
        assertEquals(0b0100, readInt(0, 4)) // Byte mode
        val byteLen = readInt(4, 8)
        val decodedBytes = ByteArray(byteLen) { idx ->
            readInt(12 + idx * 8, 8).toByte()
        }
        return String(decodedBytes, Charsets.UTF_8)
    }
}
