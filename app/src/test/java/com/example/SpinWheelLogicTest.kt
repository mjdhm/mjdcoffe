package com.example

import com.example.data.WheelPrize
import com.example.ui.components.SpinWheelMath
import com.example.ui.components.SpinWheelSelectionLogic
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpinWheelLogicTest {

  @Test
  fun computeTargetRotation_alignsChosenSegmentToTopPointer() {
    val segments = 6
    val sweep = 360f / segments

    for (idx in 0 until segments) {
      val finalRotation = SpinWheelMath.computeTargetRotation(
        currentRotation = 35f,
        chosenIndex = idx,
        segmentCount = segments,
        extraSpins = 5,
      )
      // At top pointer (-90 deg), segment center (idx*sweep + sweep/2 - 90) + finalRotation == -90 (mod 360)
      val landedAngleMod = ((idx * sweep + sweep / 2f + finalRotation) % 360f + 360f) % 360f
      assertEquals("Segment $idx should align at 0 deg offset from pointer", 0f, landedAngleMod, 0.01f)
    }
  }

  @Test
  fun freeDrinkLandsGuaranteedOnceEvery10To12Spins() {
    val prizes =
      listOf(
        WheelPrize(label = "حسم 10%", type = "DISCOUNT", value = 10L),
        WheelPrize(label = "مشروب مجاني", type = "FREE_DRINK", value = 1L),
        WheelPrize(label = "حظ أوفر", type = "TRY_AGAIN", value = 0L),
      )

    listOf("user_alpha", "user_beta", "user_gamma", "").forEach { uid ->
      var totalSpins = 0L
      var lastFreeSpin = 0L
      val freeIntervals = mutableListOf<Long>()

      repeat(40) {
        val chosenIdx =
          SpinWheelSelectionLogic.selectPrizeIndex(
            prizes = prizes,
            userId = uid,
            currentSpinCount = totalSpins,
            lastFreeDrinkSpinCount = lastFreeSpin,
            random = Random(totalSpins.toInt() + 17),
          )
        totalSpins += 1L
        if (prizes[chosenIdx].type == "FREE_DRINK") {
          val interval = totalSpins - lastFreeSpin
          assertTrue(
            "Expected FREE_DRINK interval in 10..12 for $uid, was $interval",
            interval in 10L..12L,
          )
          freeIntervals.add(interval)
          lastFreeSpin = totalSpins
        }
      }

      assertTrue("Expected at least 3 FREE_DRINK wins in 40 spins", freeIntervals.size >= 3)
    }
  }

  @Test
  fun shouldAwardFreeDrinkIsFalseForSpins1To9() {
    for (currentSpin in 0L..8L) {
      assertFalse(
        "Spin ${currentSpin + 1} must not award FREE_DRINK",
        SpinWheelSelectionLogic.shouldAwardFreeDrinkOnNextSpin(
          userId = "customer_123",
          currentSpinCount = currentSpin,
          lastFreeDrinkSpinCount = 0L,
        ),
      )
    }
  }
}

