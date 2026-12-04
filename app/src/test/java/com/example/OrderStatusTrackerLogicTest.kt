package com.example

import com.example.data.ActiveOrderSelector
import com.example.data.CafeOrder
import com.example.data.OrderStatus
import com.example.ui.screens.OrderStatusTrackerLogic
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderStatusTrackerLogicTest {

  @Test
  fun evaluateProgress_mapsEachOrderStatusCorrectly() {
    val pending = OrderStatusTrackerLogic.evaluateProgress(OrderStatus.PENDING)
    assertEquals(0, pending.activeStepIndex)
    assertEquals(0.2f, pending.progressFraction, 0.001f)
    assertFalse(pending.isCancelled)

    val preparing = OrderStatusTrackerLogic.evaluateProgress(OrderStatus.PREPARING)
    assertEquals(2, preparing.activeStepIndex)
    assertEquals(0.6f, preparing.progressFraction, 0.001f)

    val ready = OrderStatusTrackerLogic.evaluateProgress(OrderStatus.READY)
    assertEquals(3, ready.activeStepIndex)
    assertEquals(0.8f, ready.progressFraction, 0.001f)

    val completed = OrderStatusTrackerLogic.evaluateProgress(OrderStatus.COMPLETED)
    assertEquals(4, completed.activeStepIndex)
    assertEquals(1.0f, completed.progressFraction, 0.001f)
  }

  @Test
  fun evaluateProgress_handlesCancelledOrder() {
    val cancelled = OrderStatusTrackerLogic.evaluateProgress(OrderStatus.CANCELLED)
    assertTrue(cancelled.isCancelled)
    assertEquals(-1, cancelled.activeStepIndex)
    assertEquals(0f, cancelled.progressFraction, 0.001f)
  }

  @Test
  fun orderStatus_isActive_excludesCompletedAndCancelled() {
    assertTrue(OrderStatus.PENDING.isActive())
    assertTrue(OrderStatus.CONFIRMED.isActive())
    assertTrue(OrderStatus.PREPARING.isActive())
    assertTrue(OrderStatus.READY.isActive())
    assertFalse(OrderStatus.COMPLETED.isActive())
    assertFalse(OrderStatus.CANCELLED.isActive())
  }

  @Test
  fun activeOrderSelector_picksLatestNonTerminalOrder() {
    val orders =
      listOf(
        CafeOrder(id = "done", status = OrderStatus.COMPLETED.name, createdAt = Timestamp(500, 0)),
        CafeOrder(id = "older_active", status = OrderStatus.CONFIRMED.name, createdAt = Timestamp(200, 0)),
        CafeOrder(id = "latest_active", status = OrderStatus.PREPARING.name, createdAt = Timestamp(400, 0)),
        CafeOrder(id = "cancelled", status = OrderStatus.CANCELLED.name, createdAt = Timestamp(600, 0)),
      )
    val selected = ActiveOrderSelector.selectMostRecentActive(orders)
    assertEquals("latest_active", selected?.id)
  }

  @Test
  fun activeOrderSelector_returnsNullWhenAllOrdersCompletedOrCancelled() {
    val orders =
      listOf(
        CafeOrder(id = "o1", status = OrderStatus.COMPLETED.name, createdAt = Timestamp(100, 0)),
        CafeOrder(id = "o2", status = OrderStatus.CANCELLED.name, createdAt = Timestamp(200, 0)),
      )
    assertNull(ActiveOrderSelector.selectMostRecentActive(orders))
  }
}
