package com.example

import com.example.data.CafeOrder
import com.example.data.OrderStatus
import com.example.ui.screens.AdminOrderFilter
import com.example.ui.screens.AdminOrderFilterLogic
import org.junit.Assert.assertEquals
import org.junit.Test

class AdminOrderFilterLogicTest {

  private val sampleOrders =
    listOf(
      CafeOrder(
        id = "o1",
        customerName = "Alice",
        itemsSummary = "1x Spanish Caramel Latte",
        note = "Oat milk",
        status = OrderStatus.PENDING.name,
      ),
      CafeOrder(
        id = "o2",
        customerName = "Bob",
        itemsSummary = "2x Flat White",
        status = OrderStatus.CONFIRMED.name,
      ),
      CafeOrder(
        id = "o3",
        customerName = "Carla",
        itemsSummary = "1x Matcha Latte",
        note = "Less ice",
        status = OrderStatus.PREPARING.name,
      ),
      CafeOrder(
        id = "o4",
        customerName = "Dina",
        itemsSummary = "1x Cold Brew",
        status = OrderStatus.READY.name,
      ),
      CafeOrder(
        id = "o5",
        customerName = "Eli",
        itemsSummary = "1x Almond Croissant",
        status = OrderStatus.COMPLETED.name,
      ),
      CafeOrder(
        id = "o6",
        customerName = "Fadi",
        itemsSummary = "1x Espresso",
        status = OrderStatus.CANCELLED.name,
      ),
    )

  @Test
  fun computeCounts_talliesEachStatusAndActiveQueueCorrectly() {
    val counts = AdminOrderFilterLogic.computeCounts(sampleOrders)
    assertEquals(4, counts.active)
    assertEquals(1, counts.pending)
    assertEquals(1, counts.confirmed)
    assertEquals(1, counts.preparing)
    assertEquals(1, counts.ready)
    assertEquals(1, counts.completed)
    assertEquals(1, counts.cancelled)
    assertEquals(6, counts.all)
  }

  @Test
  fun filterOrders_filtersByEachWorkflowStatus() {
    assertEquals(
      listOf("o1", "o2", "o3", "o4"),
      AdminOrderFilterLogic.filterOrders(sampleOrders, AdminOrderFilter.ACTIVE).map { it.id },
    )
    assertEquals(
      listOf("o1"),
      AdminOrderFilterLogic.filterOrders(sampleOrders, AdminOrderFilter.PENDING).map { it.id },
    )
    assertEquals(
      listOf("o2"),
      AdminOrderFilterLogic.filterOrders(sampleOrders, AdminOrderFilter.CONFIRMED).map { it.id },
    )
    assertEquals(
      listOf("o3"),
      AdminOrderFilterLogic.filterOrders(sampleOrders, AdminOrderFilter.PREPARING).map { it.id },
    )
    assertEquals(
      listOf("o4"),
      AdminOrderFilterLogic.filterOrders(sampleOrders, AdminOrderFilter.READY).map { it.id },
    )
    assertEquals(
      listOf("o5"),
      AdminOrderFilterLogic.filterOrders(sampleOrders, AdminOrderFilter.COMPLETED).map { it.id },
    )
    assertEquals(
      listOf("o6"),
      AdminOrderFilterLogic.filterOrders(sampleOrders, AdminOrderFilter.CANCELLED).map { it.id },
    )
    assertEquals(
      6,
      AdminOrderFilterLogic.filterOrders(sampleOrders, AdminOrderFilter.ALL).size,
    )
  }

  @Test
  fun filterOrders_combinesStatusWithSearchQuery() {
    val byNote =
      AdminOrderFilterLogic.filterOrders(
        orders = sampleOrders,
        filter = AdminOrderFilter.ACTIVE,
        searchQuery = "oat milk",
      )
    assertEquals(listOf("o1"), byNote.map { it.id })

    val byNameWrongStatus =
      AdminOrderFilterLogic.filterOrders(
        orders = sampleOrders,
        filter = AdminOrderFilter.READY,
        searchQuery = "Alice",
      )
    assertEquals(emptyList<String>(), byNameWrongStatus.map { it.id })
  }
}
