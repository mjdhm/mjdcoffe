package com.example

import com.example.data.CafeFormatters
import com.example.data.UserProfile
import com.example.ui.screens.UserProfileLogic
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class UserProfileLogicTest {

  @Test
  fun validate_rejectsBlankRequiredFields() {
    val blankName =
      UserProfileLogic.validate(
        fullName = "   ",
        phone = "0912345678",
        shopName = "محل النور",
        floor = "الأول",
      )
    assertFalse(blankName.isValid)
    assertNotNull(blankName.nameError)

    val blankPhone =
      UserProfileLogic.validate(
        fullName = "أحمد علي",
        phone = "   ",
        shopName = "محل النور",
        floor = "الأول",
      )
    assertFalse(blankPhone.isValid)
    assertNotNull(blankPhone.phoneError)

    val blankShop =
      UserProfileLogic.validate(
        fullName = "أحمد علي",
        phone = "0912345678",
        shopName = "",
        floor = "الأول",
      )
    assertFalse(blankShop.isValid)
    assertNotNull(blankShop.shopNameError)

    val blankFloor =
      UserProfileLogic.validate(
        fullName = "أحمد علي",
        phone = "0912345678",
        shopName = "محل النور",
        floor = "  ",
      )
    assertFalse(blankFloor.isValid)
    assertNotNull(blankFloor.floorError)
  }

  @Test
  fun validate_acceptsValidCompleteProfileWithinRuleBounds() {
    val res =
      UserProfileLogic.validate(
        fullName = "  مجد الحموي  ",
        phone = " +963 912 345 678 ",
        shopName = "  محل الأناقة ",
        floor = " الثاني ",
      )
    assertTrue(res.isValid)
    assertNull(res.nameError)
    assertNull(res.phoneError)
    assertNull(res.shopNameError)
    assertNull(res.floorError)
    assertEquals("مجد الحموي", res.normalizedName)
    assertEquals("+963 912 345 678", res.normalizedPhone)
    assertEquals("محل الأناقة", res.normalizedShopName)
    assertEquals("الثاني", res.normalizedFloor)
  }

  @Test
  fun validate_rejectsInvalidCharactersOrOverlongPhone() {
    val badChars =
      UserProfileLogic.validate(
        fullName = "سارة",
        phone = "555-CALL-ME",
        shopName = "محل الورد",
        floor = "الأرضي",
      )
    assertFalse(badChars.isValid)
    assertNotNull(badChars.phoneError)

    val tooLong =
      UserProfileLogic.validate(
        fullName = "سارة",
        phone = "1".repeat(25),
        shopName = "محل الورد",
        floor = "الأرضي",
      )
    assertFalse(tooLong.isValid)
    assertNotNull(tooLong.phoneError)
  }

  @Test
  fun hasUnsavedChanges_trimsBeforeComparingAllMandatoryFields() {
    val profile =
      UserProfile(
        userId = "u1",
        fullName = "سميرة",
        phone = "0911223344",
        shopName = "بوتيك الشام",
        floor = "الأول",
      )
    assertFalse(
      UserProfileLogic.hasUnsavedChanges(
        profile = profile,
        fullNameInput = " سميرة ",
        phoneInput = " 0911223344 ",
        shopNameInput = " بوتيك الشام ",
        floorInput = " الأول ",
      )
    )
    assertTrue(
      UserProfileLogic.hasUnsavedChanges(
        profile = profile,
        fullNameInput = "سميرة",
        phoneInput = "0911223344",
        shopNameInput = "بوتيك الشام الحديث",
        floorInput = "الأول",
      )
    )
    assertTrue(
      UserProfileLogic.hasUnsavedChanges(
        profile = profile,
        fullNameInput = "سميرة",
        phoneInput = "0911223344",
        shopNameInput = "بوتيك الشام",
        floorInput = "الثاني",
      )
    )
  }

  @Test
  fun userProfile_isRegistrationComplete_requiresAllFourFields() {
    val incomplete = UserProfile(userId = "u1", fullName = "علي", phone = "0911", shopName = "محل")
    assertFalse(incomplete.isRegistrationComplete())

    val complete = incomplete.copy(floor = "الأول")
    assertTrue(complete.isRegistrationComplete())
  }

  @Test
  fun cafeFormatters_spinCooldownAndDiscountExpiryAndNewSyp() {
    assertEquals("150 ل.س", CafeFormatters.formatPrice(150.0, "ل.س"))
    assertEquals("125.50 ل.س", CafeFormatters.formatPrice(125.5, "ل.س"))

    val spinTimeMs = 1_700_000_000_000L
    val spinTs = Timestamp(Date(spinTimeMs))
    assertFalse(CafeFormatters.isSpinAvailable(spinTs, nowMs = spinTimeMs + 3_600_000L))
    assertTrue(
      CafeFormatters.isSpinAvailable(
        spinTs,
        nowMs = spinTimeMs + CafeFormatters.TWENTY_FOUR_HOURS_MS,
      )
    )

    val user =
      UserProfile(
        userId = "u1",
        activeDiscountPercent = 15L,
        discountGrantedAt = spinTs,
      )
    assertEquals(15L, CafeFormatters.effectiveDiscountPercent(user, nowMs = spinTimeMs + 1_000L))
    assertFalse(CafeFormatters.isDiscountExpired(user, nowMs = spinTimeMs + 1_000L))

    assertEquals(
      0L,
      CafeFormatters.effectiveDiscountPercent(
        user,
        nowMs = spinTimeMs + CafeFormatters.TWENTY_FOUR_HOURS_MS + 1_000L,
      ),
    )
    assertTrue(
      CafeFormatters.isDiscountExpired(
        user,
        nowMs = spinTimeMs + CafeFormatters.TWENTY_FOUR_HOURS_MS + 1_000L,
      )
    )
  }
}
