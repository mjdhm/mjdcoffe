package com.example

import com.example.data.CafeOrder
import com.example.data.OrderItem
import com.example.data.OrderStatus
import com.example.data.PaymentStatus
import com.example.ui.screens.AdminAnalyticsLogic
import com.example.ui.screens.AnalyticsPeriod
import com.google.firebase.Timestamp
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminAnalyticsLogicTest {

  private fun sampleOrder(
    id: String,
    status: OrderStatus,
    paymentStatus: PaymentStatus,
    subtotal: Double,
    discount: Double = 0.0,
    createdMs: Long,
    items: List<OrderItem>,
  ): CafeOrder =
    CafeOrder(
      id = id,
      userId = "user1",
      customerName = "أحمد",
      customerPhone = "0911111111",
      shopName = "محل النور",
      floor = "الأول",
      items = items,
      itemsSummary = items.joinToString("، ") { "${it.quantity}× ${it.name}" },
      subtotal = subtotal,
      discountAmount = discount,
      totalAmount = (subtotal - discount).coerceAtLeast(0.0),
      status = status.name,
      paymentStatus = paymentStatus.name,
      createdAt = Timestamp(Date(createdMs)),
    )

  @Test
  fun `computeAnalytics aggregates sales, profits, volume, and excludes cancelled orders`() {
    val now = 1_750_000_000_000L
    val oneHourAgo = now - 3_600_000L
    val twoDaysAgo = now - 2L * 24L * 60L * 60L * 1000L
    val fortyDaysAgo = now - 40L * 24L * 60L * 60L * 1000L

    val latte = OrderItem(menuItemId = "m1", name = "سبانيش لاتيه", unitPrice = 150.0, quantity = 2L)
    val espresso = OrderItem(menuItemId = "m2", name = "إسبريسو", unitPrice = 100.0, quantity = 1L)
    val matcha = OrderItem(menuItemId = "m3", name = "ماتشا", unitPrice = 200.0, quantity = 3L)

    val orders =
      listOf(
        sampleOrder("o1", OrderStatus.COMPLETED, PaymentStatus.PAID, 400.0, 50.0, oneHourAgo, listOf(latte, espresso)),
        sampleOrder("o2", OrderStatus.READY, PaymentStatus.ON_TAB, 600.0, 0.0, twoDaysAgo, listOf(matcha)),
        sampleOrder("o3", OrderStatus.CANCELLED, PaymentStatus.UNPAID, 500.0, 0.0, oneHourAgo, listOf(latte)),
        sampleOrder("o4", OrderStatus.COMPLETED, PaymentStatus.PAID, 1000.0, 0.0, fortyDaysAgo, listOf(espresso)),
      )

    val monthSummary =
      AdminAnalyticsLogic.computeAnalytics(
        orders = orders,
        period = AnalyticsPeriod.MONTH,
        profitMarginPercent = 60,
        nowMs = now,
      )

    // o1 (350 net) + o2 (600 net) = 950 net; o3 cancelled; o4 outside 30-day window
    assertEquals(3, monthSummary.totalOrdersInRange)
    assertEquals(2, monthSummary.validOrdersCount)
    assertEquals(1, monthSummary.completedOrdersCount)
    assertEquals(1, monthSummary.cancelledOrdersCount)
    assertEquals(6L, monthSummary.totalUnitsSold) // 2 + 1 + 3
    assertEquals(1000.0, monthSummary.grossSales, 0.01)
    assertEquals(50.0, monthSummary.totalDiscounts, 0.01)
    assertEquals(950.0, monthSummary.netSales, 0.01)
    assertEquals(570.0, monthSummary.estimatedProfit, 0.01) // 60% of 950
    assertEquals(380.0, monthSummary.estimatedCost, 0.01)
    assertEquals(350.0, monthSummary.collectedPaidSales, 0.01)
    assertEquals(600.0, monthSummary.pendingAndTabSales, 0.01)
    assertEquals(475.0, monthSummary.averageOrderValue, 0.01)
    assertEquals(50, monthSummary.completionRatePercent)

    // Top-selling products ranked by unitsSold descending: matcha (3), latte (2), espresso (1)
    assertEquals(3, monthSummary.topProducts.size)
    assertEquals("ماتشا", monthSummary.topProducts[0].name)
    assertEquals(3L, monthSummary.topProducts[0].unitsSold)
    assertEquals("سبانيش لاتيه", monthSummary.topProducts[1].name)
    assertEquals(2L, monthSummary.topProducts[1].unitsSold)
    assertEquals("إسبريسو", monthSummary.topProducts[2].name)

    val allSummary =
      AdminAnalyticsLogic.computeAnalytics(
        orders = orders,
        period = AnalyticsPeriod.ALL,
        profitMarginPercent = 50,
        nowMs = now,
      )
    assertEquals(3, allSummary.validOrdersCount)
    assertEquals(1950.0, allSummary.netSales, 0.01)
    assertEquals(975.0, allSummary.estimatedProfit, 0.01)
    assertTrue(allSummary.dailySeries.isNotEmpty())
  }
}
