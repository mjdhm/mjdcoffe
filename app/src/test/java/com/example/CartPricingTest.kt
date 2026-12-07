package com.example

import com.example.data.CafeFormatters
import com.example.data.CartEntry
import com.example.data.LoyaltyCoupon
import com.example.data.MenuItem
import com.example.data.UserProfile
import com.example.ui.CartViewModel
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Date

class CartPricingTest {
  private val latte = MenuItem(id = "latte", name = "سبانيش لاتيه", price = 150.0)
  private val croissant = MenuItem(id = "croissant", name = "كرواسون باللوز", price = 100.0)

  @Test
  fun calculateSubtotal_sumsLineTotals() {
    val entries =
      listOf(
        CartEntry(menuItem = latte, quantity = 2),
        CartEntry(menuItem = croissant, quantity = 1),
      )
    assertEquals(400.0, CartViewModel.calculateSubtotal(entries), 0.001)
  }

  @Test
  fun calculatePricing_appliesWheelDiscountWithin24Hours() {
    val grantedAtMs = 1_700_000_000_000L
    val within24HoursMs = grantedAtMs + CafeFormatters.TWENTY_FOUR_HOURS_MS - 60_000L
    val entries =
      listOf(
        CartEntry(menuItem = latte, quantity = 2),
        CartEntry(menuItem = croissant, quantity = 1),
      )
    val user =
      UserProfile(
        userId = "u1",
        activeDiscountPercent = 20L,
        discountGrantedAt = Timestamp(Date(grantedAtMs)),
      )
    val pricing =
      CartViewModel.calculatePricing(
        entries = entries,
        userProfile = user,
        loyaltyCoupon = null,
        redeemLoyaltyDrink = false,
        redeemWheelFreeDrink = false,
        applyWheelDiscount = true,
        nowMs = within24HoursMs,
      )
    assertEquals(400.0, pricing.subtotal, 0.001)
    assertEquals(80.0, pricing.discountAmount, 0.001)
    assertEquals(320.0, pricing.totalAmount, 0.001)
  }

  @Test
  fun calculatePricing_ignoresExpiredWheelDiscountAfter24Hours() {
    val grantedAtMs = 1_700_000_000_000L
    val after24HoursMs = grantedAtMs + CafeFormatters.TWENTY_FOUR_HOURS_MS + 1_000L
    val entries = listOf(CartEntry(menuItem = latte, quantity = 2))
    val user =
      UserProfile(
        userId = "u1",
        activeDiscountPercent = 20L,
        discountGrantedAt = Timestamp(Date(grantedAtMs)),
      )
    val pricing =
      CartViewModel.calculatePricing(
        entries = entries,
        userProfile = user,
        loyaltyCoupon = null,
        redeemLoyaltyDrink = false,
        redeemWheelFreeDrink = false,
        applyWheelDiscount = true,
        nowMs = after24HoursMs,
      )
    assertEquals(300.0, pricing.subtotal, 0.001)
    assertEquals(0.0, pricing.discountAmount, 0.001)
    assertEquals(300.0, pricing.totalAmount, 0.001)
  }

  @Test
  fun calculatePricing_appliesLoyaltyFreeDrinkUpToHighestPopularItem() {
    val entries =
      listOf(
        CartEntry(menuItem = latte, quantity = 1),
        CartEntry(menuItem = croissant, quantity = 1),
      )
    val coupon = LoyaltyCoupon(userId = "u1", freeDrinksAvailable = 1L)
    val pricing =
      CartViewModel.calculatePricing(
        entries = entries,
        userProfile = UserProfile(userId = "u1"),
        loyaltyCoupon = coupon,
        redeemLoyaltyDrink = true,
        redeemWheelFreeDrink = false,
        applyWheelDiscount = false,
        popularItemIds = setOf("latte"),
      )
    assertEquals(250.0, pricing.subtotal, 0.001)
    assertEquals(150.0, pricing.discountAmount, 0.001)
    assertEquals(100.0, pricing.totalAmount, 0.001)

    // Without any popular items, 10-order loyalty free drink grants 0 discount
    val nonPopularPricing =
      CartViewModel.calculatePricing(
        entries = listOf(CartEntry(menuItem = croissant, quantity = 1)),
        userProfile = UserProfile(userId = "u1"),
        loyaltyCoupon = coupon,
        redeemLoyaltyDrink = true,
        redeemWheelFreeDrink = false,
        applyWheelDiscount = false,
        popularItemIds = setOf("latte"),
      )
    assertEquals(0.0, nonPopularPricing.discountAmount, 0.001)
    assertEquals(100.0, nonPopularPricing.totalAmount, 0.001)
  }

  @Test
  fun normalizeSpecialInstructions_trimsAndRespectsFirestoreLimit() {
    assertEquals("حليب إضافي، سكر خفيف", CartViewModel.normalizeSpecialInstructions("  حليب إضافي، سكر خفيف  "))
    val longInput = "أ".repeat(350)
    assertEquals(CartViewModel.MAX_NOTE_LENGTH, CartViewModel.normalizeSpecialInstructions(longInput).length)
  }

