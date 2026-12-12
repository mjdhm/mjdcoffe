package com.example

import com.example.data.CafeConfig
import com.example.data.LoyaltyCoupon
import com.example.ui.screens.LoyaltyProgramLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoyaltyProgramLogicTest {

  @Test
  fun evaluate_computesProgressTowardTenOrderGoal() {
    val config = CafeConfig(couponFeatureEnabled = true)
    val coupon = LoyaltyCoupon(userId = "u1", stampsCount = 7L, targetStamps = 10L, couponVisible = true)

    val metrics = LoyaltyProgramLogic.evaluate(config, coupon)

    assertEquals(7, metrics.stamps)
    assertEquals(10, metrics.target)
    assertEquals(3, metrics.remainingOrders)
    assertEquals(0.7f, metrics.progressFraction, 0.001f)
    assertTrue(metrics.isVisibleToCustomer)
  }

  @Test
  fun evaluate_respectsGlobalAdminHideSetting() {
    val config = CafeConfig(couponFeatureEnabled = false)
    val coupon = LoyaltyCoupon(userId = "u1", stampsCount = 4L, targetStamps = 10L, couponVisible = true)

    val metrics = LoyaltyProgramLogic.evaluate(config, coupon)

    assertFalse(metrics.isVisibleToCustomer)
  }

  @Test
  fun evaluate_respectsPerCustomerAdminHideSetting() {
    val config = CafeConfig(couponFeatureEnabled = true)
    val coupon = LoyaltyCoupon(userId = "u1", stampsCount = 4L, targetStamps = 10L, couponVisible = false)

    val metrics = LoyaltyProgramLogic.evaluate(config, coupon)

    assertFalse(metrics.isVisibleToCustomer)
  }

  @Test
  fun loyaltyStampPolicy_unlocksFreeDrinkOnTenthCompletedOrderAndSelfHealsOverflow() {
    val ninthToTenth =
      com.example.data.LoyaltyStampPolicy.applyCompletedOrderStamp(
        currentStampsCount = 9L,
        targetStamps = 10L,
        currentFreeDrinksAvailable = 0L,
      )
    assertEquals(0L, ninthToTenth.stampsCount)
    assertEquals(1L, ninthToTenth.freeDrinksAvailable)
    assertEquals(1L, ninthToTenth.earnedFreeDrinks)

    // Even if stamps somehow reached target without unlocking previously, completing next order awards the free drink
    val recovered =
      com.example.data.LoyaltyStampPolicy.applyCompletedOrderStamp(
        currentStampsCount = 10L,
        targetStamps = 10L,
        currentFreeDrinksAvailable = 0L,
      )
    assertEquals(1L, recovered.stampsCount)
    assertEquals(1L, recovered.freeDrinksAvailable)
    assertEquals(1L, recovered.earnedFreeDrinks)
  }
}
