package com.example

import com.example.auth.PhoneAuthFormatter
import com.example.data.CafeFormatters
import com.google.firebase.Timestamp
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneAndDateFormatTest {

  @Test
  fun `normalizeToE164 formats syrian and international numbers`() {
    assertEquals("+963912345678", PhoneAuthFormatter.normalizeToE164("0912345678"))
    assertEquals("+963912345678", PhoneAuthFormatter.normalizeToE164("0912 345 678"))
    assertEquals("+963912345678", PhoneAuthFormatter.normalizeToE164("912345678"))
    assertEquals("+963912345678", PhoneAuthFormatter.normalizeToE164("+963912345678"))
    assertEquals("+963912345678", PhoneAuthFormatter.normalizeToE164("00963912345678"))
    assertNull(PhoneAuthFormatter.normalizeToE164("123"))
    assertNull(PhoneAuthFormatter.normalizeToE164(""))
  }

  @Test
  fun `formatOrderDateTime shows fallback when null and formatted date and time when present`() {
    assertEquals("قيد التسجيل الآن", CafeFormatters.formatOrderDateTime(null))
    val formatted = CafeFormatters.formatOrderDateTime(Timestamp(Date(1_750_000_000_000L)))
    assertTrue(formatted.contains("•"))
    assertNotEquals("قيد التسجيل الآن", formatted)
  }
}
