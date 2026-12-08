package com.example

import com.example.data.model.Cow
import com.example.data.model.VaccinationDueBucket
import com.example.util.DateUtils
import com.example.util.QrCodeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GauMitraLogicTest {

    @Test
    fun `vaccination classification respects lead days and completion`() {
        val today = DateUtils.todayIso()
        val leadDays = listOf(7, 3, 1)

        assertEquals(
            VaccinationDueBucket.COMPLETED,
            DateUtils.classifyVaccination(DateUtils.addDaysIso(today, -5), completed = true, leadDays = leadDays)
        )
        assertEquals(
            VaccinationDueBucket.OVERDUE,
            DateUtils.classifyVaccination(DateUtils.addDaysIso(today, -2), completed = false, leadDays = leadDays)
        )
        assertEquals(
            VaccinationDueBucket.DUE_TODAY,
            DateUtils.classifyVaccination(today, completed = false, leadDays = leadDays)
        )
        assertEquals(
            VaccinationDueBucket.UPCOMING,
            DateUtils.classifyVaccination(DateUtils.addDaysIso(today, 5), completed = false, leadDays = leadDays)
        )
        assertEquals(
            VaccinationDueBucket.SCHEDULED_LATER,
            DateUtils.classifyVaccination(DateUtils.addDaysIso(today, 20), completed = false, leadDays = leadDays)
        )
    }

    @Test
    fun `qr payload contains only cow identifiers and parses cleanly`() {
        val cow = Cow(
            id = "doc_lakshmi_123",
            cowCode = "GM001",
            name = "Lakshmi",
            purchasePrice = 68000.0,
            notes = "Private medical note"
        )
        val payload = QrCodeUtils.buildCowQrPayload(cow)
        assertFalse(payload.contains("68000"))
        assertFalse(payload.contains("medical", ignoreCase = true))

        val parsedUrl = QrCodeUtils.parseCowQrPayload(payload)
        assertEquals("doc_lakshmi_123", parsedUrl.cowDocId)
        assertEquals("GM001", parsedUrl.cowCode)

        val parsedPlain = QrCodeUtils.parseCowQrPayload("GM002")
        assertEquals("GM002", parsedPlain.cowCode)

        val qrBitmap = QrCodeUtils.generateQrBitmap(payload, 256)
        assertNotNull(qrBitmap)
        assertTrue(qrBitmap!!.width == 256)
    }

    @Test
    fun `currency and milk formatting match farm conventions`() {
        assertTrue(DateUtils.formatInr(1850.0).startsWith("₹"))
        assertEquals("14 L", DateUtils.formatLitres(14.0))
        assertEquals("14.5 L", DateUtils.formatLitres(14.5))
    }

    @Test
    fun `esp32 online status uses 2 minute recency window`() {
        val now = 1_700_000_000_000L
        assertFalse(DateUtils.isDeviceOnline(null, now))
        assertTrue(DateUtils.isDeviceOnline(now - 30_000L, now))
        assertTrue(DateUtils.isDeviceOnline(now - 120_000L, now))
        assertFalse(DateUtils.isDeviceOnline(now - 120_001L, now))
        assertEquals("30s ago", DateUtils.formatRelativeLastSeen(now - 30_000L, now))
        assertEquals("3m ago", DateUtils.formatRelativeLastSeen(now - 180_000L, now))
        assertNotNull(DateUtils.parseIsoTimestampMillis("2026-12-01T14:00:00.000Z"))
        assertEquals(null, DateUtils.parseIsoTimestampMillis("not-a-timestamp"))
    }
}
