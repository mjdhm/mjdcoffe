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
}