  @Test
  fun appendInstructionChip_avoidsDuplicatesAndFormatsCleanly() {
    val first = CartViewModel.appendInstructionChip("", "سكر خفيف")
    assertEquals("سكر خفيف", first)
    val second = CartViewModel.appendInstructionChip(first, "بدون ثلج")
    assertEquals("سكر خفيف، بدون ثلج", second)
    val duplicate = CartViewModel.appendInstructionChip(second, "بدون ثلج")
    assertEquals("سكر خفيف، بدون ثلج", duplicate)
  }

  @Test
  fun calculatePricing_combinesAndIsolatesReferralDiscountFromWheelDiscount() {
    val grantedAtMs = 1_700_000_000_000L
    val after48HoursMs = grantedAtMs + (CafeFormatters.TWENTY_FOUR_HOURS_MS * 2)
    val within24HoursMs = grantedAtMs + 60_000L
    val entries =
      listOf(
        CartEntry(menuItem = latte, quantity = 2),
        CartEntry(menuItem = croissant, quantity = 1),
      ) // subtotal = 400.0
    val user =
      UserProfile(
        userId = "u1",
        activeDiscountPercent = 15L,
        discountGrantedAt = Timestamp(Date(grantedAtMs)),
        referralDiscountPercent = 20L,
      )

    // Both active within 24h: 15% + 20% = 35% of 400 = 140
    val combined =
      CartViewModel.calculatePricing(
        entries = entries,
        userProfile = user,
        loyaltyCoupon = null,
        redeemLoyaltyDrink = false,
        redeemWheelFreeDrink = false,
        applyWheelDiscount = true,
        nowMs = within24HoursMs,
        applyReferralDiscount = true,
      )
    assertEquals(140.0, combined.discountAmount, 0.001)
    assertEquals(260.0, combined.totalAmount, 0.001)

    // Referral discount toggled off keeps only wheel discount (15% of 400 = 60)
    val wheelOnly =
      CartViewModel.calculatePricing(
        entries = entries,
        userProfile = user,
        loyaltyCoupon = null,
        redeemLoyaltyDrink = false,
        redeemWheelFreeDrink = false,
        applyWheelDiscount = true,
        nowMs = within24HoursMs,
        applyReferralDiscount = false,
      )
    assertEquals(60.0, wheelOnly.discountAmount, 0.001)
    assertEquals(340.0, wheelOnly.totalAmount, 0.001)

    // After 48h wheel expires, referral discount still remains valid (20% of 400 = 80)
    val referralAfterWheelExpiry =
      CartViewModel.calculatePricing(
        entries = entries,
        userProfile = user,
        loyaltyCoupon = null,
        redeemLoyaltyDrink = false,
        redeemWheelFreeDrink = false,
        applyWheelDiscount = true,
        nowMs = after48HoursMs,
        applyReferralDiscount = true,
      )
    assertEquals(80.0, referralAfterWheelExpiry.discountAmount, 0.001)
    assertEquals(320.0, referralAfterWheelExpiry.totalAmount, 0.001)
  }

  @Test
  fun calculatePricing_doublesPriceForDoubleSizeAndSupportsQuickSugarNotes() {
    val entries =
      listOf(
        CartEntry(menuItem = latte, quantity = 2, customizationSummary = "دبل، سكر وسط"), // 2 * 300 = 600
        CartEntry(menuItem = croissant, quantity = 1, customizationSummary = ""), // 100
      )
    assertEquals(700.0, CartViewModel.calculateSubtotal(entries), 0.001)

    // Wheel 10% discount applies to doubled subtotal (10% of 700 = 70)
    val nowMs = 1_700_000_000_000L
    val user =
      UserProfile(
        userId = "u_double",
        activeDiscountPercent = 10L,
        discountGrantedAt = Timestamp(Date(nowMs - 60_000L)),
        freeDrinkCredits = 1L,
      )
    val percentSummary =
      CartViewModel.calculatePricing(
        entries = entries,
        userProfile = user,
        loyaltyCoupon = null,
        redeemLoyaltyDrink = false,
        redeemWheelFreeDrink = false,
        applyWheelDiscount = true,
        nowMs = nowMs,
      )
    assertEquals(700.0, percentSummary.subtotal, 0.001)
    assertEquals(70.0, percentSummary.discountAmount, 0.001)
    assertEquals(630.0, percentSummary.totalAmount, 0.001)

    // Wheel free drink covers the effective doubled unitPrice (300)
    val freeDrinkSummary =
      CartViewModel.calculatePricing(
        entries = entries,
        userProfile = user,
        loyaltyCoupon = null,
        redeemLoyaltyDrink = false,
        redeemWheelFreeDrink = true,
        applyWheelDiscount = false,
        nowMs = nowMs,
      )
    assertEquals(300.0, freeDrinkSummary.discountAmount, 0.001)
    assertEquals(400.0, freeDrinkSummary.totalAmount, 0.001)

    val note1 = CartViewModel.appendInstructionChip("", "سكر وسط")
    val note2 = CartViewModel.appendInstructionChip(note1, "بدون سكر")
    val note3 = CartViewModel.appendInstructionChip(note2, "سكر زيادة")
    assertEquals("سكر وسط، بدون سكر، سكر زيادة", note3)
  }
}
