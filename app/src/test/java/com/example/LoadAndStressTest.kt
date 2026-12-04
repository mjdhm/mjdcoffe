package com.example

import com.example.data.AccountStatus
import com.example.data.ActiveOrderSelector
import com.example.data.AdminEmailLogic
import com.example.data.AdminNavState
import com.example.data.CafeConfig
import com.example.data.CafeConfigCache
import com.example.data.CafeFormatters
import com.example.data.CafeNotification
import com.example.data.CafeOrder
import com.example.data.CartEntry
import com.example.data.CustomerNavState
import com.example.data.CustomerProfileResolver
import com.example.data.CustomerTab
import com.example.data.DismissedNotificationsFilter
import com.example.data.FavoriteDrinksStore
import com.example.data.LoyaltyCoupon
import com.example.data.MenuCategory
import com.example.data.MenuItem
import com.example.data.MenuLayoutLogic
import com.example.data.MenuRecommendationLogic
import com.example.data.NavHistoryStack
import com.example.data.NotificationRetentionFilter
import com.example.data.OrderBillingPolicy
import com.example.data.OrderItem
import com.example.data.OrderStatus
import com.example.data.PaymentStatus
import com.example.data.PopularDrinkLogic
import com.example.data.PromoBannerAd
import com.example.data.ReferralLogic
import com.example.data.ReorderLogic
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.CartViewModel
import com.example.ui.screens.AdminAnalyticsLogic
import com.example.ui.screens.AdminOrderFilter
import com.example.ui.screens.AdminOrderFilterLogic
import com.example.ui.screens.AnalyticsPeriod
import com.example.ui.screens.UserProfileLogic
import com.google.firebase.Timestamp
import java.util.Date
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.system.measureTimeMillis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadAndStressTest {

  @Test
  fun stressTest_5000CustomerAccounts_referralCodes_andBillingStateTransitions() {
    val accountCount = 5_000
    val nowMs = 1_760_000_000_000L
    val customers = ArrayList<UserProfile>(accountCount)
    val generatedCodes = HashSet<String>(accountCount * 2)

    val elapsedMs = measureTimeMillis {
      for (i in 0 until accountCount) {
        val uid = "cust_load_uid_${i}_xyz"
        val code = ReferralLogic.generateCodeForUid(uid)
        assertTrue("Invalid referral code for $uid: $code", ReferralLogic.isValidCodeFormat(code))
        generatedCodes.add(code)

        val profile =
          UserProfile(
            userId = uid,
            fullName = if (i % 50 == 0) "" else "زبون رقم $i المحترم",
            phone = "+9639${(10000000 + i).toString().take(8)}",
            shopName = "محل النور ${i % 120}",
            floor = "${(i % 6) + 1}",
            email = "customer$i@cafe.test",
            outstandingDues = if (i % 3 == 0) (i % 500).toDouble() else 0.0,
            accountStatus = if (i % 3 == 0) AccountStatus.HAS_DUES.name else AccountStatus.CLEAR.name,
            totalOrders = (i % 40).toLong(),
            completedOrders = (i % 35).toLong(),
            activeDiscountPercent = if (i % 10 == 0) 15L else 0L,
            discountGrantedAt = if (i % 10 == 0) Timestamp(Date(nowMs - 3_600_000L)) else null,
            freeDrinkCredits = (i % 3).toLong(),
            referralCode = code,
            createdAt = Timestamp(Date(nowMs - i * 1_000L)),
            updatedAt = Timestamp(Date(nowMs - i * 500L)),
          )
        customers.add(profile)

        val validation =
          UserProfileLogic.validate(
            fullName = if (profile.fullName.isBlank()) "زبون $i" else profile.fullName,
            phone = profile.phone,
            shopName = profile.shopName,
            floor = profile.floor,
          )
        assertTrue("Profile validation failed at $i", validation.isValid)

        val resolved = CustomerProfileResolver.resolve(UiState.Success(profile), null)
        assertTrue(resolved is UiState.Success)

        // Simulate order completion transition & idempotency for each account
        val sampleOrder =
          CafeOrder(
            id = "ord_acc_$i",
            userId = uid,
            totalAmount = 150.0,
            status = OrderStatus.READY.name,
            paymentStatus = PaymentStatus.ON_TAB.name,
          )
        val afterComplete =
          OrderBillingPolicy.applyOrderStatusTransition(
            currentUser = profile,
            order = sampleOrder,
            previousStatus = OrderStatus.READY,
            newStatus = OrderStatus.COMPLETED,
            finalPaymentStatus = PaymentStatus.ON_TAB,
          )
        assertEquals(profile.completedOrders + 1L, afterComplete.completedOrders)
        assertEquals(profile.outstandingDues + 150.0, afterComplete.outstandingDues, 0.001)

        // Cancellation must never add dues
        val afterCancel =
          OrderBillingPolicy.applyOrderStatusTransition(
            currentUser = profile,
            order = sampleOrder,
            previousStatus = OrderStatus.PENDING,
            newStatus = OrderStatus.CANCELLED,
            finalPaymentStatus = PaymentStatus.ON_TAB,
          )
        assertEquals(profile.outstandingDues, afterCancel.outstandingDues, 0.001)
      }
    }

    assertEquals(accountCount, customers.size)
    // Verify high referral code uniqueness across 5,000 distinct UIDs (expect >99.9%)
    assertTrue("Too many referral code collisions: ${generatedCodes.size}", generatedCodes.size >= 4_990)
    assertTrue("5,000 accounts stress test took too long: ${elapsedMs}ms", elapsedMs < 5_000L)
  }

  @Test
  fun stressTest_10000Orders_analytics_filtering_popularResolution_andThreadSafeFormatting() {
    val menuCount = 50
    val orderCount = 10_000
    val nowMs = 1_760_000_000_000L
    val menuItems =
      List(menuCount) { idx ->
        MenuItem(
          id = "item_$idx",
          name = "مشروب خاص $idx",
          description = "وصف المشروب رقم $idx مع نكهة مميزة",
          category = listOf("إسبريسو", "مشروبات باردة", "شاي وماتشا", "معجنات")[idx % 4],
          price = 80.0 + (idx % 10) * 15.0,
          available = idx % 17 != 0,
          featured = idx < 3,
          sortOrder = idx.toLong(),
        )
      }

    val statuses = OrderStatus.entries
    val payStatuses = PaymentStatus.entries
    val orders =
      List(orderCount) { idx ->
        val itemA = menuItems[idx % menuCount]
        val itemB = menuItems[(idx * 7 + 3) % menuCount]
        val status = statuses[idx % statuses.size]
        val pay = payStatuses[idx % payStatuses.size]
        val ageMs = (idx % 45).toLong() * 24L * 60L * 60L * 1000L
        CafeOrder(
          id = "ord_$idx",
          userId = "user_${idx % 500}",
          customerName = "زبون ${idx % 500}",
          customerPhone = "+9639${1000000 + (idx % 500)}",
          shopName = "متجر ${idx % 80}",
          floor = "${(idx % 5) + 1}",
          items =
            listOf(
              OrderItem(menuItemId = itemA.id, name = itemA.name, unitPrice = itemA.price, quantity = 1L + (idx % 3)),
              OrderItem(menuItemId = itemB.id, name = itemB.name, unitPrice = itemB.price, quantity = 1L),
            ),
          itemsSummary = "${1 + (idx % 3)}× ${itemA.name}، 1× ${itemB.name}",
          subtotal = itemA.price * (1 + (idx % 3)) + itemB.price,
          discountAmount = if (idx % 10 == 0) 20.0 else 0.0,
          totalAmount = itemA.price * (1 + (idx % 3)) + itemB.price - (if (idx % 10 == 0) 20.0 else 0.0),
          note = if (idx % 4 == 0) "سكر خفيف" else "",
          status = status.name,
          paymentStatus = pay.name,
          createdAt = Timestamp(Date(nowMs - ageMs)),
          updatedAt = Timestamp(Date(nowMs - ageMs)),
        )
      }

    val elapsedMs = measureTimeMillis {
      val counts = AdminOrderFilterLogic.computeCounts(orders)
      assertEquals(orderCount, counts.all)
      assertEquals(
        counts.pending + counts.confirmed + counts.preparing + counts.ready,
        counts.active,
      )

      val activeOrders = AdminOrderFilterLogic.filterOrders(orders, AdminOrderFilter.ACTIVE)
      assertEquals(counts.active, activeOrders.size)

      val searchMatched = AdminOrderFilterLogic.filterOrders(orders, AdminOrderFilter.ALL, "متجر 42")
      assertTrue(searchMatched.isNotEmpty())

      AnalyticsPeriod.entries.forEach { period ->
        val analytics = AdminAnalyticsLogic.computeAnalytics(orders, period, profitMarginPercent = 40, nowMs = nowMs)
        assertTrue(analytics.netSales >= 0.0)
        assertTrue(analytics.totalOrdersInRange <= orderCount)
        assertTrue(analytics.validOrdersCount + analytics.cancelledOrdersCount <= orderCount)
      }

      val popularIds = PopularDrinkLogic.resolvePopularItemIds(menuItems, orders, limit = 8)
      assertEquals(8, popularIds.size)

      val recs =
        MenuRecommendationLogic.buildRecommendedItems(
          menuItems = menuItems,
          orders = orders,
          favoriteIds = setOf("item_4", "item_9"),
          limit = 8,
        )
      assertEquals(8, recs.size)

      val activeRecent = ActiveOrderSelector.selectMostRecentActive(orders.take(500))
      assertNotNull(activeRecent)

      val gridRows = MenuLayoutLogic.chunkForGrid(menuItems, columns = 2)
      assertEquals(25, gridRows.size)
    }

    assertTrue("10,000 orders processing exceeded 5s budget: ${elapsedMs}ms", elapsedMs < 5_000L)

    // Multi-threaded ThreadLocal SimpleDateFormat stress check (8 threads x 1,000 formats = 8,000 calls)
    val pool = Executors.newFixedThreadPool(8)
    val tasks =
      (0 until 8).map { threadIdx ->
        pool.submit<Int> {
          var ok = 0
          for (j in 0 until 1_000) {
            val formatted = CafeFormatters.formatOrderDateTime(orders[(threadIdx * 1000 + j) % orderCount].createdAt)
            if (formatted.isNotBlank()) ok++
          }
          ok
        }
      }
    val totalFormatted = tasks.sumOf { it.get(10, TimeUnit.SECONDS) }
    pool.shutdown()
    assertEquals(8_000, totalFormatted)
  }

  @Test
  fun stressTest_concurrentPricing_navigationHistory_andNotificationFiltering() = runBlocking {
    val popularItem = MenuItem(id = "pop_1", name = "سبانيش لاتيه", price = 150.0, featured = true, available = true)
    val regularItem = MenuItem(id = "reg_1", name = "أمريكانو", price = 90.0, featured = false, available = true)
    val coupon = LoyaltyCoupon(userId = "u_stress", freeDrinksAvailable = 2L)
    val profile =
      UserProfile(
        userId = "u_stress",
        fullName = "سامي",
        activeDiscountPercent = 25L,
        discountGrantedAt = Timestamp(Date(System.currentTimeMillis() - 60_000L)),
        freeDrinkCredits = 1L,
      )

    // 1,000 concurrent pricing, reorder, and favorite calculations across worker threads
    val results =
      (0 until 1_000).map { idx ->
        async(Dispatchers.Default) {
          val entries =
            listOf(
              CartEntry(menuItem = popularItem, quantity = (idx % 4) + 1),
              CartEntry(menuItem = regularItem, quantity = (idx % 3) + 1),
            )
          val pricing =
            CartViewModel.calculatePricing(
              entries = entries,
              userProfile = profile,
              loyaltyCoupon = coupon,
              redeemLoyaltyDrink = idx % 2 == 0,
              redeemWheelFreeDrink = idx % 3 == 0,
              applyWheelDiscount = idx % 5 == 0,
              popularItemIds = setOf("pop_1"),
            )
          assertTrue(pricing.subtotal > 0.0)
          assertTrue(pricing.totalAmount >= 0.0)
          assertTrue(pricing.discountAmount <= pricing.subtotal)

          val favs = FavoriteDrinksStore.toggle(setOf("a", "b"), "item_${idx % 20}")
          assertTrue(favs.size in 2..3)

          val reorder =
            ReorderLogic.resolveReorderEntries(
              CafeOrder(
                id = "re_$idx",
                items = listOf(OrderItem(menuItemId = "pop_1", name = "سبانيش لاتيه (كبير)", quantity = 2L, unitPrice = 150.0)),
              ),
              listOf(popularItem, regularItem),
            )
          assertEquals(1, reorder.entriesToAdd.size)
          pricing.totalAmount
        }
      }.awaitAll()
    assertEquals(1_000, results.size)

    // 2,000 NavHistoryStack push/pop cycles verify bounded memory (MAX_HISTORY_SIZE = 40)
    val navStack = NavHistoryStack(CustomerNavState())
    for (step in 1..2_000) {
      navStack.push(
        CustomerNavState(
          selectedTab = step % 4,
          showProfileScreen = step % 15 == 0,
          showNotificationsScreen = step % 17 == 0,
          trackedOrderId = if (step % 5 == 0) "ord_$step" else null,
        )
      )
      assertTrue(navStack.size() <= 40)
    }
    var pops = 0
    while (navStack.canGoBack) {
      navStack.pop()
      pops++
    }
    assertTrue(pops in 1..39)
    assertEquals(CustomerNavState(selectedTab = CustomerTab.MENU), navStack.current)

    val adminStack = NavHistoryStack(AdminNavState())
    for (step in 1..500) {
      adminStack.push(AdminNavState(selectedTab = step % 6, showNotificationsSheet = step % 7 == 0))
    }
    assertTrue(adminStack.size() <= 40)

    // 5,000 notifications retention + dismissal filtering
    val nowMs = 1_760_000_000_000L
    val notifications =
      List(5_000) { idx ->
        val ageMs = if (idx % 2 == 0) 3_600_000L else (25L * 60L * 60L * 1000L)
        CafeNotification(
          id = "n_$idx",
          recipientId = if (idx % 10 == 0) "ALL" else "u_stress",
          title = "إشعار $idx",
          createdAt = Timestamp(Date(nowMs - ageMs)),
        )
      }
    val activeNotifs = NotificationRetentionFilter.filterActiveCustomerNotifications(notifications, nowMs)
    assertEquals(2_500, activeNotifs.size)
    val dismissed = (0 until 500).map { "n_${it * 2}" }.toSet()
    val visibleNotifs = DismissedNotificationsFilter.filterVisible(activeNotifs, dismissed)
    assertEquals(2_000, visibleNotifs.size)

    // Max-capacity CafeConfig cache serialization round-trip (25 categories, 10 promo ads)
    val maxConfig =
      CafeConfig(
        cafeName = "مقهى الذروة",
        menuCategories = List(25) { MenuCategory(id = "cat_$it", name = "فئة $it", imageUrl = "preset:signature", sortOrder = it.toLong()) },
        promoAds = List(10) { PromoBannerAd(id = "ad_$it", title = "عرض $it", discountBadge = "20%", active = true) },
      )
    val roundTripped = CafeConfigCache.deserialize(CafeConfigCache.serialize(maxConfig))
    assertNotNull(roundTripped)
    assertEquals(25, roundTripped!!.menuCategories.size)
    assertEquals(10, roundTripped.promoAds.size)

    // Email validation stress
    assertFalse(AdminEmailLogic.isValidEmail("invalid@@cafe..com"))
    assertTrue(AdminEmailLogic.isProtectedPrimary("mjd.alhamwi1994@gmail.com"))
  }
}
