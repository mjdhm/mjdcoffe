package com.example

import com.example.data.AccountStatus
import com.example.data.AdminEmailLogic
import com.example.data.AdminNavState
import com.example.data.CachedCustomerRegistration
import com.example.data.CafeConfig
import com.example.data.CafeConfigCache
import com.example.data.CafeFormatters
import com.example.data.CafeNotification
import com.example.data.CafeOrder
import com.example.data.CartEntry
import com.example.data.CustomerMessage
import com.example.data.CustomerMessagesLogic
import com.example.data.CustomerNavState
import com.example.data.CustomerTab
import com.example.data.CustomizationMode
import com.example.data.DismissedNotificationsFilter
import com.example.data.DrinkCustomizationLogic
import com.example.data.LoyaltyCoupon
import com.example.data.MenuCategory
import com.example.data.MenuCategoryLogic
import com.example.data.MenuItem
import com.example.data.MenuLayoutLogic
import com.example.data.MenuLayoutMode
import com.example.data.MenuRecommendationLogic
import com.example.data.NavHistoryStack
import com.example.data.NotificationRetentionFilter
import com.example.data.OrderBillingPolicy
import com.example.data.OrderDiscountRestorePolicy
import com.example.data.OrderItem
import com.example.data.OrderStatus
import com.example.data.PaymentStatus
import com.example.data.PopularDrinkLogic
import com.example.data.PromoAppPage
import com.example.data.PromoBannerAd
import com.example.data.PromoLinkType
import com.example.data.ReferralLogic
import com.example.data.ReferralRewardType
import com.example.data.UserProfile
import com.example.ui.CartViewModel
import com.example.ui.theme.AccentColorSwatches
import com.example.ui.theme.BackgroundColorSwatches
import com.example.ui.theme.BrandThemePalettes
import com.example.ui.theme.WheelSliceColorSwatches
import com.example.ui.theme.buildCafeColorScheme
import com.example.ui.theme.isValidHexColor
import com.example.ui.theme.normalizeHexColorInput
import com.google.firebase.Timestamp
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserRequestedFeaturesTest {

  @Test
  fun forestSagePaletteContainsExactFiveRequestedColors() {
    val forestPalette = BrandThemePalettes.firstOrNull { it.id == "forest_sage" }
    assertNotNull(forestPalette)
    assertEquals(
      listOf("#0F2A1D", "#375534", "#6B9071", "#AEC3B0", "#E3EED4"),
      forestPalette!!.swatchesHex,
    )
    assertEquals("#0F2A1D", forestPalette.primaryHex)
    assertEquals("#375534", forestPalette.accentHex)
    assertEquals("#E3EED4", forestPalette.backgroundHex)
  }

  @Test
  fun cafeConfigCacheRoundTripsBackgroundHexAndPromoAds() {
    val config =
      CafeConfig(
        cafeName = "روست أند أوردر",
        primaryColorHex = "#0F2A1D",
        accentColorHex = "#375534",
        backgroundColorHex = "#E3EED4",
        promoAds =
          listOf(
            PromoBannerAd(
              id = "ad_1",
              title = "ماتشا لاتيه بارد",
              subtitle = "انتعاش الصيف",
              discountBadge = "حسم 30%",
              imageUrl = "preset:signature",
              active = true,
            ),
            PromoBannerAd(
              id = "ad_2",
              title = "كرواسون طازج",
              subtitle = "مخبوز صباحاً",
              discountBadge = "عرض 1+1",
              imageUrl = "preset:hero",
              active = false,
            ),
          ),
      )
    val encoded = CafeConfigCache.serialize(config)
    val decoded = CafeConfigCache.deserialize(encoded)
    assertNotNull(decoded)
    assertEquals("#0F2A1D", decoded!!.primaryColorHex)
    assertEquals("#375534", decoded.accentColorHex)
    assertEquals("#E3EED4", decoded.backgroundColorHex)
    assertEquals(2, decoded.promoAds.size)
    assertEquals("ماتشا لاتيه بارد", decoded.promoAds[0].title)
    assertEquals("حسم 30%", decoded.promoAds[0].discountBadge)
    assertTrue(decoded.promoAds[0].active)
    assertEquals(false, decoded.promoAds[1].active)
  }

  @Test
  fun customerProfileCachePreservesAvatarImageUrl() {
    val reg =
      CachedCustomerRegistration(
        userId = "user_42",
        fullName = "سارة المحمد",
        phone = "+963944123456",
        shopName = "بوتيك النور",
        floor = "الثاني",
        avatarImageUrl = "data:image/jpeg;base64,/9j/4AAQ",
      )
    val restored = CachedCustomerRegistration.fromJsonString(reg.toJsonString())
    assertNotNull(restored)
    assertEquals("data:image/jpeg;base64,/9j/4AAQ", restored!!.avatarImageUrl)
  }

  @Test
  fun dismissedNotificationsFilterRemovesDeletedPersonalAndBroadcastIds() {
    val all =
      listOf(
        CafeNotification(id = "n1", recipientId = "u1", title = "تم التسليم"),
        CafeNotification(id = "n2", recipientId = "ALL", title = "عرض جديد"),
        CafeNotification(id = "n3", recipientId = "u1", title = "تحديث الرصيد"),
      )
    val visible = DismissedNotificationsFilter.filterVisible(all, setOf("n2"))
    assertEquals(listOf("n1", "n3"), visible.map { it.id })

    val cleared = DismissedNotificationsFilter.filterVisible(all, setOf("n1", "n2", "n3"))
    assertTrue(cleared.isEmpty())
  }

  @Test
  fun menuCategoriesSupportOrderingHidingModeOverrideAndCaching() {
    val cats =
      listOf(
        MenuCategory(
          id = "c2",
          name = "فطور شرقي",
          active = true,
          customizationMode = CustomizationMode.PASTRY.name,
          sortOrder = 2L,
        ),
        MenuCategory(
          id = "c1",
          name = "عصائر طازجة",
          active = true,
          customizationMode = CustomizationMode.DRINK.name,
          sortOrder = 1L,
        ),
        MenuCategory(
          id = "c3",
          name = "موسمي مخفي",
          active = false,
          customizationMode = CustomizationMode.DRINK.name,
          sortOrder = 3L,
        ),
      )

    val items =
      listOf(
        MenuItem(id = "i1", name = "مناقيش زعتر", category = "فطور شرقي", price = 90.0),
        MenuItem(id = "i2", name = "برتقال طازج", category = "عصائر طازجة", price = 110.0),
        MenuItem(id = "i3", name = "سحلب شتوي", category = "موسمي مخفي", price = 130.0),
      )

    val customerCats = MenuCategoryLogic.resolveCustomerCategories(cats, items, "الكل")
    assertEquals(listOf("الكل", "عصائر طازجة", "فطور شرقي"), customerCats)

    val hidden = MenuCategoryLogic.hiddenCategoryNames(cats)
    val visibleFiltered =
      MenuRecommendationLogic.filterMenuItems(items, "الكل", "الكل", "", hidden)
    assertEquals(listOf("i1", "i2"), visibleFiltered.map { it.id })

    assertEquals(
      CustomizationMode.PASTRY,
      DrinkCustomizationLogic.modeForCategory("فطور شرقي", cats),
    )

    val encoded = CafeConfigCache.serialize(CafeConfig(menuCategories = cats))
    val decoded = CafeConfigCache.deserialize(encoded)
    assertNotNull(decoded)
    assertEquals(3, decoded!!.menuCategories.size)
    assertEquals("فطور شرقي", decoded.menuCategories[0].name)
    assertEquals(CustomizationMode.PASTRY.name, decoded.menuCategories[0].customizationMode)
  }

  @Test
  fun notificationRetentionFilterExpiresAfter24HoursAndKeepsFresh() {
    val nowMs = 1_750_000_000_000L
    val twentyFourHoursMs = 24L * 60L * 60L * 1000L
    val almostExpired =
      CafeNotification(
        id = "fresh_23h59m",
        recipientId = "u1",
        title = "قريب الانتهاء",
        createdAt = Timestamp(Date(nowMs - twentyFourHoursMs + 60_000L)),
      )
    val exactlyExpired =
      CafeNotification(
        id = "expired_24h",
        recipientId = "u1",
        title = "منتهي",
        createdAt = Timestamp(Date(nowMs - twentyFourHoursMs)),
      )
    val olderExpired =
      CafeNotification(
        id = "expired_25h",
        recipientId = "ALL",
        title = "إعلان قديم",
        createdAt = Timestamp(Date(nowMs - twentyFourHoursMs - 3_600_000L)),
      )
    val pendingTimestamp =
      CafeNotification(
        id = "server_pending",
        recipientId = "u1",
        title = "إشعار الآن",
        createdAt = null,
      )

    val active =
      NotificationRetentionFilter.filterActiveCustomerNotifications(
        notifications = listOf(almostExpired, exactlyExpired, olderExpired, pendingTimestamp),
        nowMs = nowMs,
      )
    assertEquals(listOf("fresh_23h59m", "server_pending"), active.map { it.id })
  }

  @Test
  fun orderBillingPolicyAddsDuesOnlyWhenCafeCompletesOrder() {
    val customer =
      UserProfile(
        userId = "u1",
        fullName = "أحمد علي",
        outstandingDues = 100.0,
        accountStatus = AccountStatus.HAS_DUES.name,
        totalOrders = 2L,
        completedOrders = 2L,
      )
    val order =
      CafeOrder(
        id = "ord_1",
        userId = "u1",
        totalAmount = 250.0,
        status = OrderStatus.PENDING.name,
        paymentStatus = PaymentStatus.ON_TAB.name,
      )

    // Non-completed transitions & cancellation must NOT alter totals or dues
    listOf(
      OrderStatus.PENDING to OrderStatus.CONFIRMED,
      OrderStatus.CONFIRMED to OrderStatus.PREPARING,
      OrderStatus.PREPARING to OrderStatus.READY,
      OrderStatus.PENDING to OrderStatus.CANCELLED,
    ).forEach { (prev, next) ->
      val unchanged =
        OrderBillingPolicy.applyOrderStatusTransition(
          currentUser = customer,
          order = order,
          previousStatus = prev,
          newStatus = next,
          finalPaymentStatus = PaymentStatus.ON_TAB,
        )
      assertEquals(2L, unchanged.totalOrders)
      assertEquals(2L, unchanged.completedOrders)
      assertEquals(100.0, unchanged.outstandingDues, 0.001)
      assertEquals(AccountStatus.HAS_DUES.name, unchanged.accountStatus)
    }

    // Cafe confirmation/completion adds dues once and increments totalOrders + completedOrders
    val clearCustomer =
      customer.copy(outstandingDues = 0.0, accountStatus = AccountStatus.CLEAR.name)
    val completed =
      OrderBillingPolicy.applyOrderStatusTransition(
        currentUser = clearCustomer,
        order = order,
        previousStatus = OrderStatus.READY,
        newStatus = OrderStatus.COMPLETED,
        finalPaymentStatus = PaymentStatus.ON_TAB,
      )
    assertEquals(3L, completed.totalOrders)
    assertEquals(3L, completed.completedOrders)
    assertEquals(250.0, completed.outstandingDues, 0.001)
    assertEquals(AccountStatus.HAS_DUES.name, completed.accountStatus)

    // Idempotent if COMPLETED -> COMPLETED is re-applied
    val afterFirstComplete =
      clearCustomer.copy(
        totalOrders = completed.totalOrders,
        completedOrders = completed.completedOrders,
        outstandingDues = completed.outstandingDues,
        accountStatus = completed.accountStatus,
      )
    val repeated =
      OrderBillingPolicy.applyOrderStatusTransition(
        currentUser = afterFirstComplete,
        order = order,
        previousStatus = OrderStatus.COMPLETED,
        newStatus = OrderStatus.COMPLETED,
        finalPaymentStatus = PaymentStatus.ON_TAB,
      )
    assertEquals(3L, repeated.totalOrders)
    assertEquals(3L, repeated.completedOrders)
    assertEquals(250.0, repeated.outstandingDues, 0.001)

    // PAID orders increment counts when completed without increasing dues
    val paidCompleted =
      OrderBillingPolicy.applyOrderStatusTransition(
        currentUser = clearCustomer,
        order = order,
        previousStatus = OrderStatus.READY,
        newStatus = OrderStatus.COMPLETED,
        finalPaymentStatus = PaymentStatus.PAID,
      )
    assertEquals(3L, paidCompleted.totalOrders)
    assertEquals(3L, paidCompleted.completedOrders)
    assertEquals(0.0, paidCompleted.outstandingDues, 0.001)
    assertEquals(AccountStatus.CLEAR.name, paidCompleted.accountStatus)
  }

  @Test
  fun menuLayoutGridChunkingAndResponsiveColumns() {
    assertEquals(2, MenuLayoutLogic.columnsForWidthDp(360))
    assertEquals(3, MenuLayoutLogic.columnsForWidthDp(620))
    assertEquals(4, MenuLayoutLogic.columnsForWidthDp(900))

    val items =
      listOf(
        MenuItem(id = "m1", name = "إسبريسو"),
        MenuItem(id = "m2", name = "كابتشينو"),
        MenuItem(id = "m3", name = "لاتيه"),
        MenuItem(id = "m4", name = "موكا"),
        MenuItem(id = "m5", name = "أمريكانو"),
      )

    val rows2 = MenuLayoutLogic.chunkForGrid(items, 2)
    assertEquals(3, rows2.size)
    assertEquals(listOf("m1", "m2"), rows2[0].map { it.id })
    assertEquals(listOf("m3", "m4"), rows2[1].map { it.id })
    assertEquals(listOf("m5"), rows2[2].map { it.id })

    val rows3 = MenuLayoutLogic.chunkForGrid(items, 3)
    assertEquals(2, rows3.size)
    assertEquals(listOf("m1", "m2", "m3"), rows3[0].map { it.id })
    assertEquals(listOf("m4", "m5"), rows3[1].map { it.id })

    assertEquals(MenuLayoutMode.GRID, MenuLayoutMode.entries.first())
  }

  @Test
  fun customerNavStackAndTabOrderReturnToExactPreviousState() {
    assertEquals(0, CustomerTab.MENU)
    assertEquals(1, CustomerTab.CART)
    assertEquals(2, CustomerTab.ORDERS)
    assertEquals(3, CustomerTab.REWARDS)

    val stack = NavHistoryStack(CustomerNavState())
    assertFalse(stack.canGoBack)

    stack.push(CustomerNavState(selectedTab = CustomerTab.CART))
    stack.push(CustomerNavState(selectedTab = CustomerTab.CART, showProfileScreen = true))
    stack.push(CustomerNavState(selectedTab = CustomerTab.CART, showProfileScreen = true, showAboutDialog = true))
    // Duplicate push should not double-push
    stack.push(CustomerNavState(selectedTab = CustomerTab.CART, showProfileScreen = true, showAboutDialog = true))
    assertEquals(4, stack.size())
    assertTrue(stack.canGoBack)

    val back1 = stack.pop()
    assertEquals(CustomerNavState(selectedTab = CustomerTab.CART, showProfileScreen = true, showAboutDialog = false), back1)
    val back2 = stack.pop()
    assertEquals(CustomerNavState(selectedTab = CustomerTab.CART), back2)
    val back3 = stack.pop()
    assertEquals(CustomerNavState(selectedTab = CustomerTab.MENU), back3)
    assertFalse(stack.canGoBack)
    assertNull(stack.pop())

    val adminStack = NavHistoryStack(AdminNavState(selectedTab = 0))
    adminStack.push(AdminNavState(selectedTab = 2))
    adminStack.push(AdminNavState(selectedTab = 2, showNotificationsSheet = true))
    assertEquals(AdminNavState(selectedTab = 2, showNotificationsSheet = false), adminStack.pop())
    assertEquals(AdminNavState(selectedTab = 0, showNotificationsSheet = false), adminStack.pop())
  }

  @Test
  fun promoAdLinksAndReferralSettingsRoundTripInConfigCache() {
    val cfg =
      CafeConfig(
        open = false,
        statusNoticeVisible = false,
        workingHoursVisible = true,
        workingHoursText = "يومياً من 8:00 ص حتى 10:00 م",
        closedStatusMessage = "نعتذر، نفتح أبوابنا غداً الساعة 8 صباحاً",
        referralEnabled = true,
        referralRewardType = ReferralRewardType.FREE_DRINK.name,
        referralDiscountPercent = 20L,
        promoAds =
          listOf(
            PromoBannerAd(
              id = "ad_item",
              title = "عرض موكا",
              linkType = PromoLinkType.MENU_ITEM.name,
              linkTarget = "item_mocha_1",
            ),
            PromoBannerAd(
              id = "ad_page",
              title = "افتح المكافآت",
              linkType = PromoLinkType.APP_PAGE.name,
              linkTarget = PromoAppPage.REWARDS.name,
            ),
            PromoBannerAd(
              id = "ad_ext",
              title = "موقعنا",
              linkType = PromoLinkType.EXTERNAL_URL.name,
              linkTarget = "https://example.com/offer",
            ),
          ),
      )
    val decoded = CafeConfigCache.deserialize(CafeConfigCache.serialize(cfg))
    assertNotNull(decoded)
    assertFalse(decoded!!.open)
    assertFalse(decoded.statusNoticeVisible)
    assertTrue(decoded.workingHoursVisible)
    assertEquals("يومياً من 8:00 ص حتى 10:00 م", decoded.workingHoursText)
    assertEquals("نعتذر، نفتح أبوابنا غداً الساعة 8 صباحاً", decoded.closedStatusMessage)
    assertTrue(decoded.referralEnabled)
    assertEquals(ReferralRewardType.FREE_DRINK.name, decoded.referralRewardType)
    assertEquals(20L, decoded.referralDiscountPercent)
    assertEquals(PromoLinkType.MENU_ITEM.name, decoded.promoAds[0].linkType)
    assertEquals("item_mocha_1", decoded.promoAds[0].linkTarget)
    assertEquals(PromoAppPage.REWARDS.name, decoded.promoAds[1].linkTarget)
    assertEquals("https://example.com/offer", decoded.promoAds[2].linkTarget)
  }

  @Test
  fun referralLogicAndAdminEmailLogicValidateAndNormalizeCorrectly() {
    val codeA = ReferralLogic.generateCodeForUid("user_uid_123")
    val codeB = ReferralLogic.generateCodeForUid("user_uid_123")
    assertEquals(codeA, codeB)
    assertTrue(codeA.startsWith("RO-"))
    assertEquals(9, codeA.length)
    assertTrue(ReferralLogic.isValidCodeFormat(codeA))
    assertEquals("RO-ABC123", ReferralLogic.normalizeCode("  ro-abc 123  "))
    assertEquals("RO-123456", ReferralLogic.normalizeCode("  ro–١٢٣٤٥٦ "))
    assertEquals(20L, CafeFormatters.effectiveReferralDiscountPercent(UserProfile(referralDiscountPercent = 20L)))
    assertEquals(100L, CafeFormatters.effectiveReferralDiscountPercent(UserProfile(referralDiscountPercent = 120L)))
    assertFalse(ReferralLogic.isValidCodeFormat("ab"))

    assertTrue(AdminEmailLogic.isProtectedPrimary("  MJD.ALHAMWI1994@GMAIL.COM "))
    assertFalse(AdminEmailLogic.isProtectedPrimary("someone@example.com"))
    assertTrue(AdminEmailLogic.isValidEmail("Cafe.Admin+1@gmail.com"))
    assertFalse(AdminEmailLogic.isValidEmail("not-an-email"))
  }

  @Test
  fun drinkCustomizationManualNoteAndMessageUnreadCountWorkProperly() {
    val drinkSummary =
      DrinkCustomizationLogic.buildDrinkSummary(
        size = "دبل",
        sugar = "سكر خفيف",
        customNote = "مع رشة قرفة إضافية",
      )
    assertTrue(drinkSummary.contains("دبل"))
    assertTrue(drinkSummary.contains("مع رشة قرفة إضافية"))

    val pastrySummary =
      DrinkCustomizationLogic.buildPastrySummary(
        servingOption = "ساخن",
        customNote = "بدون سمسم",
      )
    assertTrue(pastrySummary.contains("ساخن"))
    assertTrue(pastrySummary.contains("بدون سمسم"))

    val messages =
      listOf(
        CustomerMessage(id = "m1", text = "مرحباً", adminReply = "", readByCustomer = true),
        CustomerMessage(id = "m2", text = "سؤال", adminReply = "تم الرد", readByCustomer = true),
        CustomerMessage(id = "m3", text = "طلب خاص", adminReply = "جاهز", readByCustomer = false),
        CustomerMessage(id = "m4", text = "بدون رد", adminReply = "", readByCustomer = false),
      )
    assertEquals(1, CustomerMessagesLogic.countUnreadAdminReplies(messages))
  }

  @Test
  fun loyaltyFreeDrinkAppliesExclusivelyToPopularItemsAndCategoryImageUrlCaches() {
    val popularFeatured = MenuItem(id = "pop_feat", name = "سبانيش لاتيه", price = 150.0, featured = true, available = true)
    val popularOrdered = MenuItem(id = "pop_ord", name = "كابتشينو", price = 120.0, featured = false, available = true)
    val regularDrink = MenuItem(id = "reg_1", name = "شاي بالنعناع", price = 60.0, featured = false, available = true)
    val items = listOf(popularFeatured, popularOrdered, regularDrink)

    val pastOrders =
      listOf(
        CafeOrder(
          id = "o1",
          status = OrderStatus.COMPLETED.name,
          items = listOf(OrderItem(menuItemId = "pop_ord", name = "كابتشينو", quantity = 5L, unitPrice = 120.0)),
        ),
        CafeOrder(
          id = "o_cancelled",
          status = OrderStatus.CANCELLED.name,
          items = listOf(OrderItem(menuItemId = "reg_1", name = "شاي بالنعناع", quantity = 20L, unitPrice = 60.0)),
        ),
      )

    val resolvedPopularIds = PopularDrinkLogic.resolvePopularItemIds(items, pastOrders, limit = 2)
    // Exclusively from this customer's own completed/non-cancelled orders (not admin featured)
    assertFalse(PopularDrinkLogic.isPopularItem(popularFeatured, resolvedPopularIds))
    assertTrue(PopularDrinkLogic.isPopularItem(popularOrdered, resolvedPopularIds))
    assertFalse(PopularDrinkLogic.isPopularItem(regularDrink, resolvedPopularIds))
    assertTrue(PopularDrinkLogic.resolvePopularItemIds(items, emptyList(), limit = 2).isEmpty())

    val coupon = LoyaltyCoupon(userId = "u1", freeDrinksAvailable = 1L)
    val profile = UserProfile(userId = "u1", fullName = "كريم", freeDrinkCredits = 1L)

    // Non-popular cart falls back to discounting the highest-priced cart item instead of granting 0
    val nonPopularSummary =
      CartViewModel.calculatePricing(
        entries = listOf(CartEntry(menuItem = regularDrink, quantity = 1)),
        userProfile = profile,
        loyaltyCoupon = coupon,
        redeemLoyaltyDrink = true,
        redeemWheelFreeDrink = false,
        applyWheelDiscount = false,
        popularItemIds = resolvedPopularIds,
      )
    assertEquals(60.0, nonPopularSummary.subtotal, 0.001)
    assertEquals(60.0, nonPopularSummary.discountAmount, 0.001)
    assertEquals(0.0, nonPopularSummary.totalAmount, 0.001)

    // Mixed cart discounts the popular item only
    val mixedSummary =
      CartViewModel.calculatePricing(
        entries = listOf(CartEntry(menuItem = regularDrink, quantity = 1), CartEntry(menuItem = popularOrdered, quantity = 1)),
        userProfile = profile,
        loyaltyCoupon = coupon,
        redeemLoyaltyDrink = true,
        redeemWheelFreeDrink = false,
        applyWheelDiscount = false,
        popularItemIds = resolvedPopularIds,
      )
    assertEquals(180.0, mixedSummary.subtotal, 0.001)
    assertEquals(120.0, mixedSummary.discountAmount, 0.001)
    assertEquals(60.0, mixedSummary.totalAmount, 0.001)

    // Category imageUrl round-trip in CafeConfigCache
    val catWithImage = MenuCategory(id = "c_img", name = "ماتشا", imageUrl = "https://example.com/matcha.jpg")
    val decoded = CafeConfigCache.deserialize(CafeConfigCache.serialize(CafeConfig(menuCategories = listOf(catWithImage))))
    assertNotNull(decoded)
    assertEquals("https://example.com/matcha.jpg", decoded!!.menuCategories[0].imageUrl)
  }

  @Test
  fun expandedBrandPalettesAndHexValidationProduceValidContrastSchemes() {
    assertTrue("Expected expanded palette list (>= 8)", BrandThemePalettes.size >= 8)
    assertTrue(AccentColorSwatches.size >= 16)
    assertTrue(BackgroundColorSwatches.size >= 8)
    assertTrue(WheelSliceColorSwatches.size >= 14)

    BrandThemePalettes.forEach { palette ->
      assertTrue("${palette.id} primary invalid", isValidHexColor(palette.primaryHex))
      assertTrue("${palette.id} accent invalid", isValidHexColor(palette.accentHex))
      assertTrue("${palette.id} bg invalid", isValidHexColor(palette.backgroundHex))
      assertEquals(5, palette.swatchesHex.size)
      palette.swatchesHex.forEach { swatch ->
        assertTrue("${palette.id} swatch $swatch invalid", isValidHexColor(swatch))
      }
      val light = buildCafeColorScheme(palette.primaryHex, palette.accentHex, palette.backgroundHex, darkTheme = false)
      val dark = buildCafeColorScheme(palette.primaryHex, palette.accentHex, palette.backgroundHex, darkTheme = true)
      assertNotNull(light.primary)
      assertNotNull(dark.primary)
    }

    assertEquals("#A1B2C3", normalizeHexColorInput(" #a1b2c3xyz "))
    assertTrue(isValidHexColor("#291C0E"))
    assertFalse(isValidHexColor("#12345"))
    assertFalse(isValidHexColor("GGGGGG"))
  }

  @Test
  fun currencyLabelAlwaysFallsBackToSyrianPoundAndFormatsCleanly() {
    assertEquals("ل.س", CafeFormatters.resolveCurrencyLabel(""))
    assertEquals("ل.س", CafeFormatters.resolveCurrencyLabel("   "))
    assertEquals("ل.س", CafeFormatters.resolveCurrencyLabel("  ل.س  "))
    assertEquals("USD", CafeFormatters.resolveCurrencyLabel(" USD "))
    assertEquals("150", CafeFormatters.formatPriceNumber(150.0))
    assertEquals("150 ل.س", CafeFormatters.formatPrice(150.0, ""))
    assertEquals("150 ل.س", CafeFormatters.formatPrice(150.0, "   "))
    assertEquals("125.50 USD", CafeFormatters.formatPrice(125.5, " USD "))
  }

  @Test
  fun adminCancelOrderRestoresValidDiscountsWithinValidityWindowAndIsIdempotent() {
    val nowMs = 1_700_000_000_000L
    val validGrantedAt = Timestamp(Date(nowMs - 2L * 60L * 60L * 1000L)) // 2h ago (still within 24h)
    val expiredGrantedAt = Timestamp(Date(nowMs - 26L * 60L * 60L * 1000L)) // 26h ago (expired)

    val customer =
      UserProfile(
        userId = "u_restore",
        fullName = "خالد",
        activeDiscountPercent = 0L,
        discountGrantedAt = null,
        referralDiscountPercent = 0L,
        freeDrinkCredits = 0L,
      )

    // 1. Valid wheel + referral discounts restored preserving original discountGrantedAt
    val validOrder =
      CafeOrder(
        id = "ord_valid",
        userId = "u_restore",
        status = OrderStatus.PENDING.name,
        appliedWheelDiscountPercent = 20L,
        appliedWheelDiscountGrantedAt = validGrantedAt,
        appliedReferralDiscountPercent = 10L,
        usedWheelFreeDrink = false,
        usedLoyaltyFreeDrink = false,
        rewardsRestoredOnCancel = false,
      )
    val restored =
      OrderDiscountRestorePolicy.evaluateOnAdminCancel(
        currentUser = customer,
        order = validOrder,
        previousStatus = OrderStatus.PENDING,
        newStatus = OrderStatus.CANCELLED,
        nowMs = nowMs,
      )
    assertTrue(restored.didRestoreAny)
    assertEquals(20L, restored.restoredWheelDiscountPercent)
    assertEquals(20L, restored.activeDiscountPercent)
    assertEquals(validGrantedAt, restored.discountGrantedAt)
    assertEquals(10L, restored.restoredReferralDiscountPercent)
    assertEquals(10L, restored.referralDiscountPercent)
    assertEquals(0L, restored.expiredWheelDiscountPercent)

    // 2. Expired wheel discount (>24h) is NOT restored, while referral discount still restores
    val expiredOrder =
      validOrder.copy(
        id = "ord_expired",
        appliedWheelDiscountGrantedAt = expiredGrantedAt,
      )
    val expiredResult =
      OrderDiscountRestorePolicy.evaluateOnAdminCancel(
        currentUser = customer,
        order = expiredOrder,
        previousStatus = OrderStatus.PREPARING,
        newStatus = OrderStatus.CANCELLED,
        nowMs = nowMs,
      )
    assertTrue(expiredResult.didRestoreAny)
    assertEquals(0L, expiredResult.restoredWheelDiscountPercent)
    assertEquals(0L, expiredResult.activeDiscountPercent)
    assertEquals(20L, expiredResult.expiredWheelDiscountPercent)
    assertEquals(10L, expiredResult.restoredReferralDiscountPercent)
    assertEquals(10L, expiredResult.referralDiscountPercent)

    // 3. Free drinks (wheel & loyalty) restore cleanly
    val freeDrinkOrder =
      CafeOrder(
        id = "ord_free",
        userId = "u_restore",
        usedWheelFreeDrink = true,
        usedLoyaltyFreeDrink = true,
      )
    val freeRestored =
      OrderDiscountRestorePolicy.evaluateOnAdminCancel(
        currentUser = customer,
        order = freeDrinkOrder,
        previousStatus = OrderStatus.CONFIRMED,
        newStatus = OrderStatus.CANCELLED,
        nowMs = nowMs,
      )
    assertTrue(freeRestored.didRestoreAny)
    assertTrue(freeRestored.restoredWheelFreeDrink)
    assertEquals(1L, freeRestored.freeDrinkCredits)
    assertTrue(freeRestored.restoreLoyaltyFreeDrink)

    // 4. Higher existing customer wheel discount is preserved instead of overwritten
    val higherExistingCustomer =
      customer.copy(
        activeDiscountPercent = 35L,
        discountGrantedAt = Timestamp(Date(nowMs - 60_000L)),
      )
    val preserveHigher =
      OrderDiscountRestorePolicy.evaluateOnAdminCancel(
        currentUser = higherExistingCustomer,
        order = validOrder,
        previousStatus = OrderStatus.PENDING,
        newStatus = OrderStatus.CANCELLED,
        nowMs = nowMs,
      )
    assertEquals(35L, preserveHigher.activeDiscountPercent)

    // 5. Idempotency: if already restored or not transitioning to CANCELLED, does nothing
    val alreadyRestored =
      OrderDiscountRestorePolicy.evaluateOnAdminCancel(
        currentUser = customer,
        order = validOrder.copy(rewardsRestoredOnCancel = true),
        previousStatus = OrderStatus.PENDING,
        newStatus = OrderStatus.CANCELLED,
        nowMs = nowMs,
      )
    assertFalse(alreadyRestored.didRestoreAny)

    val nonCancel =
      OrderDiscountRestorePolicy.evaluateOnAdminCancel(
        currentUser = customer,
        order = validOrder,
        previousStatus = OrderStatus.PENDING,
        newStatus = OrderStatus.CONFIRMED,
        nowMs = nowMs,
      )
    assertFalse(nonCancel.didRestoreAny)
  }

  @Test
  fun customerCancelOrderRestoresEarnedRewardsWithinValidityWindow() {
    val nowMs = 1_710_000_000_000L
    val validGrantedAt = Timestamp(Date(nowMs - 4L * 60L * 60L * 1000L))
    val expiredGrantedAt = Timestamp(Date(nowMs - 25L * 60L * 60L * 1000L))
    val customer = UserProfile(userId = "cust_cancel_1", fullName = "ريم")

    // Active wheel + referral + loyalty free drink restored on customer cancel
    val pendingOrder =
      CafeOrder(
        id = "ord_cust_1",
        userId = "cust_cancel_1",
        status = OrderStatus.PENDING.name,
        appliedWheelDiscountPercent = 15L,
        appliedWheelDiscountGrantedAt = validGrantedAt,
        appliedReferralDiscountPercent = 20L,
        usedLoyaltyFreeDrink = true,
        rewardsRestoredOnCancel = false,
      )
    val result =
      OrderDiscountRestorePolicy.evaluateOnCancel(
        currentUser = customer,
        order = pendingOrder,
        previousStatus = OrderStatus.PENDING,
        newStatus = OrderStatus.CANCELLED,
        nowMs = nowMs,
      )
    assertTrue(result.didRestoreAny)
    assertEquals(15L, result.restoredWheelDiscountPercent)
    assertEquals(15L, result.activeDiscountPercent)
    assertEquals(validGrantedAt, result.discountGrantedAt)
    assertEquals(20L, result.restoredReferralDiscountPercent)
    assertEquals(20L, result.referralDiscountPercent)
    assertTrue(result.restoreLoyaltyFreeDrink)
    assertEquals(0L, result.expiredWheelDiscountPercent)

    // Expired wheel discount is rejected even when customer cancels
    val expiredWheelOrder =
      CafeOrder(
        id = "ord_cust_exp",
        userId = "cust_cancel_1",
        status = OrderStatus.PENDING.name,
        appliedWheelDiscountPercent = 25L,
        appliedWheelDiscountGrantedAt = expiredGrantedAt,
      )
    val expiredResult =
      OrderDiscountRestorePolicy.evaluateOnCancel(
        currentUser = customer,
        order = expiredWheelOrder,
        previousStatus = OrderStatus.PENDING,
        newStatus = OrderStatus.CANCELLED,
        nowMs = nowMs,
      )
    assertFalse(expiredResult.didRestoreAny)
    assertEquals(0L, expiredResult.restoredWheelDiscountPercent)
    assertEquals(0L, expiredResult.activeDiscountPercent)
    assertEquals(25L, expiredResult.expiredWheelDiscountPercent)

    // Equal-percentage newer spin timestamp already on customer profile is NOT downgraded to older order timestamp
    val freshExistingSpin = Timestamp(Date(nowMs - 30_000L))
    val equalPercentCustomer =
      customer.copy(
        activeDiscountPercent = 15L,
        discountGrantedAt = freshExistingSpin,
      )
    val equalPercentResult =
      OrderDiscountRestorePolicy.evaluateOnCancel(
        currentUser = equalPercentCustomer,
        order = pendingOrder,
        previousStatus = OrderStatus.PENDING,
        newStatus = OrderStatus.CANCELLED,
        nowMs = nowMs,
      )
    assertEquals(0L, equalPercentResult.restoredWheelDiscountPercent)
    assertEquals(15L, equalPercentResult.activeDiscountPercent)
    assertEquals(freshExistingSpin, equalPercentResult.discountGrantedAt)
  }
}
