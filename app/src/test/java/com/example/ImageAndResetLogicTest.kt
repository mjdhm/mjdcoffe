package com.example

import com.example.data.AccountStatus
import com.example.data.AdminCustomerResetLogic
import com.example.data.CustomerResetOptions
import com.example.data.CustomerResetSummary
import com.example.ui.components.ImagePickerEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageAndResetLogicTest {

  @Test
  fun calculateInSampleSize_keepsSmallImagesAtOne_andDownsamplesHugeImagesByPowerOfTwo() {
    assertEquals(1, ImagePickerEncoder.calculateInSampleSize(320, 240, maxDimPx = 420))
    assertEquals(1, ImagePickerEncoder.calculateInSampleSize(420, 420, maxDimPx = 420))
    // 4000 / 8 = 500 >= 420, 4000 / 16 = 250 < 420 => 8
    assertEquals(8, ImagePickerEncoder.calculateInSampleSize(4000, 3000, maxDimPx = 420))
    // 1920 / 2 = 960 >= 640, 1920 / 4 = 480 < 640 => 2
    assertEquals(2, ImagePickerEncoder.calculateInSampleSize(1920, 1080, maxDimPx = 640))
    // Degenerate dimensions never divide by zero or return < 1
    assertEquals(1, ImagePickerEncoder.calculateInSampleSize(0, -10, maxDimPx = 420))
  }

  @Test
  fun compressionQualitySteps_returnsDescendingBoundedSteps() {
    val thumbSteps =
      ImagePickerEncoder.compressionQualitySteps(ImagePickerEncoder.ImagePreset.THUMBNAIL.initialQuality)
    assertEquals(listOf(74, 62, 50, 40, 32), thumbSteps)

    val lowSteps = ImagePickerEncoder.compressionQualitySteps(50)
    assertEquals(listOf(50, 40, 32), lowSteps)
    assertTrue(lowSteps.zipWithNext().all { (a, b) -> a > b })
  }

  @Test
  fun customerResetOptions_andSummary_reportSelectionsAndArabicText() {
    assertFalse(
      CustomerResetOptions(
        resetDues = false,
        resetStatsAndBalances = false,
        resetLoyaltyCoupons = false,
        clearOrdersHistory = false,
      ).hasAnySelection()
    )
    assertTrue(CustomerResetOptions(resetDues = true).hasAnySelection())
    assertTrue(CustomerResetOptions(resetStatsAndBalances = true).hasAnySelection())
    assertTrue(CustomerResetOptions(resetLoyaltyCoupons = true).hasAnySelection())
    assertTrue(CustomerResetOptions(clearOrdersHistory = true).hasAnySelection())

    assertEquals("لم توجد سجلات بحاجة للتصفير", CustomerResetSummary().toArabicSummary())

    val fullSummary =
      CustomerResetSummary(
        updatedCustomersCount = 5,
        updatedOrdersCount = 3,
        deletedOrdersCount = 12,
        updatedCouponsCount = 4,
      ).toArabicSummary()
    assertTrue(fullSummary.contains("تم تحديث 5 زبون"))
    assertTrue(fullSummary.contains("تصفير 4 بطاقة ولاء"))
    assertTrue(fullSummary.contains("تسوية 3 طلب آجل"))
    assertTrue(fullSummary.contains("حذف 12 طلب من السجل"))
  }

  @Test
  fun buildUserResetScalarFields_matchesFirestoreRulesAdminAllowlist() {
    val allowedUserKeys =
      setOf(
        "fullName",
        "phone",
        "shopName",
        "floor",
        "email",
        "avatarImageUrl",
        "fcmToken",
        "balance",
        "outstandingDues",
        "accountStatus",
        "totalOrders",
        "completedOrders",
        "recentOrderIds",
        "lastOrderId",
        "lastOrderStatus",
        "lastSpinAt",
        "spinCount",
        "lastFreeDrinkSpinCount",
        "discountGrantedAt",
        "activeDiscountPercent",
        "referralDiscountPercent",
        "freeDrinkCredits",
        "referralCode",
        "referredByCode",
        "referredByUserId",
        "customFieldValues",
        "updatedAt",
      )

    val duesOnly =
      AdminCustomerResetLogic.buildUserResetScalarFields(
        resetDues = true,
        resetStatsAndBalances = false,
      )
    assertEquals(setOf("outstandingDues", "accountStatus"), duesOnly.keys)
    assertEquals(0.0, duesOnly["outstandingDues"])
    assertEquals(AccountStatus.CLEAR.name, duesOnly["accountStatus"])
    assertTrue(duesOnly.keys.all { it in allowedUserKeys })

    val statsOnly =
      AdminCustomerResetLogic.buildUserResetScalarFields(
        resetDues = false,
        resetStatsAndBalances = true,
      )
    assertFalse("outstandingDues" in statsOnly)
    assertEquals(0.0, statsOnly["balance"])
    assertEquals(0L, statsOnly["totalOrders"])
    assertEquals(0L, statsOnly["completedOrders"])
    assertEquals(emptyList<String>(), statsOnly["recentOrderIds"])
    assertEquals(0L, statsOnly["activeDiscountPercent"])
    assertEquals(0L, statsOnly["referralDiscountPercent"])
    assertEquals(0L, statsOnly["freeDrinkCredits"])
    assertEquals(0L, statsOnly["spinCount"])
    assertEquals(0L, statsOnly["lastFreeDrinkSpinCount"])
    assertTrue(statsOnly.keys.all { it in allowedUserKeys })

    val both =
      AdminCustomerResetLogic.buildUserResetScalarFields(
        resetDues = true,
        resetStatsAndBalances = true,
      )
    assertTrue("outstandingDues" in both && "totalOrders" in both)
    assertTrue(both.keys.all { it in allowedUserKeys })
  }

  @Test
  fun buildLoyaltyCouponResetScalarFields_matchesFirestoreRulesAdminAllowlist() {
    val allowedCouponKeys =
      setOf(
        "stampsCount",
        "targetStamps",
        "freeDrinksAvailable",
        "totalRedeemed",
        "couponVisible",
        "lastStampedOrderId",
        "updatedAt",
      )
    val fields = AdminCustomerResetLogic.buildLoyaltyCouponResetScalarFields()
    assertTrue(fields.keys.all { it in allowedCouponKeys })
    assertEquals(0L, fields["stampsCount"])
    assertEquals(0L, fields["freeDrinksAvailable"])
    assertEquals(0L, fields["totalRedeemed"])
    assertEquals("", fields["lastStampedOrderId"])
  }

  @Test
  fun shouldUpdateOrdersToPaid_andSanitizeOrderCount_behaveSafely() {
    assertTrue(
      AdminCustomerResetLogic.shouldUpdateOrdersToPaid(
        resetDues = true,
        clearOrdersHistory = false,
      )
    )
    assertFalse(
      AdminCustomerResetLogic.shouldUpdateOrdersToPaid(
        resetDues = true,
        clearOrdersHistory = true,
      )
    )
    assertFalse(
      AdminCustomerResetLogic.shouldUpdateOrdersToPaid(
        resetDues = false,
        clearOrdersHistory = false,
      )
    )

    assertNull(AdminCustomerResetLogic.sanitizeOrderCount(null))
    assertEquals(0L, AdminCustomerResetLogic.sanitizeOrderCount(-5L))
    assertEquals(42L, AdminCustomerResetLogic.sanitizeOrderCount(42L))
    assertEquals(
      AdminCustomerResetLogic.MAX_USER_COUNTER,
      AdminCustomerResetLogic.sanitizeOrderCount(9_999_999L),
    )
  }
}
